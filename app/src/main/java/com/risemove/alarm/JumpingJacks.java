package com.risemove.alarm;

final class JumpingJacks {
    static boolean isInView(float[] pose) {
        return pose != null && Math.abs(pose[0] - pose[2]) >= 18;
    }

    static boolean update(RepCounter repetitions, float[] pose) {
        // Coordinate pairs are shoulders, wrists and ankles, left side first.
        if (!isInView(pose)) {
            repetitions.reset();
            return false;
        }
        double width = Math.abs(pose[0] - pose[2]);
        double feet = Math.abs(pose[8] - pose[10]) / width;
        double leftHand = (pose[5] - pose[1]) / width;
        double rightHand = (pose[7] - pose[3]) / width;
        boolean closed = feet <= 1.1 && leftHand >= .35 && rightHand >= .35;
        boolean open = feet >= 1.6 && leftHand <= -.2 && rightHand <= -.2;
        return repetitions.update(closed, open);
    }
}
