package com.spaceshooterx.engine;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;

/**
 * Xbox-style controller support through Windows XInput, called directly with the Foreign Function API
 * (no native libraries to ship). Works with Xbox 360 / One / Series pads and anything Steam Input or
 * DS4Windows exposes as XInput. On other systems, or if XInput is missing, it silently reports no pad.
 *
 * Polled once per simulation tick on the game thread.
 */
public final class Gamepad {
    // XInput button bits
    public static final int DPAD_UP = 0x0001, DPAD_DOWN = 0x0002, DPAD_LEFT = 0x0004, DPAD_RIGHT = 0x0008;
    public static final int START = 0x0010, BACK = 0x0020, LS = 0x0040, RS = 0x0080, LB = 0x0100, RB = 0x0200;
    public static final int A = 0x1000, B = 0x2000, X = 0x4000, Y = 0x8000;
    // virtual bits: analog triggers and left stick as digital directions
    public static final int LT = 0x10000, RT = 0x20000;
    public static final int STICK_UP = 0x40000, STICK_DOWN = 0x80000, STICK_LEFT = 0x100000, STICK_RIGHT = 0x200000;

    private static final int ERROR_SUCCESS = 0;
    private static final double LEFT_DEADZONE = 7849 / 32767.0, RIGHT_DEADZONE = 8689 / 32767.0;
    private static final int TRIGGER_THRESHOLD = 40;
    private static final double RESCAN_INTERVAL = 1.5;

    private static final MethodHandle GET_STATE, SET_STATE;
    static {
        MethodHandle[] h = bind();
        GET_STATE = h[0];
        SET_STATE = h[1];
    }

