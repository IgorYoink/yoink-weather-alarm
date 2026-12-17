package ru.yoink.weatheralarm;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;

public class AlarmService extends Service {

    public static final String ACTION_START   = "ru.yoink.weatheralarm.START";
    public static final String ACTION_TEST    = "ru.yoink.weatheralarm.TEST";
    public static final String ACTION_DISMISS = "ru.yoink.weatheralarm.DISMISS";
    public static final String ACTION_SNOOZE  = "ru.yoink.weatheralarm.SNOOZE";

    public static final String EXTRA_SOUND_MODE = "sound_mode";
    public static final String EXTRA_FIXED_SOUND = "fixed_sound";

    private static final String CHANNEL_ID = "alarm";
    private static final int NOTIF_ID = 1;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private MediaPlayer player;
    private PowerManager.WakeLock wakeLock;
    private boolean started;
    private float volume = 0.05f;

    private long curAlarmId;
    private int curSoundMode = Alarm.SOUND_WEATHER;
    private String curFixedSound = "default_sound";

    private final Runnable ramp = new Runnable() {
        @Override public void run() {
            if (player != null && volume < 1f) {
                volume = Math.min(1f, volume + 0.08f);
                player.setVolume(volume, volume);
                handler.postDelayed(this, 2000);
            }
        }
    };

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_START : intent.getAction();

        createChannel();
        ServiceCompat.startForeground(this, NOTIF_ID, buildNotification("Определяем погоду…"),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);

        if (ACTION_DISMISS.equals(action)) { shutdown(); return START_NOT_STICKY; }
        if (ACTION_SNOOZE.equals(action)) {
            AlarmScheduler.snooze(this, curAlarmId, 10); // 10 мин — до шага 4 (настройки)
            shutdown();
            return START_NOT_STICKY;
        }

        if (wakeLock == null) {
            wakeLock = getSystemService(PowerManager.class)
                    .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "yoink:weatheralarm");
            wakeLock.acquire(10 * 60 * 1000L);
        }

        if (!started) {
            started = true;
            boolean test = ACTION_TEST.equals(action);
            if (intent != null) {
                curAlarmId = intent.getLongExtra(AlarmScheduler.EXTRA_ALARM_ID, 0);
                curSoundMode = intent.getIntExtra(EXTRA_SOUND_MODE, Alarm.SOUND_WEATHER);
                String fs = intent.getStringExtra(EXTRA_FIXED_SOUND);
                if (fs != null) curFixedSound = fs;
            }
            new Thread(() -> {
                WeatherClient.Category cat = WeatherClient.currentWithFallback(this);
                handler.post(() -> {
                    boolean fixed = curSoundMode == Alarm.SOUND_FIXED;
                    notifyText(fixed ? "Мелодия: " + Sounds.labelForName(curFixedSound)
                            : "За окном: " + WeatherClient.label(cat));
                    play(fixed ? Sounds.byName(curFixedSound) : Sounds.forCategory(cat));
                    if (test) startActivity(new Intent(this, AlarmActivity.class)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                });
            }).start();
        }
        return START_NOT_STICKY;
    }

    private void play(int resId) {
        try {
            player = new MediaPlayer();
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            AssetFileDescriptor afd = getResources().openRawResourceFd(resId);
            player.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            afd.close();
            player.setLooping(true);
            player.prepare();
            player.setVolume(volume, volume);
            player.start();
            handler.postDelayed(ramp, 2000);
        } catch (Exception e) {
            notifyText("Ошибка звука: " + e.getMessage());
        }
    }

    private void createChannel() {
        NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "Будильник",
                NotificationManager.IMPORTANCE_HIGH);
        ch.setSound(null, null);
        getSystemService(NotificationManager.class).createNotificationChannel(ch);
    }

    private Notification buildNotification(String text) {
        PendingIntent fs = PendingIntent.getActivity(this, 0,
                new Intent(this, AlarmActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_alarm)
                .setContentTitle("Погодный будильник")
                .setContentText(text)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setOngoing(true).setSilent(true)
                .setFullScreenIntent(fs, true)
                .addAction(0, "Отключить", servicePi(ACTION_DISMISS, 1))
                .addAction(0, "Отложить 10 мин", servicePi(ACTION_SNOOZE, 2))
                .build();
    }

    private PendingIntent servicePi(String action, int req) {
        return PendingIntent.getForegroundService(this, req,
                new Intent(this, AlarmService.class).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private void notifyText(String text) {
        getSystemService(NotificationManager.class).notify(NOTIF_ID, buildNotification(text));
    }

    private void shutdown() {
        handler.removeCallbacksAndMessages(null);
        if (player != null) {
            try { player.stop(); } catch (Exception ignored) { }
            player.release();
            player = null;
        }
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    @Override public void onDestroy() { shutdown(); }
    @Override public IBinder onBind(Intent intent) { return null; }
}