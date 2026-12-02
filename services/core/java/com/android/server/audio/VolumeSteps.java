/*
 * Copyright (C) 2026 The MosaicOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.server.audio;

import android.media.AudioSystem;
import android.provider.Settings.Global;

enum VolumeSteps {
    MUSIC(AudioSystem.STREAM_MUSIC, Global.MAX_MUSIC_VOLUME,
            Global.DEFAULT_MAX_MUSIC_VOLUME),
    CALL(AudioSystem.STREAM_VOICE_CALL, Global.MAX_CALL_VOLUME,
            Global.DEFAULT_MAX_CALL_VOLUME),
    RING(AudioSystem.STREAM_RING, Global.MAX_RING_VOLUME,
            Global.DEFAULT_MAX_RING_VOLUME),
    NOTIFICATION(AudioSystem.STREAM_NOTIFICATION, Global.MAX_NOTIFICATION_VOLUME,
            Global.DEFAULT_MAX_NOTIFICATION_VOLUME),
    ALARM(AudioSystem.STREAM_ALARM, Global.MAX_ALARM_VOLUME,
            Global.DEFAULT_MAX_ALARM_VOLUME);

    final int stream;
    final String key;
    final String defaultKey;

    VolumeSteps(int stream, String key, String defaultKey) {
        this.stream = stream;
        this.key = key;
        this.defaultKey = defaultKey;
    }

    static int readChoice(int value, int deviceDefault) {
        return deviceDefault > 0 && value >= deviceDefault && value <= 100 ? value : deviceDefault;
    }

    static int rescale(int index, int min, int oldMax, int newMax) {
        if (oldMax <= min || newMax <= min || index <= min) return min;
        if (index >= oldMax) return newMax;
        long oldRange = (long) oldMax - min;
        return min + (int) (((long) (index - min) * (newMax - min) + oldRange / 2) / oldRange);
    }
}
