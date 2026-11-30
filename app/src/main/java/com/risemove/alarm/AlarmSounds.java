package com.risemove.alarm;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.util.Log;

final class AlarmSounds {
    static final String[] NAMES = {"Morning chime", "Pulse"};

    static MediaPlayer create(Context context, int sound) {
        int resource = sound == 1 ? R.raw.pulse_tone : R.raw.wake_tone;
        AudioAttributes attributes = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();
        try {
            return MediaPlayer.create(context, resource, attributes, 0);
        } catch (RuntimeException error) {
            Log.e("RiseMove", "Could not load alarm sound", error);
            return null;
        }
    }
}
