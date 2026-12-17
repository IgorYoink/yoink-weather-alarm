package ru.yoink.weatheralarm;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import androidx.core.content.ContextCompat;

public class AlarmReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (Prefs.getBoolean(context, "enabled", false)) {
            AlarmScheduler.scheduleDaily(context); // сразу планируем завтра
        }
        ContextCompat.startForegroundService(context,
                new Intent(context, AlarmService.class).setAction(AlarmService.ACTION_START));
    }
}