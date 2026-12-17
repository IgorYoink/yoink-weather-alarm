package ru.yoink.weatheralarm;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.util.Log;
import java.util.Calendar;

public class AlarmScheduler {
    public static final String EXTRA_ALARM_ID = "alarm_id";
    public static final String EXTRA_SNOOZE = "snooze";

    private static final String TAG = "AlarmScheduler";
    private static final int REQ_ALARM_BASE = 1000;    // + id будильника
    private static final int REQ_SNOOZE_BASE = 100000; // + id будильника
    private static final int REQ_LEGACY_DAILY = 100, REQ_LEGACY_SNOOZE = 101; // v0.2

    /** Ближайшее срабатывание с учётом дней недели. 0 — если маска пустая. */
    public static long nextTrigger(Alarm a, long now) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(now);
        cal.set(Calendar.HOUR_OF_DAY, a.hour);
        cal.set(Calendar.MINUTE, a.minute);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        if (a.daysMask == 0) { // одноразовый: сегодня, если ещё не прошло, иначе завтра
            if (cal.getTimeInMillis() <= now) cal.add(Calendar.DAY_OF_YEAR, 1);
            return cal.getTimeInMillis();
        }
        for (int i = 0; i < 8; i++) {
            if (cal.getTimeInMillis() > now) {
                int bit = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7; // Пн=0 … Вс=6
                if ((a.daysMask & (1 << bit)) != 0) return cal.getTimeInMillis();
            }
            cal.add(Calendar.DAY_OF_YEAR, 1); // add сохраняет настенное время при переходе DST
        }
        return 0;
    }

    /** Перепланировать всё из БД. Только на AppDb.IO. */
    public static void rescheduleAllSync(Context c) {
        for (Alarm a : AppDb.get(c).alarms().getAll()) {
            if (a.enabled) scheduleSync(c, a);
            else cancel(c, a.id);
        }
    }

    /** Поставить/обновить один будильник. Только на AppDb.IO. */
    public static void scheduleSync(Context c, Alarm a) {
        if (!a.enabled) { cancel(c, a.id); return; }
        long t = nextTrigger(a, System.currentTimeMillis());
        if (t > 0) set(c, t, REQ_ALARM_BASE + (int) a.id, a.id, false);
    }

    public static void snooze(Context c, long alarmId, int minutes) {
        set(c, System.currentTimeMillis() + minutes * 60_000L,
                REQ_SNOOZE_BASE + (int) alarmId, alarmId, true);
    }

    public static void cancel(Context c, long alarmId) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        am.cancel(pi(c, REQ_ALARM_BASE + (int) alarmId, alarmId, false));
        am.cancel(pi(c, REQ_SNOOZE_BASE + (int) alarmId, alarmId, true));
    }

    /** Снять PendingIntent'ы эпохи v0.2 (без extras). */
    public static void cancelLegacy(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        for (int req : new int[]{REQ_LEGACY_DAILY, REQ_LEGACY_SNOOZE}) {
            PendingIntent p = PendingIntent.getBroadcast(c, req,
                    new Intent(c, AlarmReceiver.class),
                    PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
            if (p != null) am.cancel(p);
        }
    }

    private static void set(Context c, long time, int req, long alarmId, boolean snooze) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        try {
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(time, showApp(c)),
                    pi(c, req, alarmId, snooze));
        } catch (SecurityException e) {
            // Разрешение точных будильников отозвано — не падаем в ресивере.
            Log.w(TAG, "setAlarmClock rejected", e);
        }
    }

    private static PendingIntent pi(Context c, int req, long alarmId, boolean snooze) {
        Intent i = new Intent(c, AlarmReceiver.class)
                .putExtra(EXTRA_ALARM_ID, alarmId)
                .putExtra(EXTRA_SNOOZE, snooze);
        return PendingIntent.getBroadcast(c, req, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent showApp(Context c) {
        return PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}