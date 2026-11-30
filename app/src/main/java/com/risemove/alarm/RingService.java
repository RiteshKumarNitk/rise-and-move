package com.risemove.alarm;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.Log;

public final class RingService extends Service {
    static final String CHANNEL = "ring";
    private static final int NOTIFICATION = 1;
    static boolean running;

    private SharedPreferences prefs;
    private MediaPlayer player;
    private Vibrator vibration;
    private String alarmId;
    private long occurrence;
    private boolean foreground;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refreshState = this::refresh;
    private final SharedPreferences.OnSharedPreferenceChangeListener listener = (changed, key) -> {
        if (AlarmStore.STATE.equals(key)) {
            handler.removeCallbacks(refreshState);
            handler.post(refreshState);
        }
    };

    static void start(Context context) {
        context.startForegroundService(new Intent(context, RingService.class));
    }

    static void createChannel(Context context) {
        NotificationChannel channel = new NotificationChannel(CHANNEL, "Wake-up alarms",
                NotificationManager.IMPORTANCE_HIGH);
        channel.setSound(null, null);
        context.getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }

    @Override public void onCreate() {
        super.onCreate();
        running = true;
        createChannel(this);
        prefs = new AlarmStore(this).prefs;
        prefs.registerOnSharedPreferenceChangeListener(listener);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        refresh();
        return foreground ? START_STICKY : START_NOT_STICKY;
    }

    private void refresh() {
        AlarmStore.Session active = new AlarmStore(this).active();
        if (active == null) {
            releasePlayer();
            stopVibration();
            if (foreground) stopForeground(STOP_FOREGROUND_REMOVE);
            foreground = false;
            occurrence = 0;
            alarmId = null;
            stopSelf();
            return;
        }
        Alarm alarm = active.alarm;
        if (foreground && occurrence == active.occurrence && alarm.id.equals(alarmId)) return;

        alarmId = alarm.id;
        occurrence = active.occurrence;
        PendingIntent open = PendingIntent.getActivity(this, 1, ChallengeActivity.liveIntent(this),
                PendingIntent.FLAG_IMMUTABLE);
        Notification notification = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setCategory(Notification.CATEGORY_ALARM)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setContentTitle("Alarm ringing · " + alarm.title())
                .setContentText("Complete " + alarm.goalLabel() + " to stop the alarm.")
                .setContentIntent(open)
                .setFullScreenIntent(open, true)
                .setOngoing(true).build();
        startForeground(NOTIFICATION, notification);
        foreground = true;
        AlarmScheduler.cancelRecovery(this);

        releasePlayer();
        stopVibration();
        if (alarm.vibrate) startVibration();
        player = AlarmSounds.create(this, alarm.sound);
        if (player == null && alarm.sound != 0) player = AlarmSounds.create(this, 0);
        if (player == null) return;
        try {
            player.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
            player.setLooping(true);
            player.start();
        } catch (RuntimeException failure) {
            Log.e("RiseMove", "Unable to start alarm sound", failure);
            releasePlayer();
        }
    }

    private void releasePlayer() {
        if (player != null) player.release();
        player = null;
    }

    private void startVibration() {
        Vibrator device = getSystemService(Vibrator.class);
        if (device == null || !device.hasVibrator()) return;
        try {
            device.vibrate(VibrationEffect.createWaveform(new long[]{0, 350, 200, 350, 1100}, 0),
                    new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());
            vibration = device;
        } catch (RuntimeException failure) {
            Log.w("RiseMove", "Unable to start alarm vibration", failure);
        }
    }

    private void stopVibration() {
        if (vibration != null) vibration.cancel();
        vibration = null;
    }

    @Override public void onDestroy() {
        prefs.unregisterOnSharedPreferenceChangeListener(listener);
        handler.removeCallbacks(refreshState);
        releasePlayer();
        stopVibration();
        running = false;
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
