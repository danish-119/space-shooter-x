package com.spaceshooterx.audio;

import java.util.Random;

import static com.spaceshooterx.audio.Synth.*;

/**
 * A tiny step sequencer + synth band (kick, snare, hats, bass, pad, arpeggio, lead) that renders the
 * game's soundtrack. Output is interleaved stereo float at 44.1 kHz.
 */
public final class MusicComposer {
    private MusicComposer() { }

    /** Bumped whenever the composition changes, so cached renders are rebuilt. */
    public static final int VERSION = 3;

    private static final class Track {
        final float[] l, r;
        final double bpm;
        final int steps; // 16th-note steps
        Track(double bpm, int bars) {
            this.bpm = bpm;
            this.steps = bars * 16;
            int n = samples(stepLen(bpm) * steps);
            l = new float[n];
            r = new float[n];
        }
        double step() { return stepLen(bpm); }
        int at(double stepIndex) { return (int) Math.round(stepIndex * step() * RATE); }
    }

    private static double stepLen(double bpm) { return 60.0 / bpm / 4.0; }

    public static float[] render(Music m) {
        return switch (m) {
            case MENU -> menu();
            case BATTLE_A -> battle(128, 52, new int[][] { { 0, 3, 7 }, { -4, 0, 3 }, { -9, -5, -2 }, { -2, 2, 5 } }, 11, false);
            case BATTLE_B -> battle(136, 50, new int[][] { { 0, 3, 7 }, { -4, -1, 3 }, { -7, -4, 0 }, { -5, -2, 2 } }, 23, true);
            case BOSS -> boss();
            case VICTORY -> sting(true);
            case DEFEAT -> sting(false);
        };
    }

    // ------------------------------------------------------------------ instruments (write into both channels)

    private static void put(Track t, int start, float[] mono, double pan, double vol) {
        double gl = Math.cos((pan + 1) * Math.PI / 4) * vol, gr = Math.sin((pan + 1) * Math.PI / 4) * vol;
        for (int i = 0; i < mono.length; i++) {
            int j = start + i;
            if (j >= t.l.length) j -= t.l.length; // wrap so loop tails ring into the start seamlessly
            if (j < 0) continue;
            t.l[j] += (float) (mono[i] * gl);
            t.r[j] += (float) (mono[i] * gr);
        }
    }

    private static void kick(Track t, double step, double vol) {
        float[] b = buffer(0.32);
        tone(b, 0, 0.3, Wave.SINE, 150, 42, 1.0, 0.001, 1.6, 0, 0, 1);
        noise(b, 0, 0.012, 0.5, 6000, 3000, 0, 0.0005, 1, 2);
        put(t, t.at(step), b, 0, vol);
    }

    private static void snare(Track t, double step, double vol, long seed) {
        float[] b = buffer(0.22);
        noise(b, 0, 0.2, 0.8, 7000, 2500, 400, 0.001, 2.2, seed);
        tone(b, 0, 0.1, Wave.TRIANGLE, 230, 170, 0.5, 0.001, 2, 0, 0, seed);
        put(t, t.at(step), b, 0.05, vol);
    }

    private static void hat(Track t, double step, double vol, boolean open, long seed) {
        float[] b = buffer(open ? 0.16 : 0.045);
        noise(b, 0, open ? 0.15 : 0.04, 0.7, 14000, 9000, 7000, 0.0005, open ? 1.4 : 2.5, seed);
        put(t, t.at(step), b, 0.25, vol);
    }

    private static void bass(Track t, double step, double lenSteps, int midi, double vol, double cutoff) {
        double dur = lenSteps * t.step() * 0.95;
        float[] b = buffer(dur);
        double f = noteHz(midi);
        tone(b, 0, dur, Wave.SAW, f, f, 0.6, 0.004, 0.6, 0, 0, midi);
        tone(b, 0, dur, Wave.SQUARE, f * 0.5, f * 0.5, 0.35, 0.004, 0.6, 0, 0, midi + 1);
        svfLowpass(b, 0, b.length, cutoff, 1.6);
        put(t, t.at(step), b, 0, vol);
    }

    private static void pad(Track t, double step, double lenSteps, int[] chord, double vol, double cutoff, long seed) {
        double dur = lenSteps * t.step() + 0.4;
        for (int k = 0; k < chord.length; k++) {
            float[] b = buffer(dur);
            double f = noteHz(chord[k]);
            for (int d = -1; d <= 1; d++) {
                double det = 1 + d * 0.006;
                Synth.tone(b, 0, dur, Wave.SAW, f * det, f * det, 0.22, Math.min(0.5, dur * 0.3), 0.5, 0.003, 4.5 + d, seed + k * 3 + d);
            }
            svfLowpass(b, 0, b.length, cutoff, 0.9);
            put(t, t.at(step), b, (k - 1) * 0.55, vol);
        }
    }

