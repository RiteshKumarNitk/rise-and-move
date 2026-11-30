package com.risemove.alarm;

final class RepCounter {
    private int phase;
    private int consecutive;

    boolean update(double angle, double lowered, double raised) {
        if (!Double.isFinite(angle)) {
            reset();
            return false;
        }
        return update(angle >= raised, angle <= lowered);
    }

    boolean update(boolean atStart, boolean atEnd) {
        boolean matches = phase == 1 ? atEnd : atStart;
        consecutive = matches ? consecutive + 1 : 0;
        if (consecutive < 3) return false;
        consecutive = 0;
        if (phase == 2) {
            phase = 1;
            return true;
        }
        phase++;
        return false;
    }

    void reset() {
        phase = 0;
        consecutive = 0;
    }
}
