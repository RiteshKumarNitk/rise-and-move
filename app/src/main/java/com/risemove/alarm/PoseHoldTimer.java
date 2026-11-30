package com.risemove.alarm;

final class PoseHoldTimer {
    private static final long MAX_FRAME_GAP = 400;
    private long previousFrame = -1;
    private long verifiedMillis;

    void update(long timestamp, boolean valid) {
        if (!valid) {
            pause();
            return;
        }
        long delta = timestamp - previousFrame;
        if (previousFrame >= 0 && delta > 0 && delta <= MAX_FRAME_GAP) verifiedMillis += delta;
        previousFrame = timestamp;
    }

    int seconds() { return (int) (verifiedMillis / 1000); }

    void reset(int seconds) {
        verifiedMillis = seconds * 1000L;
        pause();
    }

    void pause() { previousFrame = -1; }
}
