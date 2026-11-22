package com.spaceshooterx.dev;

import com.spaceshooterx.engine.GameApp;
import com.spaceshooterx.screens.MainMenuScreen;

import java.awt.*;
import java.awt.image.BufferedImage;

/**
 * Real-window regression check for fullscreen switching: toggles fullscreen repeatedly and verifies after
 * each switch that frames are still being presented (screen capture is not black, frame rate is live).
 */
public final class FullscreenCheck {
    public static void main(String[] args) throws Exception {
        com.spaceshooterx.core.Main.configureJava2D();
        GameApp.launch(MainMenuScreen::new);
        Thread.sleep(4000);
        GameApp app = GameApp.get();
        boolean startFs = app.settings().fullscreen;
        Robot robot = new Robot();
        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration().getBounds();
        int failures = 0;
        for (int i = 0; i < 6; i++) {
            boolean on = i % 2 == 0;
            app.setFullscreen(on);
            Thread.sleep(2500);
            BufferedImage shot = robot.createScreenCapture(new Rectangle(screen.x + screen.width / 2 - 200, screen.y + screen.height / 2 - 150, 400, 300));
            long lit = 0;
            for (int y = 0; y < shot.getHeight(); y += 4) {
                for (int x = 0; x < shot.getWidth(); x += 4) {
                    int rgb = shot.getRGB(x, y);
                    int lum = ((rgb >> 16) & 255) + ((rgb >> 8) & 255) + (rgb & 255);
                    if (lum > 40) lit++;
                }
            }
            double fps = app.fps();
            boolean ok = lit > 200 && fps > 20;
            if (!ok) failures++;
            System.out.printf("switch %d  fullscreen=%-5b  fps=%5.1f  lit samples=%d  %s%n", i + 1, on, fps, lit, ok ? "OK" : "FAIL");
        }
        app.settings().fullscreen = startFs;
        app.settings().save();
        System.out.println(failures == 0 ? "FULLSCREEN CHECK PASSED" : "FULLSCREEN CHECK FAILED (" + failures + ")");
        System.exit(failures == 0 ? 0 : 1);
    }
}
