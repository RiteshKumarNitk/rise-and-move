package com.risemove.alarm;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** All alarm transitions run on the main thread and persist as a single snapshot. */
final class AlarmStore {
    static final String STATE = "state";
    private static final int HISTORY_LIMIT = 30;
    final SharedPreferences prefs;
    final List<Alarm> alarms = new ArrayList<>();
    final List<Completion> history = new ArrayList<>();
    private final List<Session> queue = new ArrayList<>();

    record Completion(String alarm, String activity, int count, boolean timed, long completedAt) {
        Completion(JSONObject json) throws JSONException {
            this(json.getString("alarm"), json.getString("activity"),
                    json.getInt("count"), json.getBoolean("timed"), json.getLong("completedAt"));
        }

        JSONObject json() throws JSONException {
            return new JSONObject().put("alarm", alarm).put("activity", activity)
                    .put("count", count).put("timed", timed).put("completedAt", completedAt);
        }
    }

    static final class Session {
        final Alarm alarm;
        final long occurrence;
        int count;

        Session(Alarm alarm, long occurrence, int count) {
            this.alarm = alarm;
            this.occurrence = occurrence;
            this.count = count;
        }
    }

    AlarmStore(Context context) {
        this(context.getSharedPreferences("alarm", Context.MODE_PRIVATE));
    }

    AlarmStore(SharedPreferences prefs) {
        this.prefs = prefs;
        String state = prefs.getString(STATE, null);
        if (state == null) {
            if (prefs.contains("hour")) migrate();
            return;
        }
        try {
            JSONObject json = new JSONObject(state);
            JSONArray saved = json.getJSONArray("alarms");
            for (int i = 0; i < saved.length(); i++) alarms.add(Alarm.read(saved.getJSONObject(i)));
            JSONArray ringing = json.getJSONArray("queue");
            for (int i = 0; i < ringing.length(); i++) {
                JSONObject entry = ringing.getJSONObject(i);
                queue.add(new Session(Alarm.read(entry.getJSONObject("alarm")),
                        entry.getLong("occurrence"), entry.getInt("count")));
            }
            JSONArray completed = json.optJSONArray("history");
            if (completed != null) {
                for (int i = 0; i < Math.min(completed.length(), HISTORY_LIMIT); i++) {
                    history.add(new Completion(completed.getJSONObject(i)));
                }
            }
        } catch (JSONException error) {
            throw new IllegalStateException("Alarm data could not be loaded", error);
        }
    }

    private void migrate() {
        Alarm alarm = new Alarm();
        alarm.hour = prefs.getInt("hour", 7);
        alarm.minute = prefs.getInt("minute", 0);
        alarm.activity = prefs.getInt("activity", 0);
        alarm.goal = Alarm.isTimed(alarm.activity) ? prefs.getInt("seconds", 15) : prefs.getInt("repetitions", 5);
        alarm.custom = prefs.getString("custom", "");
        alarm.next = prefs.getLong("scheduled", 0);
        alarms.add(alarm);
        persist();
    }

    Alarm find(String id) {
        for (Alarm alarm : alarms) if (alarm.id.equals(id)) return alarm;
        return null;
    }

    Session active() {
        return queue.isEmpty() ? null : queue.get(0);
    }

    boolean fire(String id, long occurrence, long now) {
        Alarm alarm = find(id);
        if (alarm == null || occurrence <= 0 || occurrence > now || alarm.next != occurrence) return false;
        try {
            queue.add(new Session(Alarm.read(alarm.json()), occurrence, 0));
        } catch (JSONException error) {
            throw new IllegalStateException(error);
        }
        alarm.next = alarm.days == 0 ? 0 : alarm.nextAfter(Math.max(now, occurrence));
        return persist();
    }

    boolean advance(String id, long occurrence, int count) {
        Session active = active();
        if (active == null || !active.alarm.id.equals(id) || active.occurrence != occurrence
                || count != active.count + 1 || count > active.alarm.goal) return false;
        if (count == active.alarm.goal) {
            queue.remove(0);
            history.add(0, new Completion(active.alarm.title(), active.alarm.activityName(),
                    count, Alarm.isTimed(active.alarm.activity), System.currentTimeMillis()));
            if (history.size() > HISTORY_LIMIT) history.remove(HISTORY_LIMIT);
        } else active.count = count;
        return persist();
    }

    boolean persist() {
        try {
            JSONArray saved = new JSONArray();
            for (Alarm alarm : alarms) saved.put(alarm.json());
            JSONArray ringing = new JSONArray();
            for (Session entry : queue) {
                ringing.put(new JSONObject().put("alarm", entry.alarm.json())
                        .put("occurrence", entry.occurrence).put("count", entry.count));
            }
            JSONArray completed = new JSONArray();
            for (Completion entry : history) completed.put(entry.json());
            String state = new JSONObject().put("alarms", saved).put("queue", ringing)
                    .put("history", completed).toString();
            String previous = prefs.getString(STATE, null);
            if (prefs.edit().putString(STATE, state).commit()) return true;
            prefs.edit().putString(STATE, previous).commit();
            return false;
        } catch (JSONException error) {
            throw new IllegalStateException(error);
        }
    }
}
