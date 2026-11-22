package com.spaceshooterx.audio;

import static com.spaceshooterx.audio.Synth.*;

/**
 * Every sound effect in the game, each synthesised from code. {@link #volume} is the mix level,
 * {@link #limit} caps how many copies may play at once (so rapid fire never turns into mush).
 */
public enum Sfx {
    SHOOT_PULSE(0.20, 3), SHOOT_SCATTER(0.22, 3), SHOOT_PLASMA(0.32, 3), SHOOT_SEEKER(0.20, 3), MISSILE(0.22, 3),
    ENEMY_SHOT(0.20, 4), ENEMY_SHOT_HEAVY(0.28, 3),
    HIT(0.18, 4), HIT_ARMOR(0.18, 3),
    EXPLODE_S(0.45, 5), EXPLODE_M(0.6, 4), EXPLODE_L(0.8, 3), BOSS_DIE(1.0, 1),
    PLAYER_HIT(0.75, 2), SHIELD_HIT(0.5, 2), SHIELD_DOWN(0.6, 1),
    PICKUP_POWER(0.55, 2), PICKUP_CREDIT(0.22, 4), PICKUP(0.5, 2), REPAIR(0.5, 1),
    BOMB(1.0, 1), ABILITY(0.6, 1), DASH(0.55, 2), CHRONO(0.6, 1), EMP(0.7, 1), NOVA(0.9, 1), OVERDRIVE(0.6, 1),
    LASER_CHARGE(0.35, 3), LASER_FIRE(0.45, 3), LIGHTNING(0.7, 2), STRIKE_WARN(0.25, 3), MINE_BEEP(0.25, 3),
    WARNING(0.6, 1), WARP(0.6, 1), STAGE_START(0.6, 1), LOW_HULL(0.4, 1), COMBO_UP(0.35, 2), SPAWN(0.2, 2),
    UI_HOVER(0.16, 2), UI_CLICK(0.4, 2), UI_BACK(0.35, 2), UI_ERROR(0.45, 1), UI_PURCHASE(0.6, 1), UI_TOGGLE(0.35, 2),
    LEVEL_UP(0.7, 1), ACHIEVEMENT(0.7, 1), STAR(0.6, 3), TICK(0.15, 2);

    public final double volume;
    public final int limit;

    Sfx(double volume, int limit) {
        this.volume = volume;
        this.limit = limit;
    }

