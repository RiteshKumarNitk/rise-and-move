package com.risemove.alarm;

import android.content.SharedPreferences;
import java.lang.reflect.Proxy;
import java.time.ZonedDateTime;
import java.util.HashMap;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.*;

public final class AlarmStateTest {
    @Test public void incompleteAlarmSurvivesReloadAndOnlyFinalRepCompletesIt() {
        SharedPreferences storage = preferences(Map.of());
        AlarmStore store = new AlarmStore(storage);
        Alarm alarm = addAlarm(store, 1000, 5);
        assertTrue(store.fire(alarm.id, 1000, 1000));
        assertFalse(store.fire(alarm.id, 1000, 1000));
        assertFalse(store.advance(alarm.id, 1000, 5));
        for (int count = 1; count < 5; count++) {
            store = new AlarmStore(storage);
            assertTrue(store.advance(alarm.id, 1000, count));
        }
        store = new AlarmStore(storage);
        assertEquals(4, store.active().count);
        assertFalse(store.advance(alarm.id, 2000, 5));
        assertTrue(store.advance(alarm.id, 1000, 5));
        assertNull(new AlarmStore(storage).active());
        assertEquals(0, new AlarmStore(storage).find(alarm.id).next);
    }

    @Test public void overlappingAlarmsRunInOrderAndKeepOriginalConfiguration() {
        SharedPreferences storage = preferences(Map.of());
        AlarmStore store = new AlarmStore(storage);
        Alarm first = addAlarm(store, 1000, 2);
        Alarm second = addAlarm(store, 2000, 3);
        assertTrue(store.fire(first.id, 1000, 1100));
        assertTrue(store.fire(second.id, 2000, 2100));
        assertFalse(store.advance(second.id, 2000, 1));
        store.find(first.id).goal = 1;
        store.alarms.remove(store.find(second.id));
        assertTrue(store.persist());

        store = new AlarmStore(storage);
        assertEquals(first.id, store.active().alarm.id);
        assertTrue(store.advance(first.id, 1000, 1));
        assertNotNull(store.active());
        assertTrue(store.advance(first.id, 1000, 2));
        assertEquals(second.id, store.active().alarm.id);
        assertEquals(0, store.active().count);
        assertEquals(3, store.active().alarm.goal);
    }

    @Test public void recurrenceMovesToNextSelectedDayAndRejectsStaleOccurrence() {
        ZonedDateTime monday = ZonedDateTime.now().with(java.time.DayOfWeek.MONDAY)
                .withHour(7).withMinute(0).withSecond(0).withNano(0);
        long due = monday.toInstant().toEpochMilli();
        AlarmStore store = new AlarmStore(preferences(Map.of()));
        Alarm alarm = addAlarm(store, due, 2);
        alarm.days = 1 | 4;
        assertTrue(store.persist());
        assertTrue(store.fire(alarm.id, due, due));
        assertEquals(monday.plusDays(2).toInstant().toEpochMilli(), store.find(alarm.id).next);
        assertFalse(store.fire(alarm.id, due, due + 1000));
    }

    @Test public void skippingPersistsAndLeavesTheNextRepeatEligibleToRing() {
        ZonedDateTime monday = ZonedDateTime.now().with(java.time.DayOfWeek.MONDAY)
                .withHour(7).withMinute(0).withSecond(0).withNano(0);
        long due = monday.toInstant().toEpochMilli();
        long wednesday = monday.plusDays(2).toInstant().toEpochMilli();
        SharedPreferences storage = preferences(Map.of());
        AlarmStore store = new AlarmStore(storage);
        Alarm alarm = addAlarm(store, due, 5);
        alarm.days = 1 | 4;

        assertFalse(alarm.skipNext(due, due));
        assertFalse(alarm.skipNext(due + 1, due - 1000));
        assertTrue(alarm.skipNext(due, due - 1000));
        assertTrue(store.persist());

        store = new AlarmStore(storage);
        Alarm saved = store.find(alarm.id);
        assertEquals(wednesday, saved.next);
        assertEquals(5, saved.goal);
        assertFalse(store.fire(alarm.id, due, due));
        assertFalse(store.fire(alarm.id, wednesday, wednesday - 1000));
        assertNull(store.active());
        assertTrue(store.fire(alarm.id, wednesday, wednesday));
        assertEquals(monday.plusDays(7).toInstant().toEpochMilli(), saved.next);
    }

