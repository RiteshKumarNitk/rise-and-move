package com.risemove.alarm;

import android.Manifest;
import android.graphics.Color;
import android.os.Build;
import androidx.activity.result.contract.ActivityResultContracts;

public final class SetupActivity extends Screen {
    private final androidx.activity.result.ActivityResultLauncher<String> permission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> render());

    @Override protected boolean watchForRingingAlarm() { return true; }

    @Override protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        layout();
        label("RISE & MOVE", 15, LIME, true);
        label("Alarm setup", 40, Color.WHITE, true);
        panel();
        label("Exact alarms", 20, Color.WHITE, true);
        label("Ring at the time you choose.", 15, MUTED, false);
        accessButton(AlarmScheduler.allowed(this), "Allow exact alarms",
                () -> startActivity(AlarmAccess.exactSettings(this)));
        endPanel();

        panel();
        label("Alarm notifications", 20, Color.WHITE, true);
        label("Open the challenge from the alarm notification.", 15, MUTED, false);
        accessButton(AlarmAccess.notifications(this), "Enable notifications", () -> {
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    != android.content.pm.PackageManager.PERMISSION_GRANTED
                    && !new AlarmStore(this).prefs.getBoolean("askedNotifications", false)) {
                new AlarmStore(this).prefs.edit().putBoolean("askedNotifications", true).apply();
                permission.launch(Manifest.permission.POST_NOTIFICATIONS);
            } else startActivity(AlarmAccess.notificationSettings(this));
        });
        endPanel();

        panel();
        label("Camera", 20, Color.WHITE, true);
        label("Verify exercises on your phone. Camera video is discarded.", 15, MUTED, false);
        accessButton(AlarmAccess.camera(this), "Enable camera", this::requestCamera);
        endPanel();

        if (!AlarmAccess.fullScreen(this)) {
            panel();
            label("Lock-screen access", 20, Color.WHITE, true);
            label("Optional. Open the challenge over the lock screen when the alarm rings.", 15, MUTED, false);
            button("Allow full-screen alarms", false, () -> startActivity(AlarmAccess.fullScreenSettings(this)));
            endPanel();
        }
        button("Done", true, this::finish);
    }

    private void requestCamera() {
        AlarmStore store = new AlarmStore(this);
        if (!store.prefs.getBoolean("askedCamera", false)
                || shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)) {
            store.prefs.edit().putBoolean("askedCamera", true).apply();
            permission.launch(Manifest.permission.CAMERA);
        } else startActivity(AlarmAccess.appSettings(this));
    }

    private void accessButton(boolean granted, String title, Runnable action) {
        if (granted) label("Enabled", 15, LIME, true);
        else button(title, false, action);
    }
}
