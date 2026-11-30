package com.risemove.alarm;

import org.junit.Test;
import static org.junit.Assert.*;

public final class ExerciseTest {
    @Test public void categoriesPreserveLegacyIdsAndOfferDistinctExercises() {
        assertEquals(Exercise.PUSH_UPS, Exercise.fromId(0));
        assertEquals(Exercise.SQUATS, Exercise.fromId(1));
        assertEquals(Exercise.DANCE, Exercise.fromId(2));
        assertEquals(Exercise.CUSTOM_MOVEMENT, Exercise.fromId(3));
        assertEquals(Exercise.JUMPING_JACKS, Exercise.fromId(4));
        assertArrayEquals(new Exercise[]{Exercise.MOUNTAIN, Exercise.CHAIR, Exercise.TREE},
                Exercise.Category.YOGA.exercises());
        assertArrayEquals(new Exercise[]{Exercise.EVEN_BREATHING, Exercise.SLOW_EXHALE},
                Exercise.Category.BREATHING.exercises());
        assertEquals(24, Exercise.EVEN_BREATHING.defaultGoal());
        assertEquals(30, Exercise.SLOW_EXHALE.defaultGoal());
        for (Exercise exercise : Exercise.values()) {
            assertSame(exercise, Exercise.fromId(exercise.id));
        }
    }

    @Test public void poseTimerCountsOnlyAdjacentValidFramesAndResumesStoredSeconds() {
        PoseHoldTimer timer = new PoseHoldTimer();
        timer.reset(2);
        timer.update(100, true);
        timer.update(300, true);
        timer.update(500, true);
        timer.update(650, false);
        timer.update(900, true);
        timer.update(1100, true);
        timer.update(2000, true);
        assertEquals(2, timer.seconds());
        timer.update(2200, true);
        timer.update(2400, true);
        assertEquals(3, timer.seconds());
    }

    @Test public void yogaPosesRejectAnUnrelatedStance() {
        float[] standing = {75,65, 125,65, 80,125, 120,125, 81,180, 119,180, 81,238, 119,238, 54,135, 147,135};
        assertTrue(ExercisePose.mountain(standing));
        assertFalse(ExercisePose.tree(standing));
        float[] balance = standing.clone();
        balance[10] = 156;
        balance[11] = 166;
        balance[14] = 90;
        balance[15] = 216;
        assertTrue(ExercisePose.tree(balance));
        assertFalse(ExercisePose.mountain(balance));
        assertTrue(ExercisePose.chair(new float[]{90,70, 145,47, 65,132, 112,154, 105,211}));
        assertFalse(ExercisePose.chair(new float[]{90,70, 92,140, 90,130, 91,185, 91,240}));
        assertFalse(ExercisePose.mountain(null));
    }

    @Test public void armRaisesAndMarchesNeedAReturnToTheStartingPosition() {
        float[] armsDown = {75,65, 125,65, 80,125, 120,125, 55,140, 145,140};
        float[] armsUp = {75,65, 125,65, 80,125, 120,125, 40,65, 160,65};
        float[] feetDown = {75,65, 125,65, 80,125, 120,125, 81,180, 119,180, 81,238, 119,238};
        float[] kneeUp = {75,65, 125,65, 80,125, 120,125, 81,148, 119,180, 81,210, 119,238};
        RepCounter armReps = new RepCounter();
        RepCounter marchReps = new RepCounter();
        for (int i = 0; i < 3; i++) {
            assertFalse(ExercisePose.armRaise(armReps, armsDown));
            assertFalse(ExercisePose.march(marchReps, feetDown));
        }
        for (int i = 0; i < 5; i++) {
            assertFalse(ExercisePose.armRaise(armReps, armsUp));
            assertFalse(ExercisePose.march(marchReps, kneeUp));
        }
        for (int i = 0; i < 3; i++) {
            assertEquals(i == 2, ExercisePose.armRaise(armReps, armsDown));
            assertEquals(i == 2, ExercisePose.march(marchReps, feetDown));
        }
    }
}