    @SuppressWarnings("restricted") // native access is enabled in the jar manifest and launcher
    private static MethodHandle[] bind() {
        MethodHandle get = null, set = null;
        boolean wanted = System.getProperty("os.name", "").toLowerCase().contains("win")
            && !Boolean.getBoolean("java.awt.headless") && !Boolean.getBoolean("ssx.noGamepad");
        if (wanted) {
            try {
                Linker linker = Linker.nativeLinker();
                SymbolLookup lib = null;
                for (String dll : new String[] { "xinput1_4.dll", "xinput1_3.dll", "xinput9_1_0.dll" }) {
                    try {
                        lib = SymbolLookup.libraryLookup(dll, Arena.global());
                        break;
                    } catch (IllegalArgumentException notInstalled) {
                        // try the next XInput version
                    }
                }
                if (lib != null) {
                    get = linker.downcallHandle(lib.find("XInputGetState").orElseThrow(),
                        FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
                    set = linker.downcallHandle(lib.find("XInputSetState").orElseThrow(),
                        FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
                }
            } catch (Throwable t) {
                System.err.println("[gamepad] XInput unavailable: " + t);
                get = null;
                set = null;
            }
        }
        return new MethodHandle[] { get, set };
    }

    private final MemorySegment state = GET_STATE == null ? null : Arena.global().allocate(16, 4);
    private final MemorySegment vibration = SET_STATE == null ? null : Arena.global().allocate(4, 2);

    private int slot = -1;
    private double rescan;
    private int buttons, prev;
    private double lx, ly, rx, ry;
    private int event; // +1 connected, -1 disconnected (this tick)
    private double rumbleTime;
    private boolean vibrationEnabled = true;

    public static boolean supported() { return GET_STATE != null; }

    public boolean connected() { return slot >= 0; }

    /** +1 if a controller was connected this tick, -1 if it was disconnected, otherwise 0. */
    public int event() { return event; }

    public void setVibrationEnabled(boolean on) {
        if (!on && vibrationEnabled) stopRumble();
        vibrationEnabled = on;
    }

    public void poll(double dt) {
        prev = buttons;
        event = 0;
        if (GET_STATE == null) return;
        if (slot < 0) {
            rescan -= dt;
            if (rescan > 0) return;
            rescan = RESCAN_INTERVAL; // querying empty slots is slow, so only look for new pads occasionally
            for (int i = 0; i < 4; i++) {
                if (read(i)) {
                    slot = i;
                    event = 1;
                    prev = buttons; // don't treat buttons held while plugging in as fresh presses
                    return;
                }
            }
            return;
        }
        if (!read(slot)) {
            slot = -1;
            buttons = prev = 0;
            lx = ly = rx = ry = 0;
            rumbleTime = 0;
            event = -1;
            return;
        }
        if (rumbleTime > 0) {
            rumbleTime -= dt;
            if (rumbleTime <= 0) stopRumble();
        }
    }

    private boolean read(int index) {
        try {
            int r = (int) GET_STATE.invokeExact(index, state);
            if (r != ERROR_SUCCESS) return false;
        } catch (Throwable t) {
            return false;
        }
        int b = state.get(ValueLayout.JAVA_SHORT, 4) & 0xFFFF;
        int lt = state.get(ValueLayout.JAVA_BYTE, 6) & 0xFF;
        int rt = state.get(ValueLayout.JAVA_BYTE, 7) & 0xFF;
        double[] l = stick(state.get(ValueLayout.JAVA_SHORT, 8), state.get(ValueLayout.JAVA_SHORT, 10), LEFT_DEADZONE);
        double[] r = stick(state.get(ValueLayout.JAVA_SHORT, 12), state.get(ValueLayout.JAVA_SHORT, 14), RIGHT_DEADZONE);
        lx = l[0]; ly = l[1]; rx = r[0]; ry = r[1];
        if (lt > TRIGGER_THRESHOLD) b |= LT;
        if (rt > TRIGGER_THRESHOLD) b |= RT;
        // stick directions with hysteresis so a stick resting near the threshold doesn't flicker
        b |= dir(ly < -0.5, ly < -0.35, STICK_UP);
        b |= dir(ly > 0.5, ly > 0.35, STICK_DOWN);
        b |= dir(lx < -0.5, lx < -0.35, STICK_LEFT);
        b |= dir(lx > 0.5, lx > 0.35, STICK_RIGHT);
        buttons = b;
        return true;
    }

    private int dir(boolean on, boolean hold, int bit) {
        return on || (hold && (buttons & bit) != 0) ? bit : 0;
    }

    /** Radial dead zone, rescaled so movement starts smoothly at the edge of it. Y is flipped to screen space. */
    private static double[] stick(short rawX, short rawY, double dead) {
        double x = Math.max(-1, rawX / 32767.0), y = -Math.max(-1, rawY / 32767.0);
        double m = Math.hypot(x, y);
        if (m < dead) return new double[] { 0, 0 };
        double s = Math.min(1, (m - dead) / (1 - dead)) / m;
        return new double[] { x * s, y * s };
    }

    public boolean down(int mask) { return (buttons & mask) != 0; }

    public boolean pressed(int mask) { return (buttons & ~prev & mask) != 0; }

    public boolean anyPressed() { return (buttons & ~prev) != 0; }

    public int buttons() { return buttons; }

    public double leftX() { return lx; }
    public double leftY() { return ly; }
    public double rightX() { return rx; }
    public double rightY() { return ry; }

    /** Vibrates the controller. Motor strengths 0..1 (low = heavy left motor, high = light right motor). */
    public void rumble(double low, double high, double seconds) {
        if (SET_STATE == null || slot < 0 || !vibrationEnabled) return;
        if (seconds < rumbleTime && low < 0.5) return; // don't cut a big rumble short with a small one
        vibration.set(ValueLayout.JAVA_SHORT, 0, (short) (int) (Math.max(0, Math.min(1, low)) * 65535));
        vibration.set(ValueLayout.JAVA_SHORT, 2, (short) (int) (Math.max(0, Math.min(1, high)) * 65535));
        try {
            int ignored = (int) SET_STATE.invokeExact(slot, vibration);
        } catch (Throwable t) {
            return;
        }
        rumbleTime = seconds;
    }

    public void stopRumble() {
        if (SET_STATE == null || slot < 0) return;
        vibration.set(ValueLayout.JAVA_INT, 0, 0);
        try {
            int ignored = (int) SET_STATE.invokeExact(slot, vibration);
        } catch (Throwable t) {
            // pad unplugged mid-call
        }
        rumbleTime = 0;
    }
}
