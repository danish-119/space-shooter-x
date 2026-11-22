package com.spaceshooterx.dev;

import com.spaceshooterx.data.EnemyKind;
import com.spaceshooterx.gfx.*;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferStrategy;
import java.awt.image.BufferedImage;

/** Measures the optimised drawing strategies against the slow ones found by RenderProbe. */
public final class RenderProbe2 {
    public static void main(String[] args) throws Exception {
        System.setProperty("sun.java2d.uiScale", "1");
        JFrame f = new JFrame("probe2");
        f.setUndecorated(true);
        Canvas c = new Canvas();
        Rectangle scr = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration().getBounds();
        c.setPreferredSize(new Dimension(scr.width, scr.height));
        f.add(c);
        f.pack();
        f.setLocation(scr.x, scr.y);
        f.setVisible(true);
        c.createBufferStrategy(2);
        Thread.sleep(800);
        GraphicsConfiguration gc = f.getGraphicsConfiguration();
        System.out.println("pipeline: " + gc.getClass().getSimpleName() + "  screen " + scr.width + "x" + scr.height);
        Assets.setScale(1);
        Theme.loadFonts();
        // full-resolution tile
        Svg svg = Svg.parse(Assets.svgText("backgrounds/bg_menu"));
        BufferedImage fullTile = gc.createCompatibleImage(1280, 1920, Transparency.OPAQUE);
        Graphics2D tg = fullTile.createGraphics();
        Images.quality(tg);
        svg.render(tg, 0, 0, 1280, 1920);
        tg.dispose();
        // cached panel
        BufferedImage panel = gc.createCompatibleImage(282, 202, Transparency.TRANSLUCENT);
        Graphics2D pg = panel.createGraphics();
        Images.quality(pg);
        Draw.panel(pg, 1, 1, 280, 200, Theme.CYAN);
        pg.dispose();
        // vignette baked
        BufferedImage vig = gc.createCompatibleImage(1280, 720, Transparency.TRANSLUCENT);
        Graphics2D vg = vig.createGraphics();
        vg.setPaint(new RadialGradientPaint(640, 360, 960f, new float[] { 0.45f, 1f }, new Color[] { new Color(0, 0, 0, 0), new Color(0, 0, 8, 190) }));
        vg.fillRect(0, 0, 1280, 720);
        vg.dispose();
        Sprite enemy = Assets.enemy(EnemyKind.RAIDER);
        BufferedImage frame = gc.createCompatibleImage(1280, 720, Transparency.OPAQUE);
        BufferStrategy bs = c.getBufferStrategy();
        String[] names = { "offscreen 1280x720 -> screen (nearest)", "offscreen -> screen (bilinear)", "full-res tile x2 unscaled (into offscreen)",
            "baked vignette blit", "12 cached panels", "200 sprites unrotated", "typical menu frame (offscreen + scale)" };
        for (int test = 0; test < names.length; test++) {
            long total = 0;
            int frames = 60;
            for (int i = 0; i < frames + 10; i++) {
                long t0 = System.nanoTime();
                Graphics2D fg = frame.createGraphics();
                fg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                switch (test) {
                    case 2 -> { fg.drawImage(fullTile, 0, -i, null); fg.drawImage(fullTile, 0, 1920 - i, null); }
                    case 3 -> fg.drawImage(vig, 0, 0, null);
                    case 4 -> { for (int k = 0; k < 12; k++) fg.drawImage(panel, 40 + (k % 4) * 300, 40 + (k / 4) * 220, null); }
                    case 5 -> { for (int k = 0; k < 200; k++) enemy.draw(fg, 40 + (k % 20) * 60, 40 + (k / 20) * 64); }
                    case 6 -> {
                        fg.drawImage(fullTile, 0, -i, null);
                        fg.drawImage(vig, 0, 0, null);
                        for (int k = 0; k < 10; k++) fg.drawImage(panel, 40 + (k % 4) * 300, 40 + (k / 4) * 220, null);
                        for (int k = 0; k < 30; k++) Draw.text(fg, "Menu item " + k, Theme.bold(20), Color.WHITE, 60 + (k % 3) * 400, 60 + (k / 3) * 60, Draw.LEFT);
                    }
                    default -> { }
                }
                fg.dispose();
                Graphics2D g = (Graphics2D) bs.getDrawGraphics();
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, test == 1 || test == 6 ? RenderingHints.VALUE_INTERPOLATION_BILINEAR : RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                g.drawImage(frame, 0, 0, scr.width, scr.height, null);
                g.dispose();
                bs.show();
                Toolkit.getDefaultToolkit().sync();
                if (i >= 10) total += System.nanoTime() - t0;
            }
            System.out.printf("%-46s %7.2f ms/frame%n", names[test], total / 1e6 / frames);
        }
        System.exit(0);
    }
}
