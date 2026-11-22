package com.spaceshooterx.engine;

import com.spaceshooterx.save.Settings;

import java.awt.event.*;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Keyboard and mouse state, sampled once per simulation tick.
 *
 * AWT listener threads only enqueue raw events; {@link #poll()} applies them on the game thread so every
 * screen sees a consistent snapshot ("down", "pressed this tick", "released this tick").
 */
public final class Input implements KeyListener, MouseListener, MouseMotionListener, MouseWheelListener {
    private static final int KEYS = 1024;

    private final boolean[] down = new boolean[KEYS];
    private final boolean[] pressed = new boolean[KEYS];
    private final boolean[] released = new boolean[KEYS];
    private final boolean[] mouseDown = new boolean[4];
    private final boolean[] mousePressed = new boolean[4];
    private final boolean[] mouseReleased = new boolean[4];
    private double mouseX = -1, mouseY = -1;
    private boolean mouseMoved;
    private int wheel;
    private int firstPressedKey = KeyEvent.VK_UNDEFINED;
    private boolean usingKeyboard;
    private Settings settings;
    private boolean typedChar;
    private boolean usingPad;
    private boolean padConsumed;
    private volatile boolean windowFocused = true;
    private final Gamepad pad = new Gamepad();
    private static final double NAV_DELAY = 0.38, NAV_REPEAT = 0.11;
    private final double[] navHeld = new double[4];
    private final boolean[] navPulse = new boolean[4];
    private static final int[] NAV_MASK = {
        Gamepad.DPAD_UP | Gamepad.STICK_UP, Gamepad.DPAD_DOWN | Gamepad.STICK_DOWN,
        Gamepad.DPAD_LEFT | Gamepad.STICK_LEFT, Gamepad.DPAD_RIGHT | Gamepad.STICK_RIGHT };

    /** Maps window pixels to virtual coordinates (set by the window every frame). */
    private volatile double mapScale = 1, mapOffX = 0, mapOffY = 0;

    private record Ev(int type, int code, double x, double y) { }
    private static final int KEY_DOWN = 0, KEY_UP = 1, M_DOWN = 2, M_UP = 3, M_MOVE = 4, WHEEL = 5;
    private final ConcurrentLinkedQueue<Ev> queue = new ConcurrentLinkedQueue<>();

    public void setSettings(Settings s) { this.settings = s; }

    public void setMapping(double scale, double offX, double offY) {
        mapScale = scale;
        mapOffX = offX;
        mapOffY = offY;
    }

    /** Applies queued events. Called once at the start of every tick. */
    public void poll() {
        java.util.Arrays.fill(pressed, false);
        java.util.Arrays.fill(released, false);
        java.util.Arrays.fill(mousePressed, false);
        java.util.Arrays.fill(mouseReleased, false);
        mouseMoved = false;
        wheel = 0;
        firstPressedKey = KeyEvent.VK_UNDEFINED;
        padConsumed = false;
        pollPad();
        Ev e;
        while ((e = queue.poll()) != null) {
            switch (e.type) {
                case KEY_DOWN -> {
                    if (e.code >= 0 && e.code < KEYS) {
                        if (!down[e.code]) {
                            pressed[e.code] = true;
                            if (firstPressedKey == KeyEvent.VK_UNDEFINED) firstPressedKey = e.code;
                        }
                        down[e.code] = true;
                        usingKeyboard = true;
                        usingPad = false;
                    }
                }
                case KEY_UP -> {
                    if (e.code >= 0 && e.code < KEYS) {
                        down[e.code] = false;
                        released[e.code] = true;
                    }
                }
                case M_DOWN -> {
                    int b = Math.min(3, e.code);
                    if (!mouseDown[b]) mousePressed[b] = true;
                    mouseDown[b] = true;
                    mouseX = e.x; mouseY = e.y;
                    usingKeyboard = false;
                    usingPad = false;
                }
                case M_UP -> {
                    int b = Math.min(3, e.code);
                    mouseDown[b] = false;
                    mouseReleased[b] = true;
                    mouseX = e.x; mouseY = e.y;
                }
                case M_MOVE -> {
                    if (Math.abs(e.x - mouseX) + Math.abs(e.y - mouseY) > 0.5) {
                        mouseMoved = true;
                        usingKeyboard = false;
                        usingPad = false;
                    }
                    mouseX = e.x; mouseY = e.y;
                }
                case WHEEL -> wheel += e.code;
                default -> { }
            }
        }
    }

    private void pollPad() {
        if (settings != null) pad.setVibrationEnabled(settings.vibration);
        pad.poll(com.spaceshooterx.core.GameConfig.DT);
        if (!windowFocused) {
            java.util.Arrays.fill(navPulse, false);
            return;
        }
        for (int i = 0; i < 4; i++) {
            navPulse[i] = false;
            if (pad.down(NAV_MASK[i])) {
                double before = navHeld[i];
                navHeld[i] += com.spaceshooterx.core.GameConfig.DT;
                if (before == 0) navPulse[i] = true;
                else if (navHeld[i] >= NAV_DELAY && Math.floor((navHeld[i] - NAV_DELAY) / NAV_REPEAT) != Math.floor((before - NAV_DELAY) / NAV_REPEAT)) navPulse[i] = true;
            } else {
                navHeld[i] = 0;
            }
        }
        if (pad.anyPressed()) {
            usingPad = true;
            usingKeyboard = true; // menus show the focus highlight exactly as for keyboard play
        }
    }

    /** Called by the window: controller input is ignored while another application has focus. */
    public void setWindowFocused(boolean f) {
        windowFocused = f;
        if (!f) pad.stopRumble();
    }

    public Gamepad pad() { return pad; }

    /** True while the player's most recent input came from a controller (UI shows controller prompts). */
    public boolean usingPad() { return usingPad; }

    /** Controller-only press, ignored while the window is in the background. */
    public boolean padPressed(int mask) { return windowFocused && !padConsumed && pad.pressed(mask); }

    public boolean padDown(int mask) { return windowFocused && pad.down(mask); }

    /** Any key, click or controller button pressed this tick. */
    public boolean anyPressed() { return firstPressedKey != KeyEvent.VK_UNDEFINED || clicked() || (windowFocused && !padConsumed && pad.anyPressed()); }

    /** Analog left-stick movement (screen space, length 0..1); zero when no controller is in use. */
    public double moveX() { return windowFocused ? pad.leftX() : 0; }
    public double moveY() { return windowFocused ? pad.leftY() : 0; }

    /** Vibrates the controller if one is connected and vibration is enabled. */
    public void rumble(double low, double high, double seconds) { if (windowFocused) pad.rumble(low, high, seconds); }

    /** Label to show for an action: the controller button while using a pad, otherwise the first bound key. */
    public String prompt(Action a) {
        if (usingPad) return a.padLabel;
        int[] k = settings.keys(a);
        return Action.keyName(k[0] != KeyEvent.VK_UNDEFINED ? k[0] : k[1]).toUpperCase();
    }

    /** Translates keyboard footer hints into controller buttons while a pad is in use. */
    public String hint(String keyboardLabel) {
        if (!usingPad) return keyboardLabel;
        return switch (keyboardLabel) {
            case "ARROWS", "ARROWS / WASD", "WASD" -> "D-PAD";
            case "ENTER", "SPACE", "ENTER / SPACE" -> "A";
            case "ESC", "BACKSPACE" -> "B";
            case "Q / E" -> "LB / RB";
            case "Q" -> "LB";
            case "E" -> "RB";
            default -> keyboardLabel;
        };
    }

    /** Forgets all held keys (e.g. when the window loses focus) so ships do not keep drifting. */
    public void releaseAll() {
        for (int i = 0; i < KEYS; i++) if (down[i]) { down[i] = false; released[i] = true; }
        for (int i = 0; i < mouseDown.length; i++) mouseDown[i] = false;
    }

    /** Clears this tick's presses so a handled click/key does not also reach another widget. */
    public void consume() {
        java.util.Arrays.fill(pressed, false);
        java.util.Arrays.fill(navPulse, false);
        padConsumed = true;
        java.util.Arrays.fill(mousePressed, false);
        firstPressedKey = KeyEvent.VK_UNDEFINED;
    }

    // ------------------------------------------------------------------ keys

    public boolean isDown(int code) { return code > 0 && code < KEYS && down[code]; }
    public boolean pressed(int code) { return code > 0 && code < KEYS && pressed[code]; }
    public int firstPressedKey() { return firstPressedKey; }
    public boolean usingKeyboard() { return usingKeyboard; }

    public boolean down(Action a) {
        int[] k = settings.keys(a);
        return isDown(k[0]) || isDown(k[1]) || padDown(a.padMask);
    }

    public boolean pressed(Action a) {
        int[] k = settings.keys(a);
        return pressed(k[0]) || pressed(k[1]) || padPressed(a.padMask);
    }

    // menu navigation (fixed keys so menus always work regardless of bindings)
    public boolean navUp() { return pressed(KeyEvent.VK_UP) || pressed(KeyEvent.VK_W) || navPulse[0]; }
    public boolean navDown() { return pressed(KeyEvent.VK_DOWN) || pressed(KeyEvent.VK_S) || navPulse[1]; }
    public boolean navLeft() { return pressed(KeyEvent.VK_LEFT) || pressed(KeyEvent.VK_A) || navPulse[2]; }
    public boolean navRight() { return pressed(KeyEvent.VK_RIGHT) || pressed(KeyEvent.VK_D) || navPulse[3]; }
    public boolean confirm() { return pressed(KeyEvent.VK_ENTER) || pressed(KeyEvent.VK_SPACE) || padPressed(Gamepad.A); }
    public boolean back() { return pressed(KeyEvent.VK_ESCAPE) || pressed(KeyEvent.VK_BACK_SPACE) || padPressed(Gamepad.B); }
    public boolean tabNext() { return pressed(KeyEvent.VK_E) || pressed(KeyEvent.VK_PAGE_DOWN) || pressed(KeyEvent.VK_TAB) || padPressed(Gamepad.RB); }
    public boolean tabPrev() { return pressed(KeyEvent.VK_Q) || pressed(KeyEvent.VK_PAGE_UP) || padPressed(Gamepad.LB); }

    // ------------------------------------------------------------------ mouse (virtual coordinates)

    public double mouseX() { return mouseX; }
    public double mouseY() { return mouseY; }
    public boolean mouseMoved() { return mouseMoved; }
    public boolean mouseDown(int button) { return mouseDown[Math.min(3, button)]; }
    public boolean clicked() { return mousePressed[1]; }
    public boolean rightClicked() { return mousePressed[3]; }
    public boolean mouseReleased(int button) { return mouseReleased[Math.min(3, button)]; }
    public int wheel() { return wheel; }

    public boolean mouseIn(double x, double y, double w, double h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    // ------------------------------------------------------------------ AWT listeners (any thread)

    private double vx(int px) { return (px - mapOffX) / mapScale; }
    private double vy(int py) { return (py - mapOffY) / mapScale; }

    @Override public void keyPressed(KeyEvent e) { queue.add(new Ev(KEY_DOWN, e.getKeyCode(), 0, 0)); }
    @Override public void keyReleased(KeyEvent e) { queue.add(new Ev(KEY_UP, e.getKeyCode(), 0, 0)); }
    @Override public void keyTyped(KeyEvent e) { typedChar = true; }
    @Override public void mousePressed(MouseEvent e) { queue.add(new Ev(M_DOWN, e.getButton(), vx(e.getX()), vy(e.getY()))); }
    @Override public void mouseReleased(MouseEvent e) { queue.add(new Ev(M_UP, e.getButton(), vx(e.getX()), vy(e.getY()))); }
    @Override public void mouseMoved(MouseEvent e) { queue.add(new Ev(M_MOVE, 0, vx(e.getX()), vy(e.getY()))); }
    @Override public void mouseDragged(MouseEvent e) { queue.add(new Ev(M_MOVE, 0, vx(e.getX()), vy(e.getY()))); }
    @Override public void mouseWheelMoved(MouseWheelEvent e) { queue.add(new Ev(WHEEL, e.getWheelRotation(), 0, 0)); }
    @Override public void mouseClicked(MouseEvent e) { }
    @Override public void mouseEntered(MouseEvent e) { }
    @Override public void mouseExited(MouseEvent e) { }

    /** Test hook: inject a key press as if it came from the keyboard. */
    public void inject(int code, boolean isDown) { queue.add(new Ev(isDown ? KEY_DOWN : KEY_UP, code, 0, 0)); }

    /** Test hook: inject a mouse click at virtual coordinates. */
    public void injectClick(double x, double y) {
        queue.add(new Ev(M_MOVE, 0, x, y));
        queue.add(new Ev(M_DOWN, 1, x, y));
        queue.add(new Ev(M_UP, 1, x, y));
    }
}
