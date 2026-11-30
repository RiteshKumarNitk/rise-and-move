package com.risemove.alarm;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

public final class AlarmReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        AlarmStore store = new AlarmStore(context);
        String action = intent.getAction();
        try {
            if (AlarmScheduler.FIRE.equals(action) && intent.getData() != null) {
                String id = intent.getData().getSchemeSpecificPart();
                long occurrence = intent.getLongExtra("occurrence", 0);
                long now = System.currentTimeMillis();
                if (store.fire(id, occurrence, now)) {
                    try {
                        AlarmScheduler.schedule(context, store.find(id));
                    } finally {
                        RingService.start(context);
                    }
                } else if (occurrence > now) {
                    Alarm current = store.find(id);
                    if (current != null && current.next == occurrence) AlarmScheduler.schedule(context, current);
                }
            } else if (AlarmScheduler.RESUME.equals(action)) {
                if (store.active() != null) RingService.start(context);
            } else if (Intent.ACTION_BOOT_COMPLETED.equals(action)
                    || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)
                    || "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED".equals(action)
                    || AlarmScheduler.FIRE.equals(action)) {
                AlarmScheduler.restore(context, store);
            }
        } catch (IllegalStateException | SecurityException error) {
            Log.e("RiseMove", "Could not deliver or restore alarms", error);
        }
    }
}