    private static void pluck(Track t, double step, int midi, double vol, double pan, Wave w, double cutoff, double dur) {
        float[] b = buffer(dur);
        double f = noteHz(midi);
        tone(b, 0, dur, w, f, f, 0.6, 0.002, 2.2, 0, 0, midi);
        svfLowpass(b, 0, b.length, cutoff, 2.2);
        put(t, t.at(step), b, pan, vol);
        // ping-pong echo
        put(t, t.at(step + 3), scaled(b, 0.35), -pan, vol);
        put(t, t.at(step + 6), scaled(b, 0.15), pan, vol);
    }

    private static void lead(Track t, double step, double lenSteps, int midi, double vol) {
        double dur = lenSteps * t.step() * 0.98 + 0.06;
        float[] b = buffer(dur);
        double f = noteHz(midi);
        tone(b, 0, dur, Wave.SQUARE, f, f, 0.4, 0.01, 0.35, 0.012, 5.5, midi);
        tone(b, 0, dur, Wave.SAW, f * 1.003, f * 1.003, 0.3, 0.01, 0.35, 0.012, 5.2, midi + 7);
        svfLowpass(b, 0, b.length, 3200, 1.4);
        put(t, t.at(step), b, -0.15, vol);
        put(t, t.at(step + 3), scaled(b, 0.3), 0.4, vol);
    }

    private static float[] scaled(float[] b, double k) {
        float[] o = new float[b.length];
        for (int i = 0; i < b.length; i++) o[i] = (float) (b[i] * k);
        return o;
    }

    private static float[] finish(Track t, double drive) {
        float[] out = new float[t.l.length * 2];
        double max = 1e-9;
        for (int i = 0; i < t.l.length; i++) max = Math.max(max, Math.max(Math.abs(t.l[i]), Math.abs(t.r[i])));
        double k = 1.0 / max;
        for (int i = 0; i < t.l.length; i++) {
            out[i * 2] = (float) (Math.tanh(t.l[i] * k * drive) * 0.9);
            out[i * 2 + 1] = (float) (Math.tanh(t.r[i] * k * drive) * 0.9);
        }
        return out;
    }

    // ------------------------------------------------------------------ compositions

    /** Calm, spacious menu theme in A minor: pads, a slow arpeggio and a heartbeat kick. */
    private static float[] menu() {
        Track t = new Track(92, 16);
        int root = 57; // A3
        int[][] prog = { { 0, 3, 7, 10 }, { -4, 0, 3, 7 }, { -9, -5, -2, 3 }, { -2, 2, 5, 9 } }; // Am7 Fmaj7 C(add) G
        int[] arpOrder = { 0, 1, 2, 3, 2, 1, 2, 3 };
        for (int bar = 0; bar < 16; bar++) {
            int[] c = prog[(bar / 2) % 4];
            double s0 = bar * 16;
            if (bar % 2 == 0) {
                int[] chord = new int[c.length];
                for (int i = 0; i < c.length; i++) chord[i] = root + c[i];
                pad(t, s0, 32, chord, 0.5, 1400, bar);
                bass(t, s0, 30, root - 12 + c[0], 0.55, 300);
            }
            for (int k = 0; k < 8; k++) {
                if (bar < 2 && k % 2 == 1) continue;
                int note = root + 12 + c[arpOrder[k] % c.length];
                pluck(t, s0 + k * 2, note, 0.22, (k % 2 == 0) ? -0.4 : 0.4, Wave.TRIANGLE, 2600, 0.5);
            }
            if (bar >= 4) {
                kick(t, s0, 0.45);
                kick(t, s0 + 10, 0.3);
                hat(t, s0 + 8, 0.12, true, bar);
            }
            if (bar >= 8 && bar % 4 == 0) {
                int[] mel = { 12, 10, 7, 3 };
                for (int k = 0; k < 4; k++) lead(t, s0 + k * 4, 3.5, root + mel[k] + c[0] + 12, 0.12);
            }
        }
        return finish(t, 1.4);
    }

