package ru.yoink.weatheralarm;

import android.content.Context;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Database(entities = {Alarm.class}, version = 1, exportSchema = true)
public abstract class AppDb extends RoomDatabase {
    public abstract AlarmDao alarms();

    /** Единственный поток для всех операций с БД (и для goAsync в ресиверах). */
    public static final ExecutorService IO = Executors.newSingleThreadExecutor();

    private static volatile AppDb instance;

    public static AppDb get(Context c) {
        AppDb db = instance;
        if (db == null) {
            synchronized (AppDb.class) {
                db = instance;
                if (db == null) {
                    db = Room.databaseBuilder(c.getApplicationContext(),
                            AppDb.class, "weather_alarm.db").build();
                    instance = db;
                }
            }
        }
        return db;
    }

    /** Однократный перенос будильника v0.2 из SharedPreferences. Вызывать на IO. */
    public static void migrateLegacyPrefs(Context c) {
        if (Prefs.getBoolean(c, "room_migrated", false)) return;
        AppDb db = get(c);
        if (db.alarms().count() == 0 && Prefs.has(c, "hour")) {
            Alarm a = new Alarm();
            a.hour = Prefs.getInt(c, "hour", 7);
            a.minute = Prefs.getInt(c, "minute", 0);
            a.daysMask = Alarm.DAYS_ALL;        // v0.2 был ежедневным
            a.soundMode = Alarm.SOUND_WEATHER;  // v0.2 всегда по погоде
            a.vibrate = false;                  // в v0.2 вибрации не было
            a.enabled = Prefs.getBoolean(c, "enabled", false);
            a.createdAt = System.currentTimeMillis();
            db.alarms().insert(a);
        }
        AlarmScheduler.cancelLegacy(c);         // снимаем старые PI (req 100/101)
        Prefs.putBoolean(c, "room_migrated", true);
        AlarmScheduler.rescheduleAllSync(c);
    }
}