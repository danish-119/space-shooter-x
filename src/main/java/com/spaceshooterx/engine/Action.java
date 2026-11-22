package com.spaceshooterx.engine;

import java.awt.event.KeyEvent;

/** Rebindable gameplay actions. Each has two key slots plus a fixed controller mapping. */
public enum Action {
    UP("Move Up", KeyEvent.VK_W, KeyEvent.VK_UP, Gamepad.DPAD_UP | Gamepad.STICK_UP, "L-STICK"),
    DOWN("Move Down", KeyEvent.VK_S, KeyEvent.VK_DOWN, Gamepad.DPAD_DOWN | Gamepad.STICK_DOWN, "L-STICK"),
    LEFT("Move Left", KeyEvent.VK_A, KeyEvent.VK_LEFT, Gamepad.DPAD_LEFT | Gamepad.STICK_LEFT, "L-STICK"),
    RIGHT("Move Right", KeyEvent.VK_D, KeyEvent.VK_RIGHT, Gamepad.DPAD_RIGHT | Gamepad.STICK_RIGHT, "L-STICK"),
    FIRE("Fire", KeyEvent.VK_SPACE, KeyEvent.VK_J, Gamepad.A | Gamepad.RT, "A / RT"),
    FOCUS("Precision Mode (slow)", KeyEvent.VK_SHIFT, KeyEvent.VK_UNDEFINED, Gamepad.LT, "LT"),
    ABILITY("Special Ability", KeyEvent.VK_E, KeyEvent.VK_K, Gamepad.RB | Gamepad.X, "RB"),
    BOMB("Nova Bomb", KeyEvent.VK_Q, KeyEvent.VK_L, Gamepad.LB | Gamepad.Y, "LB"),
    PAUSE("Pause", KeyEvent.VK_ESCAPE, KeyEvent.VK_P, Gamepad.START | Gamepad.BACK, "START");

    public final String label;
    public final int defaultPrimary;
    public final int defaultSecondary;
    /** Controller buttons that trigger this action. */
    public final int padMask;
    /** Short controller prompt shown in the HUD and manual. */
    public final String padLabel;

    Action(String label, int primary, int secondary, int padMask, String padLabel) {
        this.label = label;
        this.defaultPrimary = primary;
        this.defaultSecondary = secondary;
        this.padMask = padMask;
        this.padLabel = padLabel;
    }

    public static String keyName(int code) {
        if (code == KeyEvent.VK_UNDEFINED) return "-";
        return switch (code) {
            case KeyEvent.VK_SPACE -> "Space";
            case KeyEvent.VK_ESCAPE -> "Esc";
            case KeyEvent.VK_SHIFT -> "Shift";
            case KeyEvent.VK_CONTROL -> "Ctrl";
            case KeyEvent.VK_ALT -> "Alt";
            case KeyEvent.VK_UP -> "Up";
            case KeyEvent.VK_DOWN -> "Down";
            case KeyEvent.VK_LEFT -> "Left";
            case KeyEvent.VK_RIGHT -> "Right";
            case KeyEvent.VK_ENTER -> "Enter";
            default -> KeyEvent.getKeyText(code);
        };
    }
}
