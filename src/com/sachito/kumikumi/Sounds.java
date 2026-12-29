package com.sachito.kumikumi;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioDeviceCallback;
import android.media.AudioDeviceInfo;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.media.SoundPool;
import android.os.Handler;
import android.os.HandlerThread;

/** A mallet note per tile, so that a solution plays a small tune. */
final class Sounds {
    /** Pentatonic, so that any order sounds right. Playback rates over C5. */
    private static final float[] SCALE = {.749f, .841f, 1, 1.122f, 1.26f, 1.498f};

    private final SoundPool pool;
    private final int note, slide, win;
    private final AudioManager audio;
    private final HandlerThread thread = new HandlerThread("sound lag");
    private final Handler aside;
    private final Runnable measuring = this::measure;
    private volatile int lag = 50;
    boolean on;

    private final AudioDeviceCallback devices = new AudioDeviceCallback() {
        @Override public void onAudioDevicesAdded(AudioDeviceInfo[] added) {
            again();
        }

        @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] removed) {
            again();
        }

        /** Once the sound has really moved to the other device. */
        private void again() {
            aside.removeCallbacks(measuring);
            aside.postDelayed(measuring, 700);
        }
    };

    Sounds(Context c) {
        pool = new SoundPool.Builder().setMaxStreams(6).setAudioAttributes(new AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
        note = pool.load(c, R.raw.note, 1);
        slide = pool.load(c, R.raw.slide, 1);
        win = pool.load(c, R.raw.win, 1);
        audio = c.getSystemService(AudioManager.class);
        thread.start();
        aside = new Handler(thread.getLooper());
        aside.post(measuring);
        audio.registerAudioDeviceCallback(devices, aside);
    }

    /** Milliseconds between asking for a sound and hearing it: little with the speaker, a quarter of a second with Bluetooth. */
    int lag() {
        return lag;
    }

    /** Wakes the sound output, which sleeps after a few seconds of silence, so that the first note is not later than the others. */
    void wake() {
        play(note, 0, 1);
    }

    /** Asks a track that never plays. Android has the number but no public way to it, hence the fallback. */
    private void measure() {
        AudioTrack t = null;
        try {
            t = new AudioTrack.Builder().setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build())
                .setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(AudioTrack.getNativeOutputSampleRate(AudioManager.STREAM_MUSIC))
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build()).build();
            int all = (int) AudioTrack.class.getMethod("getLatency").invoke(t);
            lag = Math.max(0, Math.min(400, all - 1000 * t.getBufferSizeInFrames() / t.getSampleRate()));
        } catch (ReflectiveOperationException | RuntimeException e) {
            lag = wireless() ? 240 : 50;
        } finally {
            if (t != null) t.release();
        }
    }

    private boolean wireless() {
        for (AudioDeviceInfo d : audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
            int type = d.getType();
            if (type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || type == AudioDeviceInfo.TYPE_BLE_HEADSET || type == AudioDeviceInfo.TYPE_BLE_SPEAKER) return true;
        }
        return false;
    }

    private void play(int sound, float volume, float rate) {
        if (on) pool.play(sound, volume, volume, 1, 0, rate);
    }

    void tile(int tile) {
        play(note, .6f, SCALE[tile]);
    }

    /** 3, 2, 1. */
    void count(int left) {
        play(note, .7f, left == 3 ? .749f : left == 2 ? .841f : 1);
    }

    void card() {
        play(slide, .8f, 1);
    }

    void win() {
        play(win, .8f, 1);
    }

    void over() {
        play(note, .8f, .53f);
    }

    void release() {
        audio.unregisterAudioDeviceCallback(devices);
        thread.quit();
        pool.release();
    }
}