    /** Synthesises the sound. Pure function of the enum constant, so results can be cached. */
    float[] render() {
        float[] b;
        long s = ordinal() * 7919L;
        switch (this) {
            case SHOOT_PULSE -> {
                b = buffer(0.09);
                tone(b, 0, 0.08, Wave.SQUARE, 1500, 600, 0.5, 0.002, 2.2, 0, 0, s);
                tone(b, 0, 0.06, Wave.SINE, 2600, 1400, 0.4, 0.001, 2, 0, 0, s);
                noise(b, 0, 0.02, 0.25, 8000, 4000, 2000, 0.001, 1, s);
            }
            case SHOOT_SCATTER -> {
                b = buffer(0.14);
                noise(b, 0, 0.12, 0.8, 5000, 900, 300, 0.001, 2, s);
                tone(b, 0, 0.1, Wave.SQUARE, 420, 160, 0.35, 0.001, 2, 0, 0, s);
            }
            case SHOOT_PLASMA -> {
                b = buffer(0.3);
                tone(b, 0, 0.28, Wave.SAW, 520, 140, 0.55, 0.004, 1.6, 0.02, 30, s);
                tone(b, 0, 0.25, Wave.SINE, 160, 60, 0.6, 0.002, 1.5, 0, 0, s);
                svfLowpass(b, 0, b.length, 2400, 1.8);
            }
            case SHOOT_SEEKER, MISSILE -> {
                b = buffer(0.2);
                noise(b, 0, 0.18, 0.7, 1200, 6000, 400, 0.01, 1.4, s);
                tone(b, 0, 0.16, Wave.TRIANGLE, 700, 1400, 0.3, 0.005, 1.5, 0, 0, s);
            }
            case ENEMY_SHOT -> {
                b = buffer(0.12);
                tone(b, 0, 0.11, Wave.TRIANGLE, 900, 380, 0.6, 0.002, 1.8, 0, 0, s);
                tone(b, 0, 0.08, Wave.SQUARE, 450, 200, 0.15, 0.002, 2, 0, 0, s);
            }
            case ENEMY_SHOT_HEAVY -> {
                b = buffer(0.22);
                tone(b, 0, 0.2, Wave.SQUARE, 260, 110, 0.4, 0.003, 1.6, 0, 0, s);
                noise(b, 0, 0.12, 0.4, 2000, 400, 0, 0.002, 2, s);
                svfLowpass(b, 0, b.length, 1800, 1.2);
            }
            case HIT -> {
                b = buffer(0.05);
                noise(b, 0, 0.04, 0.6, 9000, 3000, 1500, 0.001, 3, s);
                tone(b, 0, 0.03, Wave.SQUARE, 1800, 1200, 0.25, 0.001, 3, 0, 0, s);
            }
            case HIT_ARMOR -> {
                b = buffer(0.08);
                tone(b, 0, 0.07, Wave.TRIANGLE, 3200, 2600, 0.4, 0.001, 3, 0, 0, s);
                tone(b, 0, 0.07, Wave.SINE, 4700, 4400, 0.25, 0.001, 3, 0, 0, s);
            }
            case EXPLODE_S -> {
                b = buffer(0.45);
                noise(b, 0, 0.42, 1.0, 5000, 300, 0, 0.002, 2.2, s);
                tone(b, 0, 0.3, Wave.SINE, 140, 40, 0.9, 0.002, 1.5, 0, 0, s);
            }
            case EXPLODE_M -> {
                b = buffer(0.8);
                noise(b, 0, 0.75, 1.0, 4000, 180, 0, 0.002, 2, s);
                noise(b, samples(0.04), 0.5, 0.5, 9000, 2000, 1500, 0.001, 3, s + 1);
                tone(b, 0, 0.5, Wave.SINE, 110, 32, 1.0, 0.002, 1.4, 0, 0, s);
            }
            case EXPLODE_L -> {
                b = buffer(1.6);
                noise(b, 0, 1.5, 1.0, 3000, 90, 0, 0.003, 1.6, s);
                noise(b, samples(0.05), 0.9, 0.45, 9000, 1500, 1200, 0.001, 2.5, s + 1);
                tone(b, 0, 1.0, Wave.SINE, 90, 26, 1.0, 0.004, 1.2, 0, 0, s);
                for (int i = 0; i < 6; i++) noise(b, samples(0.15 + i * 0.12), 0.12, 0.35, 6000, 1500, 600, 0.001, 3, s + 10 + i);
            }
            case BOSS_DIE -> {
                b = buffer(3.4);
                for (int i = 0; i < 8; i++) noise(b, samples(i * 0.22), 0.9, 0.7, 3500, 120, 0, 0.003, 1.8, s + i);
                noise(b, samples(1.6), 1.8, 1.0, 2500, 60, 0, 0.01, 1.3, s + 50);
                tone(b, samples(1.6), 1.6, Wave.SINE, 70, 22, 1.0, 0.01, 1.1, 0, 0, s);
                tone(b, 0, 1.6, Wave.SAW, 300, 60, 0.15, 0.2, 1.2, 0, 0, s);
            }
            case PLAYER_HIT -> {
                b = buffer(0.35);
                tone(b, 0, 0.3, Wave.SAW, 240, 70, 0.7, 0.002, 1.5, 0, 0, s);
                noise(b, 0, 0.25, 0.7, 4000, 500, 0, 0.002, 2, s);
                softClip(b, 2.5);
            }
            case SHIELD_HIT -> {
                b = buffer(0.25);
                tone(b, 0, 0.22, Wave.SINE, 1100, 700, 0.5, 0.002, 1.8, 0.06, 38, s);
                tone(b, 0, 0.22, Wave.SINE, 1650, 1050, 0.3, 0.002, 2, 0.06, 41, s);
                noise(b, 0, 0.06, 0.3, 9000, 4000, 2500, 0.001, 2, s);
            }
            case SHIELD_DOWN -> {
                b = buffer(0.7);
                tone(b, 0, 0.65, Wave.SINE, 1400, 180, 0.5, 0.002, 1.3, 0.08, 22, s);
                tone(b, 0, 0.5, Wave.TRIANGLE, 900, 120, 0.3, 0.002, 1.4, 0, 0, s);
                noise(b, 0, 0.3, 0.3, 8000, 1500, 1500, 0.001, 2, s);
            }
            case PICKUP_POWER -> {
                b = buffer(0.5);
                int[] notes = { 72, 76, 79, 84 };
                for (int i = 0; i < notes.length; i++) {
                    double f = noteHz(notes[i]);
                    tone(b, samples(i * 0.06), 0.22, Wave.SQUARE, f, f, 0.25, 0.002, 1.4, 0, 0, s);
                    tone(b, samples(i * 0.06), 0.22, Wave.SINE, f * 2, f * 2, 0.2, 0.002, 1.5, 0, 0, s);
                }
                svfLowpass(b, 0, b.length, 5000, 1);
            }
            case PICKUP_CREDIT -> {
                b = buffer(0.16);
                tone(b, 0, 0.06, Wave.SINE, 1976, 1976, 0.5, 0.001, 1.2, 0, 0, s);
                tone(b, samples(0.05), 0.11, Wave.SINE, 2637, 2637, 0.5, 0.001, 1.3, 0, 0, s);
            }
            case PICKUP -> {
                b = buffer(0.3);
                tone(b, 0, 0.28, Wave.TRIANGLE, 500, 1500, 0.6, 0.004, 1.3, 0, 0, s);
                tone(b, 0, 0.28, Wave.SINE, 1000, 3000, 0.25, 0.004, 1.5, 0, 0, s);
            }
            case REPAIR -> {
                b = buffer(0.8);
                for (int m : new int[] { 60, 64, 67, 72 }) tone(b, 0, 0.75, Wave.TRIANGLE, noteHz(m), noteHz(m), 0.22, 0.12, 1.2, 0.01, 5, s + m);
            }
            case BOMB -> {
                b = buffer(2.0);
                tone(b, 0, 0.9, Wave.SINE, 80, 24, 1.0, 0.003, 1.2, 0, 0, s);
                noise(b, 0, 1.6, 0.9, 4000, 120, 0, 0.004, 1.5, s);
                tone(b, samples(0.1), 1.6, Wave.SAW, 200, 1600, 0.12, 0.3, 1.5, 0.02, 8, s);
                svfLowpass(b, samples(0.1), b.length, 3000, 1.5);
            }
            case ABILITY, OVERDRIVE -> {
                b = buffer(0.7);
                tone(b, 0, 0.6, Wave.SAW, 180, 900, 0.35, 0.05, 1.2, 0, 0, s);
                tone(b, 0, 0.6, Wave.SQUARE, 360, 1800, 0.15, 0.05, 1.4, 0, 0, s);
                svfLowpass(b, 0, b.length, 3500, 2.5);
            }
            case DASH -> {
                b = buffer(0.3);
                noise(b, 0, 0.28, 0.9, 1500, 7000, 600, 0.02, 1.5, s);
            }
            case CHRONO -> {
                b = buffer(1.1);
                tone(b, 0, 1.0, Wave.SINE, 1200, 160, 0.5, 0.01, 1, 0.1, 6, s);
                tone(b, 0, 1.0, Wave.TRIANGLE, 600, 80, 0.3, 0.01, 1, 0.1, 6.5, s);
            }
            case EMP -> {
                b = buffer(0.8);
                tone(b, 0, 0.12, Wave.SQUARE, 3000, 200, 0.5, 0.001, 1, 0, 0, s);
                noise(b, 0, 0.7, 0.6, 9000, 600, 800, 0.002, 1.6, s);
                tone(b, samples(0.05), 0.6, Wave.SINE, 220, 55, 0.6, 0.002, 1.4, 0.2, 30, s);
            }
            case NOVA -> {
                b = buffer(1.3);
                tone(b, 0, 1.0, Wave.SINE, 60, 25, 1.0, 0.005, 1.2, 0, 0, s);
                noise(b, 0, 1.2, 0.8, 6000, 200, 0, 0.003, 1.6, s);
                tone(b, 0, 0.6, Wave.SAW, 800, 100, 0.25, 0.002, 1.4, 0, 0, s);
            }
            case LASER_CHARGE -> {
                b = buffer(1.1);
                tone(b, 0, 1.05, Wave.SINE, 200, 1400, 0.4, 0.8, 0.3, 0.05, 18, s);
                tone(b, 0, 1.05, Wave.TRIANGLE, 400, 2800, 0.15, 0.8, 0.3, 0.05, 23, s);
            }
            case LASER_FIRE -> {
                b = buffer(0.75);
                tone(b, 0, 0.72, Wave.SAW, 150, 120, 0.4, 0.005, 0.8, 0.02, 60, s);
                tone(b, 0, 0.72, Wave.SAW, 302, 240, 0.25, 0.005, 0.8, 0.02, 55, s);
                noise(b, 0, 0.72, 0.25, 6000, 3000, 1000, 0.005, 0.8, s);
                svfLowpass(b, 0, b.length, 3000, 2);
            }
            case LIGHTNING -> {
                b = buffer(0.9);
                noise(b, 0, 0.15, 1.0, 12000, 6000, 2000, 0.0005, 2, s);
                noise(b, samples(0.02), 0.85, 0.9, 1500, 80, 0, 0.004, 1.6, s + 1);
                tone(b, 0, 0.5, Wave.SAW, 120, 40, 0.3, 0.002, 1.5, 0, 0, s);
            }
            case STRIKE_WARN -> {
                b = buffer(0.3);
                tone(b, 0, 0.28, Wave.SINE, 600, 1200, 0.35, 0.05, 1, 0.2, 25, s);
            }
            case MINE_BEEP -> {
                b = buffer(0.07);
                tone(b, 0, 0.06, Wave.SQUARE, 1900, 1900, 0.5, 0.001, 0.8, 0, 0, s);
            }
            case WARNING -> {
                b = buffer(2.0);
                for (int i = 0; i < 2; i++) {
                    tone(b, samples(i * 1.0), 0.9, Wave.SAW, 440, 660, 0.3, 0.05, 0.4, 0, 0, s + i);
                    tone(b, samples(i * 1.0), 0.9, Wave.SQUARE, 220, 330, 0.18, 0.05, 0.4, 0, 0, s + i);
                }
                svfLowpass(b, 0, b.length, 2600, 3);
            }
            case WARP -> {
                b = buffer(1.6);
                noise(b, 0, 1.5, 0.9, 300, 9000, 200, 0.9, 0.6, s);
                tone(b, 0, 1.5, Wave.SAW, 80, 600, 0.2, 0.9, 0.6, 0, 0, s);
                svfLowpass(b, 0, b.length, 4000, 1.5);
            }
            case STAGE_START -> {
                b = buffer(1.4);
                for (int m : new int[] { 57, 64, 69, 76 }) tone(b, 0, 1.3, Wave.SAW, noteHz(m), noteHz(m), 0.16, 0.08, 1.1, 0.005, 5, s + m);
                svfLowpass(b, 0, b.length, 2200, 1.5);
                noise(b, 0, 0.6, 0.4, 600, 6000, 200, 0.4, 1, s);
            }
            case LOW_HULL -> {
                b = buffer(0.32);
                tone(b, 0, 0.1, Wave.SQUARE, 880, 880, 0.35, 0.002, 0.6, 0, 0, s);
                tone(b, samples(0.16), 0.1, Wave.SQUARE, 880, 880, 0.35, 0.002, 0.6, 0, 0, s);
            }
            case COMBO_UP -> {
                b = buffer(0.2);
                tone(b, 0, 0.18, Wave.SQUARE, 700, 1600, 0.3, 0.003, 1.4, 0, 0, s);
                svfLowpass(b, 0, b.length, 4000, 1);
            }
            case SPAWN -> {
                b = buffer(0.3);
                tone(b, 0, 0.28, Wave.SINE, 300, 900, 0.3, 0.1, 1, 0.1, 12, s);
            }
            case UI_HOVER -> {
                b = buffer(0.04);
                tone(b, 0, 0.035, Wave.SINE, 2600, 2400, 0.5, 0.002, 2, 0, 0, s);
            }
            case UI_CLICK -> {
                b = buffer(0.09);
                noise(b, 0, 0.015, 0.5, 9000, 5000, 2000, 0.0005, 2, s);
                tone(b, 0, 0.08, Wave.SINE, 1300, 900, 0.6, 0.001, 1.6, 0, 0, s);
                tone(b, 0, 0.06, Wave.TRIANGLE, 2600, 1800, 0.2, 0.001, 2, 0, 0, s);
            }
            case UI_BACK -> {
                b = buffer(0.1);
                tone(b, 0, 0.09, Wave.SINE, 800, 450, 0.6, 0.001, 1.6, 0, 0, s);
            }
            case UI_ERROR -> {
                b = buffer(0.25);
                tone(b, 0, 0.09, Wave.SQUARE, 170, 160, 0.35, 0.002, 0.8, 0, 0, s);
                tone(b, samples(0.12), 0.1, Wave.SQUARE, 150, 140, 0.35, 0.002, 0.8, 0, 0, s);
                svfLowpass(b, 0, b.length, 1500, 1);
            }
            case UI_PURCHASE -> {
                b = buffer(0.9);
                int[] notes = { 76, 79, 84, 88 };
                for (int i = 0; i < notes.length; i++) tone(b, samples(i * 0.05), 0.4, Wave.SINE, noteHz(notes[i]), noteHz(notes[i]), 0.35, 0.002, 1.5, 0, 0, s + i);
                for (int m : new int[] { 60, 64, 67 }) tone(b, samples(0.2), 0.65, Wave.TRIANGLE, noteHz(m), noteHz(m), 0.2, 0.02, 1.3, 0, 0, s + m);
                noise(b, 0, 0.3, 0.15, 10000, 6000, 4000, 0.001, 1.5, s);
            }
            case UI_TOGGLE -> {
                b = buffer(0.07);
                tone(b, 0, 0.03, Wave.SINE, 900, 900, 0.5, 0.001, 1, 0, 0, s);
                tone(b, samples(0.03), 0.035, Wave.SINE, 1350, 1350, 0.5, 0.001, 1, 0, 0, s);
            }
            case LEVEL_UP -> {
                b = buffer(1.4);
                int[] notes = { 60, 64, 67, 72, 76, 79, 84 };
                for (int i = 0; i < notes.length; i++) {
                    double f = noteHz(notes[i]);
                    tone(b, samples(i * 0.07), 0.6, Wave.SQUARE, f, f, 0.15, 0.003, 1.3, 0, 0, s + i);
                    tone(b, samples(i * 0.07), 0.7, Wave.SINE, f, f, 0.2, 0.003, 1.2, 0, 0, s + i);
                }
                svfLowpass(b, 0, b.length, 5000, 1);
            }
            case ACHIEVEMENT -> {
                b = buffer(1.5);
                int[] notes = { 79, 84, 88, 91 };
                for (int i = 0; i < notes.length; i++) {
                    double f = noteHz(notes[i]);
                    tone(b, samples(i * 0.1), 1.0, Wave.SINE, f, f, 0.3, 0.002, 2.2, 0, 0, s + i);
                    tone(b, samples(i * 0.1), 0.9, Wave.SINE, f * 2.76, f * 2.76, 0.08, 0.002, 3, 0, 0, s + i);
                }
            }
            case STAR -> {
                b = buffer(0.7);
                tone(b, 0, 0.65, Wave.SINE, noteHz(84), noteHz(84), 0.45, 0.002, 2, 0, 0, s);
                tone(b, 0, 0.6, Wave.SINE, noteHz(91), noteHz(91), 0.2, 0.002, 2.2, 0, 0, s);
                noise(b, 0, 0.2, 0.15, 12000, 8000, 5000, 0.001, 2, s);
            }
            case TICK -> {
                b = buffer(0.025);
                tone(b, 0, 0.02, Wave.SQUARE, 2200, 2200, 0.4, 0.0005, 2, 0, 0, s);
            }
            default -> b = buffer(0.01);
        }
        declick(b);
        normalize(b, 0.95);
        return b;
    }
}
