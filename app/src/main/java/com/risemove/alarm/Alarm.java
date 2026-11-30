package com.risemove.alarm;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.json.JSONException;
import org.json.JSONObject;

final class Alarm {
    String id = UUID.randomUUID().toString();
    String label = "";
    int hour = 7;
    int minute;
    int days;
    int activity;
    int goal = 5;
    String custom = "";
    int sound;
    boolean vibrate;
    long next;

    String title() {
        return label.isEmpty() ? "Wake-up alarm" : label;
    }

    String activityName() {
        Exercise exercise = Exercise.fromId(activity);
        return exercise == Exercise.CUSTOM_MOVEMENT && !custom.isEmpty() ? custom : exercise.label;
    }

    String goalLabel() {
        return activityName() + " · " + goal + (isTimed(activity) ? " sec" : " reps");
    }

    static boolean isTimed(int activity) { return Exercise.fromId(activity).isTimed(); }

    boolean canSkipNext(long now) { return days != 0 && next > now; }

    boolean skipNext(long expected, long now) {
        if (next != expected || !canSkipNext(now)) return false;
        next = nextAfter(expected);
        return true;
    }

    Alarm copySettings() {
        Alarm copy = new Alarm();
        copy.label = label;
        copy.hour = hour;
        copy.minute = minute;
        copy.days = days;
        copy.activity = activity;
        copy.goal = goal;
        copy.custom = custom;
        copy.sound = sound;
        copy.vibrate = vibrate;
        return copy;
    }

    long nextWhenSaved(Alarm previous, long now) {
        if (previous == null) return nextAfter(now);
        if (previous.next == 0 || (hour == previous.hour && minute == previous.minute
                && days == previous.days)) return previous.next;
        return nextAfter(now);
    }

    long nextAfter(long now) {
        ZoneId zone = ZoneId.systemDefault();
        LocalDate today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate();
        for (int offset = 0; offset <= 7; offset++) {
            LocalDate date = today.plusDays(offset);
            int bit = 1 << (date.getDayOfWeek().getValue() - 1);
            if (days != 0 && (days & bit) == 0) continue;
            long time = date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli();
            if (time > now) return time;
        }
        throw new IllegalStateException("No future alarm date");
    }

    JSONObject json() throws JSONException {
        return new JSONObject().put("id", id).put("label", label).put("hour", hour)
                .put("minute", minute).put("days", days).put("activity", activity)
                .put("goal", goal).put("custom", custom).put("sound", sound)
                .put("vibrate", vibrate).put("next", next);
    }

    static Alarm read(JSONObject json) {
        Alarm alarm = new Alarm();
        alarm.id = json.optString("id", alarm.id);
        alarm.label = json.optString("label");
        alarm.hour = json.optInt("hour", 7);
        alarm.minute = json.optInt("minute");
        alarm.days = json.optInt("days") & 127;
        Exercise exercise = Exercise.fromId(json.optInt("activity"));
        alarm.activity = exercise.id;
        alarm.goal = json.optInt("goal", exercise.defaultGoal());
        alarm.custom = json.optString("custom");
        alarm.sound = json.optInt("sound");
        alarm.vibrate = json.optBoolean("vibrate");
        alarm.next = json.optLong("next");
        return alarm;
    }
}