    @Test public void metadataEditsKeepTheSkippedDateButScheduleEditsRecalculate() throws Exception {
        long now = ZonedDateTime.now().with(java.time.DayOfWeek.MONDAY)
                .withHour(6).withMinute(0).withSecond(0).withNano(0).toInstant().toEpochMilli();
        Alarm saved = new Alarm();
        saved.next = saved.nextAfter(now);
        assertFalse(saved.skipNext(saved.next, now));
        saved.days = 127;
        assertTrue(saved.skipNext(saved.next, now));

        Alarm draft = Alarm.read(saved.json());
        draft.label = "Weekday workout";
        draft.sound = 1;
        draft.goal = 8;
        assertEquals(saved.next, draft.nextWhenSaved(saved, now));
        draft.hour++;
        assertEquals(draft.nextAfter(now), draft.nextWhenSaved(saved, now));
        assertNotEquals(saved.next, draft.nextWhenSaved(saved, now));
        draft.next = 0;
        assertFalse(draft.canSkipNext(now));
    }

    @Test public void legacyAlarmRetainsTimeAndCustomMovementGoal() {
        SharedPreferences legacy = preferences(Map.of(
                "hour", 8, "minute", 20, "activity", 3, "seconds", 35,
                "custom", "Stretch", "scheduled", 123456L));
        Alarm migrated = new AlarmStore(legacy).alarms.get(0);
        assertEquals(8, migrated.hour);
        assertEquals(20, migrated.minute);
        assertEquals(35, migrated.goal);
        assertEquals("Stretch", migrated.activityName());
        assertEquals(123456L, migrated.next);
        assertEquals(migrated.id, new AlarmStore(legacy).alarms.get(0).id);
    }

    @Test public void duplicatedAlarmCopiesSettingsWithoutCopyingItsScheduledOccurrence() throws Exception {
        long now = ZonedDateTime.now().withHour(6).withMinute(0).withSecond(0).withNano(0)
                .toInstant().toEpochMilli();
        SharedPreferences storage = preferences(Map.of());
        AlarmStore store = new AlarmStore(storage);
        Alarm original = addAlarm(store, 0, 25);
        original.label = "Morning";
        original.hour = 8;
        original.minute = 15;
        original.days = 127;
        original.activity = Exercise.CUSTOM_MOVEMENT.id;
        original.custom = "Stretch";
        original.sound = 1;
        original.vibrate = true;
        original.next = original.nextAfter(now);
        assertTrue(original.skipNext(original.next, now));
        assertTrue(store.persist());

        Alarm copy = original.copySettings();
        assertNotEquals(original.id, copy.id);
        assertEquals(0, copy.next);
        var expected = original.json().put("id", copy.id).put("next", 0L);
        var copied = copy.json();
        for (var keys = expected.keys(); keys.hasNext();) {
            String key = keys.next();
            assertEquals(key, expected.get(key), copied.get(key));
        }
        assertEquals(1, new AlarmStore(storage).alarms.size());

        copy.label = "Trip";
        copy.minute = 30;
        copy.next = copy.nextWhenSaved(null, now);
        store.alarms.add(copy);
        assertTrue(store.persist());

        AlarmStore saved = new AlarmStore(storage);
        assertEquals(2, saved.alarms.size());
        assertEquals("Morning", saved.find(original.id).label);
        assertEquals(original.next, saved.find(original.id).next);
        assertEquals(30, saved.find(copy.id).minute);
        assertTrue(copy.next < original.next);
    }

