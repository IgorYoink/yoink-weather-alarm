package ru.yoink.weatheralarm;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        final PendingResult pr = goAsync();
        final Context app = context.getApplicationContext();
        AppDb.IO.execute(() -> {
            try {
                AppDb.migrateLegacyPrefs(app);
                AlarmScheduler.rescheduleAllSync(app);
            } finally {
                pr.finish();
            }
        });
    }
}