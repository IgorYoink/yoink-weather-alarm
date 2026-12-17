package ru.yoink.weatheralarm;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.LinearInterpolator;
import android.widget.Button;
import android.widget.TextView;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class AlarmActivity extends AppCompatActivity {

    private ObjectAnimator pulse;
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setShowWhenLocked(true);
        setTurnScreenOn(true);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_alarm);

        // Назад и жест «назад» не закрывают будильник.
        // Современная замена переопределению onBackPressed() (deprecated с API 33).
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { /* глотаем назад */ }
        });

        WeatherSceneView scene = findViewById(R.id.scene);
        TextView time = findViewById(R.id.time);
        TextView date = findViewById(R.id.dateText);
        TextView badge = findViewById(R.id.weather);
        time.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date()));
        date.setText(new SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(new Date()));

        Runnable refresh = () -> {
            WeatherClient.Category cat;
            try { cat = WeatherClient.Category.valueOf(Prefs.getString(this, "last_category", "DEFAULT")); }
            catch (Exception e) { cat = WeatherClient.Category.DEFAULT; }
            scene.setCategory(cat);
            double t = Prefs.getDouble(this, "last_temp", Double.NaN);
            String label = WeatherClient.label(cat).toUpperCase(Locale.getDefault());
            badge.setText(Double.isNaN(t) ? label
                    : label + " · " + String.format(Locale.getDefault(), "%.0f°", t));
        };
        refresh.run();
        ui.postDelayed(refresh, 1500);

        View halo = findViewById(R.id.halo);
        pulse = ObjectAnimator.ofPropertyValuesHolder(halo,
                PropertyValuesHolder.ofFloat("scaleX", 1f, 1.35f),
                PropertyValuesHolder.ofFloat("scaleY", 1f, 1.35f),
                PropertyValuesHolder.ofFloat("alpha", 0.8f, 0f));
        pulse.setDuration(1600);
        pulse.setRepeatCount(ObjectAnimator.INFINITE);
        pulse.setInterpolator(new LinearInterpolator());
        pulse.start();

        Button dismiss = findViewById(R.id.dismiss);
        Button snooze = findViewById(R.id.snooze);
        dismiss.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            send(AlarmService.ACTION_DISMISS);
            finish();
        });
        snooze.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            send(AlarmService.ACTION_SNOOZE);
            finish();
        });
    }

    private void send(String action) {
        startService(new Intent(this, AlarmService.class).setAction(action));
    }

    @Override protected void onDestroy() {
        if (pulse != null) pulse.cancel();
        ui.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}