package com.risemove.alarm;

final class ExercisePose {
    private ExercisePose() {}

    // Pose arrays contain x/y pairs in the landmark order used by the caller.
    static double uprightTorso(float[] body) {
        if (body == null) return 0;
        double dx = (body[4] + body[6] - body[0] - body[2]) / 2;
        double dy = (body[5] + body[7] - body[1] - body[3]) / 2;
        double length = Math.hypot(dx, dy);
        return dy >= 18 && dy >= .65 * length ? length : 0;
    }

    static boolean armRaise(RepCounter reps, float[] body) {
        double torso = uprightTorso(body);
        if (torso == 0) {
            reps.reset();
            return false;
        }
        double leftHeight = (body[9] - body[1]) / torso;
        double rightHeight = (body[11] - body[3]) / torso;
        boolean start = leftHeight >= .55 && rightHeight >= .55;
        boolean raised = leftHeight <= .18 && rightHeight <= .18
                && Math.abs(body[8] - body[0]) >= .45 * torso
                && Math.abs(body[10] - body[2]) >= .45 * torso;
        return reps.update(start, raised);
    }

    static boolean march(RepCounter reps, float[] body) {
        double torso = uprightTorso(body);
        if (torso == 0) {
            reps.reset();
            return false;
        }
        double knees = (body[11] - body[9]) / torso;
        double ankles = (body[15] - body[13]) / torso;
        boolean grounded = Math.abs(knees) < .18 && Math.abs(ankles) < .18
                && body[9] > body[5] + .45 * torso && body[11] > body[7] + .45 * torso;
        boolean leftLifted = knees >= .42 && ankles >= .22;
        boolean rightLifted = knees <= -.42 && ankles <= -.22;
        return reps.update(grounded, leftLifted || rightLifted);
    }

    static boolean mountain(float[] body) {
        double torso = uprightTorso(body);
        if (torso == 0) return false;
        double feet = Math.abs(body[12] - body[14]) / torso;
        return Math.abs(body[13] - body[15]) < .18 * torso
                && feet >= .12 && feet <= 1.1
                && straightLeg(body, 0, torso) && straightLeg(body, 1, torso)
                && body[17] > body[1] + .55 * torso && body[19] > body[3] + .55 * torso;
    }

    static boolean tree(float[] body) {
        double torso = uprightTorso(body);
        return torso > 0 && (treeOnSide(body, 0, torso) || treeOnSide(body, 1, torso));
    }

    private static boolean treeOnSide(float[] body, int standingSide, double torso) {
        int standing = standingSide * 2;
        int raised = (1 - standingSide) * 2;
        double lift = body[13 + standing] - body[13 + raised];
        return straightLeg(body, standingSide, torso)
                && lift >= .28 * torso
                && Math.abs(body[12 + raised] - body[12 + standing]) <= .55 * torso
                && Math.abs(body[8 + raised] - body[12 + raised]) >= .28 * torso;
    }

    private static boolean straightLeg(float[] body, int side, double torso) {
        int offset = side * 2;
        return body[9 + offset] > body[5 + offset] + .4 * torso
                && body[13 + offset] > body[9 + offset] + .45 * torso
                && angle(body, 4 + offset, 8 + offset, 12 + offset) >= 150;
    }

    static boolean chair(float[] side) {
        if (side == null) return false;
        double torso = Math.hypot(side[4] - side[0], side[5] - side[1]);
        double knee = angle(side, 4, 6, 8);
        double reach = Math.hypot(side[2] - side[0], side[3] - side[1]);
        return torso >= 18 && side[5] - side[1] >= .45 * torso
                && side[7] > side[5] && side[9] - side[7] >= .5 * torso
                && knee >= 80 && knee <= 150 && reach >= .6 * torso
                && side[3] <= side[1] + .22 * torso;
    }

    static double angle(float[] points, int a, int vertex, int b) {
        double ax = points[a] - points[vertex], ay = points[a + 1] - points[vertex + 1];
        double bx = points[b] - points[vertex], by = points[b + 1] - points[vertex + 1];
        double lengths = Math.hypot(ax, ay) * Math.hypot(bx, by);
        if (lengths == 0) return Double.NaN;
        return Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, (ax * bx + ay * by) / lengths))));
    }
}