    /** Driving battle loop: four-on-the-floor, rolling 8th bass, 16th arpeggio and a hook melody. */
    private static float[] battle(double bpm, int root, int[][] prog, long seed, boolean syncopated) {
        Track t = new Track(bpm, 16);
        Random rnd = new Random(seed);
        int[] hook = new int[16];
        int[] scale = { 0, 3, 5, 7, 10, 12, 15 };
        for (int i = 0; i < 16; i++) hook[i] = rnd.nextInt(4) == 0 ? -1 : scale[rnd.nextInt(scale.length)];
        for (int bar = 0; bar < 16; bar++) {
            int[] c = prog[bar % 4];
            double s0 = bar * 16;
            int[] chord = new int[c.length];
            for (int i = 0; i < c.length; i++) chord[i] = root + 12 + c[i];
            pad(t, s0, 16, chord, 0.28, 1100, bar + seed);
            // bass: 8ths with octave jumps
            for (int k = 0; k < 8; k++) {
                int n = root - 12 + c[0] + ((k % 4 == 3) ? 12 : 0);
                bass(t, s0 + k * 2, 1.8, n, 0.55, 500 + (bar % 4) * 120);
            }
            // drums
            for (int beat = 0; beat < 4; beat++) kick(t, s0 + beat * 4, 0.8);
            if (syncopated) kick(t, s0 + 14, 0.5);
            snare(t, s0 + 4, 0.55, seed + bar);
            snare(t, s0 + 12, 0.55, seed + bar + 1);
            for (int h = 0; h < 16; h++) hat(t, s0 + h, h % 4 == 2 ? 0.22 : 0.12, h % 8 == 6, seed + h);
            // 16th arpeggio from bar 4
            if (bar >= 4) {
                for (int k = 0; k < 16; k++) {
                    int note = root + 24 + c[k % c.length] + (k % 8 >= 4 ? 12 : 0);
                    pluck(t, s0 + k, note, 0.09, k % 2 == 0 ? -0.5 : 0.5, Wave.PULSE25, 3000, 0.12);
                }
            }
            // hook melody in bars 8-15
            if (bar >= 8) {
                for (int k = 0; k < 8; k++) {
                    int h = hook[(k + (bar % 2) * 8)];
                    if (h >= 0) lead(t, s0 + k * 2, 1.7, root + 12 + h + (bar % 4 == 3 ? 2 : 0), 0.16);
                }
            }
        }
        return finish(t, 1.6);
    }

    /** Boss theme in C minor: half-time snare, double-kick bursts, chromatic bass and a menacing lead. */
    private static float[] boss() {
        Track t = new Track(148, 16);
        int root = 48;
        int[][] prog = { { 0, 3, 7 }, { -4, 0, 3 }, { -2, 2, 5 }, { -1, 2, 7 } }; // Cm Ab Bb G
        int[] riff = { 0, 0, 12, 0, 1, 0, 12, 0, 0, 0, 10, 0, 7, 0, 6, 3 };
        for (int bar = 0; bar < 16; bar++) {
            int[] c = prog[(bar / 2) % 4];
            double s0 = bar * 16;
            int[] chord = new int[c.length];
            for (int i = 0; i < c.length; i++) chord[i] = root + 12 + c[i];
            pad(t, s0, 16, chord, 0.3, 900, bar);
            for (int k = 0; k < 16; k++) bass(t, s0 + k, 0.9, root - 12 + c[0] + riff[k], 0.5, 700);
            kick(t, s0, 0.9);
            kick(t, s0 + 3, 0.6);
            kick(t, s0 + 6, 0.8);
            kick(t, s0 + 10, 0.8);
            if (bar % 4 == 3) for (int k = 12; k < 16; k++) kick(t, s0 + k, 0.55);
            snare(t, s0 + 8, 0.7, bar);
            for (int h = 0; h < 16; h += 2) hat(t, s0 + h, 0.16, h == 14, bar + h);
            if (bar >= 4) {
                int[] mel = { 7, 8, 7, 3, 2, 3, 0, -1 };
                for (int k = 0; k < 8; k++) lead(t, s0 + k * 2, 1.8, root + 24 + mel[(k + bar) % 8] + c[0], 0.14);
            }
        }
        return finish(t, 1.8);
    }

    /** Short victory fanfare or defeat lament (plays once). */
    private static float[] sting(boolean win) {
        Track t = new Track(win ? 120 : 76, 3);
        int root = win ? 60 : 57;
        if (win) {
            int[] notes = { 0, 4, 7, 12, 16, 19, 24 };
            for (int i = 0; i < notes.length; i++) pluck(t, i * 1.0, root + notes[i], 0.3, (i % 2 == 0) ? -0.3 : 0.3, Wave.SQUARE, 4000, 0.4);
            pad(t, 7, 34, new int[] { root, root + 4, root + 7, root + 12 }, 0.6, 2200, 3);
            bass(t, 7, 30, root - 12, 0.6, 400);
            kick(t, 7, 0.7);
            hat(t, 7, 0.3, true, 9);
        } else {
            int[] notes = { 12, 10, 7, 3, 0 };
            for (int i = 0; i < notes.length; i++) lead(t, i * 4, 3.6, root + notes[i], 0.22);
            pad(t, 0, 40, new int[] { root - 12, root - 9, root - 5 }, 0.55, 800, 5);
            bass(t, 16, 30, root - 24, 0.5, 250);
        }
        return finish(t, 1.3);
    }
}
