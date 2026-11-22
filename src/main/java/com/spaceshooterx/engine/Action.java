package com.spaceshooterx.engine;

import java.awt.event.KeyEvent;

/** Rebindable gameplay actions. Each has two key slots. */
public enum Action {
    UP("Move Up", KeyEvent.VK_W, KeyEvent.VK_UP),
    DOWN("Move Down", KeyEvent.VK_S, KeyEvent.VK_DOWN),
    LEFT("Move Left", KeyEvent.VK_A, KeyEvent.VK_LEFT),
    RIGHT("Move Right", KeyEvent.VK_D, KeyEvent.VK_RIGHT),
    FIRE("Fire", KeyEvent.VK_SPACE, KeyEvent.VK_J),
    FOCUS("Precision Mode (slow)", KeyEvent.VK_SHIFT, KeyEvent.VK_UNDEFINED),
    ABILITY("Special Ability", KeyEvent.VK_E, KeyEvent.VK_K),
    BOMB("Nova Bomb", KeyEvent.VK_Q, KeyEvent.VK_L),
    PAUSE("Pause", KeyEvent.VK_ESCAPE, KeyEvent.VK_P);

    public final String label;
    public final int defaultPrimary;
    public final int defaultSecondary;

    Action(String label, int primary, int secondary) {
        this.label = label;
        this.defaultPrimary = primary;
        this.defaultSecondary = secondary;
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
