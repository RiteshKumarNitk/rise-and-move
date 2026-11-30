package com.risemove.alarm;

import android.graphics.Color;
import android.os.Bundle;
import android.text.format.DateFormat;
import java.util.Date;
import java.util.List;

public final class HistoryActivity extends Screen {
    @Override protected boolean watchForRingingAlarm() { return true; }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        layout();
        label("Challenge history", 39, Color.WHITE, true);
        button("Back to alarms", false, this::finish);
        List<AlarmStore.Completion> history = new AlarmStore(this).history;
        if (history.isEmpty()) {
            label("Completed alarm challenges will appear here.", 17, MUTED, false);
            return;
        }

        for (AlarmStore.Completion entry : history) {
            Date when = new Date(entry.completedAt());
            panel();
            label(entry.activity(), 23, Color.WHITE, true);
            label(entry.alarm() + " · " + entry.count() + (entry.timed() ? " seconds" : " reps"),
                    16, LIME, false);
            label(DateFormat.getMediumDateFormat(this).format(when) + " · "
                    + DateFormat.getTimeFormat(this).format(when), 15, MUTED, false);
            endPanel();
        }
    }
}
