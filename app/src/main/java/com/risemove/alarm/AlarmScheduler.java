package com.risemove.alarm;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;

final class AlarmScheduler {
    static final String FIRE = "com.risemove.alarm.FIRE";
    static final String RESUME = "com.risemove.alarm.RESUME";
    private static final String RECOVERY = "recovery";

    static boolean allowed(Context context) {
        return Build.VERSION.SDK_INT < 31 || context.getSystemService(AlarmManager.class).canScheduleExactAlarms();
    }

    static void schedule(Context context, Alarm alarm) {
        if (alarm.next == 0) {
            cancel(context, alarm.id);
            return;
        }
        set(context, FIRE, alarm.id, alarm.next, alarm.next);
    }

    private static void set(Context context, String action, String id, long when, long occurrence) {
        PendingIntent show = PendingIntent.getActivity(context, 0,
                new Intent(context, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        context.getSystemService(AlarmManager.class).setAlarmClock(
                new AlarmManager.AlarmClockInfo(when, show),
                operation(context, action, id, occurrence, PendingIntent.FLAG_UPDATE_CURRENT));
    }

    static void cancel(Context context, String id) {
        PendingIntent operation = operation(context, FIRE, id, 0, PendingIntent.FLAG_NO_CREATE);
        if (operation != null) {
            context.getSystemService(AlarmManager.class).cancel(operation);
            operation.cancel();
        }
    }

    static void restore(Context context, AlarmStore store) {
        if (!allowed(context)) return;
        long now = System.currentTimeMillis();
        for (Alarm alarm : store.alarms) {
            if (alarm.next > 0) set(context, FIRE, alarm.id, Math.max(now + 1000, alarm.next), alarm.next);
        }
        if (store.active() != null && !RingService.running) {
            set(context, RESUME, RECOVERY, now + 1000, 0);
        }
    }

    static void cancelRecovery(Context context) {
        PendingIntent operation = operation(context, RESUME, RECOVERY, 0, PendingIntent.FLAG_NO_CREATE);
        if (operation != null) context.getSystemService(AlarmManager.class).cancel(operation);
    }

    private static PendingIntent operation(Context context, String action, String id, long occurrence, int flags) {
        return PendingIntent.getBroadcast(context, 0, new Intent(context, AlarmReceiver.class)
                .setAction(action).setData(Uri.fromParts("risemove", id, null))
                .putExtra("occurrence", occurrence),
                PendingIntent.FLAG_IMMUTABLE | flags);
    }
}
