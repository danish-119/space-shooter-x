package com.spaceshooterx.engine;

/** Easing curves and small interpolation helpers used by every animation. */
public final class Ease {
    private Ease() { }

    public static double clamp01(double t) { return t < 0 ? 0 : (t > 1 ? 1 : t); }

    public static double lerp(double a, double b, double t) { return a + (b - a) * t; }

    public static double outCubic(double t) { t = clamp01(t); double u = 1 - t; return 1 - u * u * u; }

    public static double inCubic(double t) { t = clamp01(t); return t * t * t; }

    public static double inOutCubic(double t) {
        t = clamp01(t);
        return t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2;
    }

    public static double outQuint(double t) { t = clamp01(t); return 1 - Math.pow(1 - t, 5); }

    public static double outBack(double t) {
        t = clamp01(t);
        double c1 = 1.70158, c3 = c1 + 1;
        return 1 + c3 * Math.pow(t - 1, 3) + c1 * Math.pow(t - 1, 2);
    }

    public static double outElastic(double t) {
        t = clamp01(t);
        if (t == 0 || t == 1) return t;
        return Math.pow(2, -10 * t) * Math.sin((t * 10 - 0.75) * (2 * Math.PI / 3)) + 1;
    }

    /** Frame-rate independent exponential approach of {@code current} toward {@code target}. */
    public static double approach(double current, double target, double sharpness, double dt) {
        return target + (current - target) * Math.exp(-sharpness * dt);
    }

    /** 0 -> 1 -> 0 pulse with the given period in seconds. */
    public static double pulse(double time, double period) {
        return 0.5 - 0.5 * Math.cos(time * 2 * Math.PI / period);
    }
}
