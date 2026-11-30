package com.risemove.alarm;

import android.app.AlertDialog;
import android.os.Bundle;
import android.content.Intent;
import android.graphics.Color;
import android.text.format.DateFormat;
import android.widget.TextView;
import android.widget.Toast;
import java.util.Comparator;
import java.util.Date;

public final class MainActivity extends Screen {
    private static final String[] DAYS = {"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"};

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        AlarmStore store = new AlarmStore(this);
        restore(store);
        if (state == null && store.active() == null && !store.prefs.getBoolean("setupSeen", false)) {
            store.prefs.edit().putBoolean("setupSeen", true).apply();
            startActivity(new Intent(this, SetupActivity.class));
        }
    }

    @Override protected boolean watchForRingingAlarm() { return true; }

    @Override protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        AlarmStore store = new AlarmStore(this);
        layout();
        label("RISE & MOVE", 15, LIME, true);
        label("Your alarms", 42, Color.WHITE, true);
        Alarm next = store.alarms.stream().filter(alarm -> alarm.next > 0)
                .min(Comparator.comparingLong(alarm -> alarm.next)).orElse(null);
        if (next != null && AlarmScheduler.allowed(this)) {
            Date when = new Date(next.next);
            panel();
            label("NEXT ALARM", 13, LIME, true);
            label(DateFormat.getTimeFormat(this).format(when), 44, Color.WHITE, true);
            label(DateFormat.getMediumDateFormat(this).format(when) + " · " + next.goalLabel(), 15, MUTED, false);
            endPanel();
        }
        button("Add alarm", true, () -> openEditor(null));
        button("Challenge history", false, () -> startActivity(new Intent(this, HistoryActivity.class)));
        if (!AlarmScheduler.allowed(this) || !AlarmAccess.notifications(this) || !AlarmAccess.camera(this)
                || !AlarmAccess.fullScreen(this)) {
            button("Alarm permissions", false, () -> startActivity(new Intent(this, SetupActivity.class)));
        }
        if (store.alarms.isEmpty()) {
            label("Set a wake-up time and choose an activity to stop the alarm.", 17, MUTED, false);
        }
        store.alarms.sort(Comparator.comparingInt(alarm -> alarm.hour * 60 + alarm.minute));
        long now = System.currentTimeMillis();
        for (Alarm alarm : store.alarms) {
            panel();
            TextView time = label(displayTime(alarm.hour, alarm.minute), 32, Color.WHITE, true);
            time.setOnClickListener(view -> openEditor(alarm.id));
            label(alarm.title(), 19, Color.WHITE, true);
            String status = alarm.next == 0 ? "Off" : AlarmScheduler.allowed(this) ? "On" : "Permission needed";
            label(repeatLabel(alarm.days) + " · " + status, 15, MUTED, false);
            label(alarm.goalLabel(), 15, MUTED, false);
            if (alarm.canSkipNext(now) && AlarmScheduler.allowed(this)) {
                label("Next · " + displayDate(alarm.next), 15, MUTED, false);
                button("Skip next", false, () -> confirmSkip(alarm));
            }
            button("Edit alarm", false, () -> openEditor(alarm.id));
            button(alarm.next == 0 ? "Turn on" : "Turn off", false, () -> toggle(alarm.id));
            button("Duplicate alarm", false, () -> startActivity(new Intent(this, AlarmEditorActivity.class)
                    .putExtra(AlarmEditorActivity.COPY_FROM, alarm.id)));
            endPanel();
        }
    }

    private String displayDate(long time) {
        Date when = new Date(time);
        return DateFormat.getMediumDateFormat(this).format(when) + " · "
                + DateFormat.getTimeFormat(this).format(when);
    }

    private void confirmSkip(Alarm alarm) {
        long expected = alarm.next;
        new AlertDialog.Builder(this).setTitle("Skip the next alarm?")
                .setMessage(alarm.title() + "\nSkip " + displayDate(expected)
                        + "\nNext alarm " + displayDate(alarm.nextAfter(expected)))
                .setNegativeButton("Keep alarm", null)
                .setPositiveButton("Skip next", (dialog, which) -> {
                    AlarmStore store = new AlarmStore(this);
                    Alarm current = store.find(alarm.id);
                    if (current == null || !current.skipNext(expected, System.currentTimeMillis())) {
                        Toast.makeText(this, "The upcoming alarm changed.", Toast.LENGTH_SHORT).show();
                        render();
                    } else if (saveSchedule(store, current)) {
                        render();
                    }
                }).show();
    }

    private void toggle(String id) {
        AlarmStore store = new AlarmStore(this);
        Alarm alarm = store.find(id);
        if (alarm == null) return;
        if (alarm.next == 0 && !readyToSchedule()) {
            startActivity(new Intent(this, SetupActivity.class));
            return;
        }
        alarm.next = alarm.next == 0 ? alarm.nextAfter(System.currentTimeMillis()) : 0;
        if (saveSchedule(store, alarm)) render();
    }

    private void openEditor(String id) {
        startActivity(new Intent(this, AlarmEditorActivity.class).putExtra("id", id));
    }

    static String repeatLabel(int mask) {
        if (mask == 0) return "Once";
        if (mask == 127) return "Every day";
        if (mask == 31) return "Weekdays";
        if (mask == 96) return "Weekends";
        StringBuilder days = new StringBuilder();
        for (int index = 0; index < DAYS.length; index++) {
            if ((mask & (1 << index)) == 0) continue;
            if (days.length() > 0) days.append(", ");
            days.append(DAYS[index]);
        }
        return days.toString();
    }

    private void restore(AlarmStore store) {
        try {
            AlarmScheduler.restore(this, store);
        } catch (SecurityException error) {
            Toast.makeText(this, "Allow exact alarm access to restore saved alarms.", Toast.LENGTH_LONG).show();
        }
    }
}
