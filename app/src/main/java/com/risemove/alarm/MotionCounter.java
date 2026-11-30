package com.risemove.alarm;

final class MotionCounter {
    private long priorTime;
    private float[] prior;
    private long activeMillis;

    void update(long now, float[] landmarks, double torsoLength) {
        if (prior != null && now > priorTime && now - priorTime <= 400) {
            double distance = 0;
            for (int i = 0; i < landmarks.length; i += 2) {
                distance += Math.hypot(landmarks[i] - prior[i], landmarks[i + 1] - prior[i + 1]);
            }
            double seconds = (now - priorTime) / 1000.0;
            double speed = distance / (landmarks.length / 2.0) / torsoLength / seconds;
            if (speed >= 0.45 && speed <= 8.0) activeMillis += now - priorTime;
        }
        prior = landmarks;
        priorTime = now;
    }

    int seconds() { return (int) (activeMillis / 1000); }

    void reset(int restoredSeconds) {
        activeMillis = restoredSeconds * 1000L;
        pause();
    }

    void pause() { prior = null; }
}
