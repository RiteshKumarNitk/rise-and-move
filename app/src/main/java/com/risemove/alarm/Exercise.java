package com.risemove.alarm;

import java.util.Arrays;

enum Exercise {
    PUSH_UPS(0, "Push-ups", Category.STRENGTH, Mode.REPS,
            "Place your phone low and show your side. Start with straight arms."),
    SQUATS(1, "Squats", Category.STRENGTH, Mode.REPS,
            "Show your side from shoulders to ankles. Start standing."),
    DANCE(2, "Dance", Category.CARDIO, Mode.MOVEMENT,
            "Step back until your upper body is visible. Keep moving to build up time."),
    CUSTOM_MOVEMENT(3, "Custom movement", Category.CUSTOM, Mode.MOVEMENT,
            "Step back until your upper body is visible. Keep moving to build up time."),
    JUMPING_JACKS(4, "Jumping jacks", Category.CARDIO, Mode.REPS,
            "Face the camera with your hands and feet in view. Start with your feet together and hands down."),
    ARM_RAISES(5, "Side arm raises", Category.STRENGTH, Mode.REPS,
            "Face the camera and leave room on either side. Raise both arms to shoulder height, then lower them."),
    MARCHING(6, "March in place", Category.CARDIO, Mode.REPS,
            "Face the camera with your feet in view. Lift one knee at a time and put your foot back down."),
    MOUNTAIN(7, "Mountain pose", Category.YOGA, Mode.HOLD,
            "Face the camera. Stand tall with both feet planted, knees straight and arms relaxed at your sides."),
    CHAIR(8, "Chair pose", Category.YOGA, Mode.HOLD,
            "Turn sideways. Bend your knees, sit your hips back and reach your arms forward and up."),
    TREE(9, "Tree pose", Category.YOGA, Mode.HOLD,
            "Face the camera. Balance on one leg and place the raised foot against your standing ankle or calf."),
    EVEN_BREATHING(10, "Even breathing", Category.BREATHING, Mode.BREATHING,
            "Sit or stand comfortably in view. Follow the on-screen breathing cues at an easy pace.", 4, 4),
    SLOW_EXHALE(11, "Longer exhale", Category.BREATHING, Mode.BREATHING,
            "Sit or stand comfortably in view. Follow the on-screen breathing cues at an easy pace.", 4, 6);

    enum Category {
        STRENGTH("Strength"), CARDIO("Cardio & movement"), YOGA("Yoga"),
        BREATHING("Breathing"), CUSTOM("Custom");

        final String label;
        Category(String label) { this.label = label; }

        Exercise[] exercises() {
            return Arrays.stream(Exercise.values()).filter(exercise -> exercise.category == this)
                    .toArray(Exercise[]::new);
        }
    }

    enum Mode { REPS, MOVEMENT, HOLD, BREATHING }

    final int id;
    final String label;
    final Category category;
    final Mode mode;
    final String instructions;
    final int inhaleSeconds;
    final int exhaleSeconds;

    Exercise(int id, String label, Category category, Mode mode, String instructions) {
        this(id, label, category, mode, instructions, 0, 0);
    }

    Exercise(int id, String label, Category category, Mode mode, String instructions,
             int inhaleSeconds, int exhaleSeconds) {
        this.id = id;
        this.label = label;
        this.category = category;
        this.mode = mode;
        this.instructions = instructions;
        this.inhaleSeconds = inhaleSeconds;
        this.exhaleSeconds = exhaleSeconds;
    }

    static Exercise fromId(int id) {
        for (Exercise exercise : values()) if (exercise.id == id) return exercise;
        return PUSH_UPS;
    }

    boolean isTimed() { return mode != Mode.REPS; }

    int cycleSeconds() { return inhaleSeconds + exhaleSeconds; }

    int defaultGoal() {
        if (mode == Mode.BREATHING) return 3 * cycleSeconds();
        return isTimed() ? 15 : 5;
    }
}
