package com.spaceshooterx.core;

import com.spaceshooterx.engine.GameApp;
import com.spaceshooterx.screens.BootScreen;

/** Entry point. */
public final class Main {
    private Main() { }

    public static void main(String[] args) {
        configureJava2D();
        GameApp.launch(BootScreen::new);
    }

    /** Java2D settings that must be applied before any AWT class loads (also used by the dev tools). */
    public static void configureJava2D() {
        // We scale the 1280x720 virtual screen ourselves; stop Windows display scaling from blurring it.
        System.setProperty("sun.java2d.uiScale", "1");
        System.setProperty("awt.useSystemAAFontSettings", "on");
        // Renderer: Direct3D is Java's default on Windows but is disabled for many laptop GPU drivers, which
        // leaves the slow software renderer. OpenGL is accelerated on far more of them. "Compatibility" in the
        // settings (or -Dssx.renderer=software) keeps the default pipeline for drivers where OpenGL misbehaves.
        String renderer = System.getProperty("ssx.renderer", com.spaceshooterx.save.Settings.load().renderer.name());
        // Only Windows needs this: macOS already defaults to Metal and Linux to the accelerated XRender pipeline.
        boolean windows = System.getProperty("os.name", "").toLowerCase().contains("win");
        if (windows && renderer.equalsIgnoreCase("OPENGL") && System.getProperty("sun.java2d.opengl") == null) {
            System.setProperty("sun.java2d.opengl", "true");
        }
    }
}
