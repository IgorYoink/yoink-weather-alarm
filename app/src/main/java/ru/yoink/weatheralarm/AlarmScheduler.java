package ru.yoink.weatheralarm;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import java.util.Calendar;

public class AlarmScheduler {
    private static final int REQ_DAILY = 100, REQ_SNOOZE = 101;

    public static long nextTriggerTime(Context c) {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, Prefs.getInt(c, "hour", 7));
        cal.set(Calendar.MINUTE, Prefs.getInt(c, "minute", 0));
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        if (cal.getTimeInMillis() <= System.currentTimeMillis()) cal.add(Calendar.DAY_OF_YEAR, 1);
        return cal.getTimeInMillis();
    }

    public static void scheduleDaily(Context c) {
        set(c, nextTriggerTime(c), REQ_DAILY);
    }

    public static void snooze(Context c, int minutes) {
        set(c, System.currentTimeMillis() + minutes * 60_000L, REQ_SNOOZE);
    }

    public static void cancelAll(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        am.cancel(pi(c, REQ_DAILY));
        am.cancel(pi(c, REQ_SNOOZE));
    }

    private static void set(Context c, long time, int req) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        am.setAlarmClock(new AlarmManager.AlarmClockInfo(time, showApp(c)), pi(c, req));
    }

    private static PendingIntent pi(Context c, int req) {
        return PendingIntent.getBroadcast(c, req, new Intent(c, AlarmReceiver.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent showApp(Context c) {
        return PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}