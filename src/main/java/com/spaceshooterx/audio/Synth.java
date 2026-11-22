package com.spaceshooterx.audio;

import java.util.Random;

/** Small DSP toolkit used to synthesise every sound effect and music track (mono float buffers, 44.1 kHz). */
public final class Synth {
    private Synth() { }

    public static final int RATE = 44100;

    public static float[] buffer(double seconds) { return new float[(int) Math.ceil(seconds * RATE)]; }

    public static int samples(double seconds) { return (int) Math.round(seconds * RATE); }

    // ------------------------------------------------------------------ oscillators

    public enum Wave { SINE, SQUARE, SAW, TRIANGLE, PULSE25, NOISE }

    /** Band-limited-ish oscillator sample at phase 0..1. */
    public static double osc(Wave w, double phase, Random noise) {
        phase -= Math.floor(phase);
        return switch (w) {
            case SINE -> Math.sin(phase * 2 * Math.PI);
            case SQUARE -> phase < 0.5 ? 0.8 : -0.8;
            case PULSE25 -> phase < 0.25 ? 0.8 : -0.8;
            case SAW -> 2 * phase - 1;
            case TRIANGLE -> 1 - 4 * Math.abs(phase - 0.5);
            case NOISE -> noise.nextDouble() * 2 - 1;
        };
    }

    /**
     * Adds a tone into {@code out} starting at {@code start}: exponential pitch glide f0 -> f1,
     * attack / exponential decay envelope, optional vibrato.
     */
    public static void tone(float[] out, int start, double dur, Wave w, double f0, double f1, double vol,
                            double attack, double decayPower, double vibDepth, double vibRate, long seed) {
        Random rnd = new Random(seed);
        int n = samples(dur);
        double phase = 0;
        for (int i = 0; i < n && start + i < out.length; i++) {
            if (start + i < 0) continue;
            double t = i / (double) n;
            double f = f0 * Math.pow(f1 / f0, t);
            if (vibDepth > 0) f *= 1 + vibDepth * Math.sin(2 * Math.PI * vibRate * i / RATE);
            phase += f / RATE;
            double env = env(i / (double) RATE, dur, attack, decayPower);
            out[start + i] += (float) (osc(w, phase, rnd) * env * vol);
        }
    }

    /** Attack then a (1 - t)^p decay to zero at {@code dur}. */
    public static double env(double t, double dur, double attack, double p) {
        if (t < attack) return t / attack;
        double r = 1 - (t - attack) / Math.max(1e-6, dur - attack);
        return r <= 0 ? 0 : Math.pow(r, p);
    }

    /** Filtered noise burst with its own envelope. {@code lp0/lp1} sweep the low-pass cutoff. */
    public static void noise(float[] out, int start, double dur, double vol, double lp0, double lp1, double hp,
                             double attack, double decayPower, long seed) {
        Random rnd = new Random(seed);
        int n = samples(dur);
        double lpState = 0, hpState = 0, prev = 0;
        for (int i = 0; i < n && start + i < out.length; i++) {
            if (start + i < 0) continue;
            double t = i / (double) n;
            double cut = lp0 * Math.pow(lp1 / lp0, t);
            double a = lowpassCoef(cut);
            double x = rnd.nextDouble() * 2 - 1;
            lpState += a * (x - lpState);
            double y = lpState;
            if (hp > 0) {
                double ha = highpassCoef(hp);
                hpState = ha * (hpState + y - prev);
                prev = y;
                y = hpState;
            }
            out[start + i] += (float) (y * env(i / (double) RATE, dur, attack, decayPower) * vol);
        }
    }

    public static double lowpassCoef(double cutoff) {
        double x = 2 * Math.PI * cutoff / RATE;
        return x / (x + 1);
    }

    public static double highpassCoef(double cutoff) {
        double rc = 1 / (2 * Math.PI * cutoff);
        double dt = 1.0 / RATE;
        return rc / (rc + dt);
    }

    /** In-place one-pole low-pass with a cutoff that follows {@code cutoffAt(t)} (t in seconds). */
    public static void lowpass(float[] buf, int from, int to, java.util.function.DoubleUnaryOperator cutoffAt) {
        double s = 0;
        for (int i = Math.max(0, from); i < Math.min(buf.length, to); i++) {
            double a = lowpassCoef(cutoffAt.applyAsDouble((i - from) / (double) RATE));
            s += a * (buf[i] - s);
            buf[i] = (float) s;
        }
    }

    /** Resonant 2-pole low-pass (state-variable filter), applied in place. */
    public static void svfLowpass(float[] buf, int from, int to, double cutoff, double q) {
        double low = 0, band = 0;
        double f = 2 * Math.sin(Math.PI * Math.min(cutoff, RATE / 6.0) / RATE);
        double damp = 1 / Math.max(0.5, q);
        for (int i = Math.max(0, from); i < Math.min(buf.length, to); i++) {
            low += f * band;
            double high = buf[i] - low - damp * band;
            band += f * high;
            buf[i] = (float) low;
        }
    }

    /** Soft saturation, keeps peaks under control and adds warmth. */
    public static void softClip(float[] buf, double drive) {
        for (int i = 0; i < buf.length; i++) buf[i] = (float) Math.tanh(buf[i] * drive);
    }

    /** Scales so the loudest sample hits {@code peak}. */
    public static void normalize(float[] buf, double peak) {
        double max = 1e-9;
        for (float v : buf) max = Math.max(max, Math.abs(v));
        float k = (float) (peak / max);
        for (int i = 0; i < buf.length; i++) buf[i] *= k;
    }

    /** Short fades at both ends so nothing clicks. */
    public static void declick(float[] buf) {
        int n = Math.min(buf.length / 2, 120);
        for (int i = 0; i < n; i++) {
            float k = i / (float) n;
            buf[i] *= k;
            buf[buf.length - 1 - i] *= k;
        }
    }

    public static double noteHz(int midi) { return 440.0 * Math.pow(2, (midi - 69) / 12.0); }
}