    @Test public void partialRepsAndStationaryTimeDoNotCount() {
        RepCounter reps = new RepCounter();
        for (int angle : new int[]{170, 170, 170, 105, 105, 105, 170, 170}) {
            assertFalse(reps.update(angle, 105, 155));
        }
        reps.reset();
        assertFalse(reps.update(170, 105, 155));
        for (int angle : new int[]{170, 170, 105, 105, 105, 170, 170}) {
            assertFalse(reps.update(angle, 105, 155));
        }
        assertTrue(reps.update(170, 105, 155));

        MotionCounter motion = new MotionCounter();
        motion.reset(3);
        motion.update(100, new float[]{0, 0}, 100);
        motion.update(200, new float[]{0, 0}, 100);
        assertEquals(3, motion.seconds());
        for (int i = 1; i <= 10; i++) motion.update(200 + i * 100L, new float[]{i * 10, 0}, 100);
        assertEquals(4, motion.seconds());
        motion.pause();
        motion.update(1500, new float[]{200, 0}, 100);
        assertEquals(4, motion.seconds());
    }

    @Test public void jumpingJacksRequireBothArmsAndFeetAndResetWhenPoseIsLost() {
        RepCounter reps = new RepCounter();
        float[] closed = {50, 100, 90, 100, 40, 150, 100, 150, 60, 200, 80, 200};
        float[] armsOnly = {50, 100, 90, 100, 40, 70, 100, 70, 60, 200, 80, 200};
        float[] open = {50, 100, 90, 100, 40, 70, 100, 70, 30, 200, 110, 200};
        for (float[] pose : new float[][]{closed, armsOnly, closed, open, null, closed}) {
            for (int frame = 0; frame < 3; frame++) assertFalse(JumpingJacks.update(reps, pose));
        }
        for (int frame = 0; frame < 3; frame++) assertFalse(JumpingJacks.update(reps, open));
        assertFalse(JumpingJacks.update(reps, closed));
        assertFalse(JumpingJacks.update(reps, closed));
        assertTrue(JumpingJacks.update(reps, closed));
    }

    @Test public void onlyCompletedAlarmAddsHistoryAndVibrationSurvivesReload() {
        SharedPreferences storage = preferences(Map.of());
        AlarmStore store = new AlarmStore(storage);
        Alarm alarm = addAlarm(store, 1000, 2);
        alarm.activity = Exercise.JUMPING_JACKS.id;
        alarm.vibrate = true;
        alarm.label = "Morning";
        assertTrue(store.persist());

        store = new AlarmStore(storage);
        assertTrue(store.find(alarm.id).vibrate);
        assertTrue(store.fire(alarm.id, 1000, 1000));
        assertTrue(store.advance(alarm.id, 1000, 1));
        assertTrue(new AlarmStore(storage).history.isEmpty());
        assertTrue(store.advance(alarm.id, 1000, 2));
        assertFalse(store.advance(alarm.id, 1000, 2));

        var history = new AlarmStore(storage).history;
        assertEquals(1, history.size());
        assertEquals("Morning", history.get(0).alarm());
        assertEquals("Jumping jacks", history.get(0).activity());
        assertEquals(2, history.get(0).count());
        assertFalse(history.get(0).timed());
    }

    private static Alarm addAlarm(AlarmStore store, long next, int goal) {
        Alarm alarm = new Alarm();
        alarm.next = next;
        alarm.goal = goal;
        store.alarms.add(alarm);
        assertTrue(store.persist());
        return alarm;
    }

    private static SharedPreferences preferences(Map<String, Object> seed) {
        Map<String, Object> values = new HashMap<>(seed);
        ClassLoader loader = AlarmStateTest.class.getClassLoader();
        return (SharedPreferences) Proxy.newProxyInstance(loader, new Class<?>[]{SharedPreferences.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "contains" -> values.containsKey(args[0]);
                    case "getString", "getInt", "getLong" -> values.getOrDefault(args[0], args[1]);
                    case "edit" -> {
                        Map<String, Object> changes = new HashMap<>();
                        yield Proxy.newProxyInstance(loader, new Class<?>[]{SharedPreferences.Editor.class},
                                (editor, operation, parameters) -> switch (operation.getName()) {
                                    case "putString" -> {
                                        changes.put((String) parameters[0], parameters[1]);
                                        yield editor;
                                    }
                                    case "commit" -> {
                                        changes.forEach((key, value) -> {
                                            if (value == null) values.remove(key);
                                            else values.put(key, value);
                                        });
                                        yield true;
                                    }
                                    default -> throw new UnsupportedOperationException(operation.getName());
                                });
                    }
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }
}
