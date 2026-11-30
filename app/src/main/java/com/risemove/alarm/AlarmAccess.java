package com.risemove.alarm;

import android.Manifest;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

final class AlarmAccess {
    static boolean notifications(Context context) {
        RingService.createChannel(context);
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        return manager.areNotificationsEnabled()
                && manager.getNotificationChannel(RingService.CHANNEL).getImportance()
                        != NotificationManager.IMPORTANCE_NONE;
    }

    static boolean camera(Context context) {
        return context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED;
    }

    static boolean fullScreen(Context context) {
        return Build.VERSION.SDK_INT < 34
                || context.getSystemService(NotificationManager.class).canUseFullScreenIntent();
    }

    static Intent appSettings(Context context) {
        return new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri(context));
    }

    static Intent exactSettings(Context context) {
        return new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, packageUri(context));
    }

    static Intent fullScreenSettings(Context context) {
        return new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, packageUri(context));
    }

    static Intent notificationSettings(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager.areNotificationsEnabled()) {
            return new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.getPackageName())
                    .putExtra(Settings.EXTRA_CHANNEL_ID, RingService.CHANNEL);
        }
        return new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.getPackageName());
    }

    private static Uri packageUri(Context context) {
        return Uri.parse("package:" + context.getPackageName());
    }
}
