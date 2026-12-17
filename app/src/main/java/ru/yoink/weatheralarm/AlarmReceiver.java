package ru.yoink.weatheralarm;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import androidx.core.content.ContextCompat;

public class AlarmReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        final PendingResult pr = goAsync();
        final Context app = context.getApplicationContext();
        final long id = intent.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, 0);
        final boolean snooze = intent.getBooleanExtra(AlarmScheduler.EXTRA_SNOOZE, false);
        AppDb.IO.execute(() -> {
            try {
                AppDb.migrateLegacyPrefs(app);
                Alarm a = id > 0 ? AppDb.get(app).alarms().getById(id) : null;

                if (!snooze) {
                    if (a == null || !a.enabled) return; // удалён/выключен — не звоним
                    if (a.daysMask == 0) {
                        // одноразовый отработал: гасим тумблер и снимаем расписание
                        AppDb.get(app).alarms().setEnabled(a.id, false);
                        AlarmScheduler.cancel(app, a.id);
                    } else {
                        AlarmScheduler.scheduleSync(app, a); // сразу планируем следующий
                    }
                }
                // snooze звонит даже для выключенного одноразового; если будильник
                // удалён или это snooze после «Проверить будильник» (id=0) — звук по погоде.

                Intent start = new Intent(app, AlarmService.class)
                        .setAction(AlarmService.ACTION_START);
                if (a != null) {
                    start.putExtra(AlarmScheduler.EXTRA_ALARM_ID, a.id)
                            .putExtra(AlarmService.EXTRA_SOUND_MODE, a.soundMode)
                            .putExtra(AlarmService.EXTRA_FIXED_SOUND, a.fixedSound);
                }
                ContextCompat.startForegroundService(app, start);
            } finally {
                pr.finish();
            }
        });
    }
}