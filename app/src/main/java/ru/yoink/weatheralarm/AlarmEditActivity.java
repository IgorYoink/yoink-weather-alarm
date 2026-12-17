package ru.yoink.weatheralarm;

import android.app.AlarmManager;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public class AlarmEditActivity extends AppCompatActivity {

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final TextView[] dayChips = new TextView[7];
    private final Map<String, TextView> soundChips = new LinkedHashMap<>();

    private Alarm alarm;
    private TextView timeText, modeWeather, modeFixed, editTitle;
    private View fixedRow;
    private EditText name;
    private SwitchCompat vibrate;
    private MediaPlayer preview;
    private TextView previewChip;
    private boolean destroyed;

    private final Runnable stopPreviewTask = this::stopPreviewNow;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_alarm_edit);

        WeatherSceneView scene = findViewById(R.id.scene);
        scene.setIntensity(0.35f);
        scene.setCategory(WeatherClient.Category.DEFAULT);

        editTitle = findViewById(R.id.editTitle);
        timeText = findViewById(R.id.timeText);
        modeWeather = findViewById(R.id.modeWeather);
        modeFixed = findViewById(R.id.modeFixed);
        fixedRow = findViewById(R.id.fixedRow);
        name = findViewById(R.id.alarmName);
        vibrate = findViewById(R.id.vibrate);

        int[] dayIds = {R.id.dayMon, R.id.dayTue, R.id.dayWed, R.id.dayThu,
                R.id.dayFri, R.id.daySat, R.id.daySun};
        for (int i = 0; i < 7; i++) {
            dayChips[i] = findViewById(dayIds[i]);
            dayChips[i].setOnClickListener(v -> {
                v.setSelected(!v.isSelected());
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            });
        }

        soundChips.put("birds", findViewById(R.id.chipBirds));
        soundChips.put("clouds", findViewById(R.id.chipClouds));
        soundChips.put("rain", findViewById(R.id.chipRain));
        soundChips.put("snow", findViewById(R.id.chipSnow));
        soundChips.put("thunder", findViewById(R.id.chipThunder));
        soundChips.put("fog", findViewById(R.id.chipFog));
        soundChips.put("default_sound", findViewById(R.id.chipDefault));
        for (Map.Entry<String, TextView> e : soundChips.entrySet()) {
            String soundName = e.getKey();
            e.getValue().setOnClickListener(v -> {
                alarm.fixedSound = soundName;
                updateSoundSelection();
                preview(soundName, (TextView) v);
            });
        }

        modeWeather.setOnClickListener(v -> setMode(Alarm.SOUND_WEATHER));
        modeFixed.setOnClickListener(v -> setMode(Alarm.SOUND_FIXED));
        timeText.setOnClickListener(v -> showPicker());

        findViewById(R.id.save).setOnClickListener(v -> save());
        findViewById(R.id.cancel).setOnClickListener(v -> finish());

        long id = getIntent().getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, 0);
        if (id > 0) {
            Context app = getApplicationContext();
            AppDb.IO.execute(() -> {
                Alarm a = AppDb.get(app).alarms().getById(id);
                ui.post(() -> {
                    if (destroyed) return;
                    if (a == null) { toast("Будильник не найден"); finish(); return; }
                    alarm = a;
                    populate();
                });
            });
        } else {
            alarm = new Alarm();
            alarm.hour = 7;
            alarm.minute = 0;
            alarm.daysMask = Alarm.DAYS_ALL;
            alarm.enabled = true;          // новый будильник сразу включён
            alarm.createdAt = System.currentTimeMillis();
            populate();
        }
    }

    private void populate() {
        editTitle.setText(alarm.id > 0 ? "Изменить будильник" : "Новый будильник");
        updateTime();
        for (int i = 0; i < 7; i++) dayChips[i].setSelected((alarm.daysMask & (1 << i)) != 0);
        name.setText(alarm.label);
        vibrate.setChecked(alarm.vibrate);
        setMode(alarm.soundMode);
    }

    private void updateTime() {
        timeText.setText(String.format(Locale.getDefault(), "%02d:%02d", alarm.hour, alarm.minute));
    }

    private void showPicker() {
        if (alarm == null) return;
        new TimePickerDialog(this, android.R.style.Theme_Material_Dialog, (view, h, m) -> {
            alarm.hour = h;
            alarm.minute = m;
            updateTime();
        }, alarm.hour, alarm.minute, true).show();
    }

    private void setMode(int mode) {
        if (alarm == null) return;
        alarm.soundMode = mode;
        modeWeather.setSelected(mode == Alarm.SOUND_WEATHER);
        modeFixed.setSelected(mode == Alarm.SOUND_FIXED);
        fixedRow.setVisibility(mode == Alarm.SOUND_FIXED ? View.VISIBLE : View.GONE);
        updateSoundSelection();
        if (mode == Alarm.SOUND_WEATHER) stopPreviewNow();
    }

    private void updateSoundSelection() {
        for (Map.Entry<String, TextView> e : soundChips.entrySet()) {
            e.getValue().setSelected(e.getKey().equals(alarm.fixedSound));
        }
    }

    private void save() {
        if (alarm == null) return;
        int mask = 0;
        for (int i = 0; i < 7; i++) if (dayChips[i].isSelected()) mask |= (1 << i);
        alarm.daysMask = mask;
        alarm.label = name.getText().toString().trim();
        alarm.vibrate = vibrate.isChecked();

        if (alarm.enabled && Build.VERSION.SDK_INT >= 31) {
            AlarmManager am = getSystemService(AlarmManager.class);
            if (!am.canScheduleExactAlarms()) {
                toast("Разреши точные будильники в настройках");
                startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM));
                return;
            }
        }

        findViewById(R.id.save).setEnabled(false);
        Context app = getApplicationContext();
        AppDb.IO.execute(() -> {
            if (alarm.id == 0) alarm.id = AppDb.get(app).alarms().insert(alarm);
            else AppDb.get(app).alarms().update(alarm);
            AlarmScheduler.scheduleSync(app, alarm);
            ui.post(() -> { if (!destroyed) finish(); });
        });
    }

    private void preview(String soundName, TextView chip) {
        stopPreviewNow();
        try {
            preview = MediaPlayer.create(this, Sounds.byName(soundName));
            if (preview == null) { toast("Звук недоступен"); return; }
            preview.start();
            previewChip = chip;
            chip.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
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
        previewChip = null;
    }

    @Override protected void onPause() { stopPreviewNow(); super.onPause(); }
    @Override protected void onDestroy() {
        destroyed = true;
        ui.removeCallbacksAndMessages(null);
        stopPreviewNow();
        super.onDestroy();
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
}