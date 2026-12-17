package ru.yoink.weatheralarm;

import android.Manifest;
import android.app.AlarmManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.View;
import android.view.animation.Animation;
import android.view.animation.LinearInterpolator;
import android.view.animation.RotateAnimation;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.snackbar.Snackbar;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends AppCompatActivity implements AlarmAdapter.Listener {

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Map<WeatherClient.Category, TextView> chips = new EnumMap<>(WeatherClient.Category.class);
    private final Map<WeatherClient.Category, Integer> icons = new EnumMap<>(WeatherClient.Category.class);
    private final List<Alarm> alarms = new ArrayList<>();

    private WeatherSceneView scene;
    private TextView countdownText, emptyText, tempText, categoryText, cityLabel, updatedLabel, batteryStatus;
    private ImageView weatherIcon;
    private ImageButton refresh;
    private AlarmAdapter adapter;
    private MediaPlayer preview;
    private TextView previewChip;
    private boolean destroyed;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            updateCountdown();
            ui.postDelayed(this, 1000);
        }
    };
    private final Runnable stopPreviewTask = this::stopPreviewNow;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }

        scene = findViewById(R.id.scene);
        scene.setIntensity(0.5f);
        weatherIcon = findViewById(R.id.weatherIcon);
        cityLabel = findViewById(R.id.cityLabel);
        updatedLabel = findViewById(R.id.updatedLabel);
        tempText = findViewById(R.id.tempText);
        categoryText = findViewById(R.id.categoryText);
        countdownText = findViewById(R.id.countdownText);
        emptyText = findViewById(R.id.emptyText);
        refresh = findViewById(R.id.refresh);
        batteryStatus = findViewById(R.id.batteryStatus);
        EditText city = findViewById(R.id.city);
        Button saveCity = findViewById(R.id.saveCity);
        Button test = findViewById(R.id.test);
        Button stop = findViewById(R.id.stop);

        icons.put(WeatherClient.Category.CLEAR, R.drawable.ic_sun);
        icons.put(WeatherClient.Category.CLOUDY, R.drawable.ic_cloud);
        icons.put(WeatherClient.Category.RAIN, R.drawable.ic_rain);
        icons.put(WeatherClient.Category.SNOW, R.drawable.ic_snow);
        icons.put(WeatherClient.Category.THUNDER, R.drawable.ic_thunder);
        icons.put(WeatherClient.Category.FOG, R.drawable.ic_fog);
        icons.put(WeatherClient.Category.DEFAULT, R.drawable.ic_bell);

        chips.put(WeatherClient.Category.CLEAR, findViewById(R.id.chipClear));
        chips.put(WeatherClient.Category.CLOUDY, findViewById(R.id.chipCloudy));
        chips.put(WeatherClient.Category.RAIN, findViewById(R.id.chipRain));
        chips.put(WeatherClient.Category.SNOW, findViewById(R.id.chipSnow));
        chips.put(WeatherClient.Category.THUNDER, findViewById(R.id.chipThunder));
        chips.put(WeatherClient.Category.FOG, findViewById(R.id.chipFog));
        chips.put(WeatherClient.Category.DEFAULT, findViewById(R.id.chipDefault));
        for (Map.Entry<WeatherClient.Category, TextView> e : chips.entrySet()) {
            WeatherClient.Category cat = e.getKey();
            e.getValue().setOnClickListener(v -> preview(cat, (TextView) v));
        }

        RecyclerView list = findViewById(R.id.alarmsList);
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setNestedScrollingEnabled(false);
        adapter = new AlarmAdapter(this);
        list.setAdapter(adapter);
        new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(0,
                ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
            @Override public boolean onMove(@NonNull RecyclerView rv,
                                            @NonNull RecyclerView.ViewHolder vh, @NonNull RecyclerView.ViewHolder t) {
                return false;
            }
            @Override public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int dir) {
                int pos = vh.getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) deleteWithUndo(adapter.itemAt(pos));
            }
        }).attachToRecyclerView(list);

        findViewById(R.id.addAlarm).setOnClickListener(v ->
                startActivity(new Intent(this, AlarmEditActivity.class)));

        city.setText(Prefs.getString(this, "city", ""));
        saveCity.setOnClickListener(v -> {
            String name = city.getText().toString().trim();
            if (name.isEmpty()) return;
            saveCity.setEnabled(false);
            new Thread(() -> {
                double[] ll = WeatherClient.geocode(name);
                runOnUiThread(() -> {
                    saveCity.setEnabled(true);
                    if (ll == null) { toast("Город не найден или нет сети"); return; }
                    Prefs.putString(this, "city", name);
                    Prefs.putDouble(this, "lat", ll[0]);
                    Prefs.putDouble(this, "lon", ll[1]);
                    toast("Сохранено: " + name);
                    loadWeather();
                });
            }).start();
        });

        refresh.setOnClickListener(v -> loadWeather());

        test.setOnClickListener(v -> {
            v.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP);
            stopPreviewNow();
            ContextCompat.startForegroundService(this,
                    new Intent(this, AlarmService.class).setAction(AlarmService.ACTION_TEST));
        });
        stop.setOnClickListener(v -> startService(
                new Intent(this, AlarmService.class).setAction(AlarmService.ACTION_DISMISS)));

        findViewById(R.id.battery).setOnClickListener(v -> {
            PowerManager pm = getSystemService(PowerManager.class);
            if (!pm.isIgnoringBatteryOptimizations(getPackageName())) {
                startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:" + getPackageName())));
            } else toast("Оптимизация батареи уже отключена");
        });

        loadWeather();
        ui.post(tick);
    }

    // ---- Список будильников ----

    private void loadAlarms() {
        Context app = getApplicationContext();
        AppDb.IO.execute(() -> {
            AppDb.migrateLegacyPrefs(app);
            List<Alarm> all = AppDb.get(app).alarms().getAll();
            ui.post(() -> {
                if (destroyed) return;
                alarms.clear();
                alarms.addAll(all);
                adapter.submit(all);
                emptyText.setVisibility(all.isEmpty() ? View.VISIBLE : View.GONE);
                updateCountdown();
            });
        });
    }

    @Override public void onToggle(Alarm a, boolean enabled) {
        if (enabled && Build.VERSION.SDK_INT >= 31) {
            AlarmManager am = getSystemService(AlarmManager.class);
            if (!am.canScheduleExactAlarms()) {
                toast("Разреши точные будильники в настройках");
                startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM));
                loadAlarms(); // вернуть тумблер в реальное состояние
                return;
            }
        }
        Context app = getApplicationContext();
        AppDb.IO.execute(() -> {
            AppDb.get(app).alarms().setEnabled(a.id, enabled);
            a.enabled = enabled;
            if (enabled) AlarmScheduler.scheduleSync(app, a);
            else AlarmScheduler.cancel(app, a.id);
        });
        loadAlarms(); // задача встанет в очередь IO после записи
    }

    @Override public void onOpen(Alarm a) {
        startActivity(new Intent(this, AlarmEditActivity.class)
                .putExtra(AlarmScheduler.EXTRA_ALARM_ID, a.id));
    }

    private void deleteWithUndo(Alarm a) {
        Context app = getApplicationContext();
        AppDb.IO.execute(() -> {
            AppDb.get(app).alarms().delete(a);
            AlarmScheduler.cancel(app, a.id);
        });
        loadAlarms();
        Snackbar.make(findViewById(android.R.id.content), "Будильник удалён", Snackbar.LENGTH_LONG)
                .setAction("Вернуть", v -> {
                    AppDb.IO.execute(() -> {
                        AppDb.get(app).alarms().insert(a); // id сохраняется
                        if (a.enabled) AlarmScheduler.scheduleSync(app, a);
                    });
                    loadAlarms();
                })
                .show();
    }

    private void updateCountdown() {
        long now = System.currentTimeMillis();
        long best = Long.MAX_VALUE;
        Alarm bestA = null;
        for (Alarm a : alarms) {
            if (!a.enabled) continue;
            long t = AlarmScheduler.nextTrigger(a, now);
            if (t > 0 && t < best) { best = t; bestA = a; }
        }
        if (bestA == null) {
            countdownText.setText("нет активных будильников");
            countdownText.setTextColor(ContextCompat.getColor(this, R.color.ink_faint));
            return;
        }
        long diff = Math.max(0, best - now);
        long h = diff / 3_600_000, m = (diff % 3_600_000) / 60_000, s = (diff % 60_000) / 1000;
        String when = h > 0
                ? String.format(Locale.getDefault(), "%d ч %02d мин %02d с", h, m, s)
                : String.format(Locale.getDefault(), "%d мин %02d с", m, s);
        String name = bestA.label.isEmpty() ? "" : "«" + bestA.label + "» ";
        countdownText.setText(name + "прозвенит через " + when);
        countdownText.setTextColor(ContextCompat.getColor(this, R.color.sun));
    }

    // ---- Погода (без изменений относительно v0.2) ----

    private void loadWeather() {
        applyWeather(cached());
        refresh.setClickable(false);
        RotateAnimation spin = new RotateAnimation(0, 360,
                Animation.RELATIVE_TO_SELF, 0.5f, Animation.RELATIVE_TO_SELF, 0.5f);
        spin.setDuration(900);
        spin.setRepeatCount(Animation.INFINITE);
        spin.setInterpolator(new LinearInterpolator());
        refresh.startAnimation(spin);
        new Thread(() -> {
            WeatherClient.Weather w = WeatherClient.currentWeather(this);
            ui.post(() -> {
                if (destroyed) return;
                applyWeather(w);
                refresh.clearAnimation();
                refresh.setClickable(true);
            });
        }).start();
    }

    private WeatherClient.Weather cached() {
        WeatherClient.Weather w = new WeatherClient.Weather();
        try { w.category = WeatherClient.Category.valueOf(Prefs.getString(this, "last_category", "DEFAULT")); }
        catch (Exception e) { w.category = WeatherClient.Category.DEFAULT; }
        w.temp = Prefs.getDouble(this, "last_temp", Double.NaN);
        return w;
    }

    private void applyWeather(WeatherClient.Weather w) {
        Integer icon = icons.get(w.category);
        weatherIcon.setImageResource(icon != null ? icon : R.drawable.ic_bell);
        weatherIcon.setColorFilter(ContextCompat.getColor(this, colorFor(w.category)));
        categoryText.setText(WeatherClient.label(w.category));
        tempText.setText(Double.isNaN(w.temp) ? "—"
                : String.format(Locale.getDefault(), "%.0f°", w.temp));
        String city = Prefs.getString(this, "city", "");
        cityLabel.setText(city.isEmpty() ? "Город не выбран" : city);
        updatedLabel.setText(w.live ? "обновлено сейчас" : "последние данные");
        scene.setCategory(w.category);
    }

    private int colorFor(WeatherClient.Category c) {
        switch (c) {
            case CLEAR: return R.color.sun;
            case RAIN: return R.color.rain;
            case SNOW: return R.color.snow;
            case THUNDER: return R.color.thunder;
            case FOG: return R.color.fog;
            default: return R.color.ink_muted;
        }
    }

    private void preview(WeatherClient.Category cat, TextView chip) {
        if (previewChip == chip) { stopPreviewNow(); return; }
        stopPreviewNow();
        try {
            preview = MediaPlayer.create(this, Sounds.forCategory(cat));
            if (preview == null) { toast("Звук недоступен"); return; }
            preview.start();
            previewChip = chip;
            chip.setSelected(true);
            chip.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP);
            ui.postDelayed(stopPreviewTask, 4000);
        } catch (Exception e) { toast("Не удалось воспроизвести"); }
    }

    private void stopPreviewNow() {
        ui.removeCallbacks(stopPreviewTask);
        if (preview != null) {
            try { preview.stop(); } catch (Exception ignored) { }
            preview.release();
            preview = null;
        }
        if (previewChip != null) { previewChip.setSelected(false); previewChip = null; }
    }

    private void updateBattery() {
        PowerManager pm = getSystemService(PowerManager.class);
        boolean ok = pm.isIgnoringBatteryOptimizations(getPackageName());
        batteryStatus.setText(ok ? "отключена — будильник надёжен" : "включена — нажми, чтобы отключить");
        batteryStatus.setTextColor(ContextCompat.getColor(this, ok ? R.color.success : R.color.warning));
    }

    @Override protected void onResume() { super.onResume(); updateBattery(); loadAlarms(); }
    @Override protected void onPause() { stopPreviewNow(); super.onPause(); }
    @Override protected void onDestroy() {
        destroyed = true;
        ui.removeCallbacksAndMessages(null);
        stopPreviewNow();
        super.onDestroy();
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
}