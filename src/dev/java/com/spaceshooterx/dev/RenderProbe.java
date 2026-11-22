package com.spaceshooterx.dev;

import com.spaceshooterx.data.EnemyKind;
import com.spaceshooterx.gfx.*;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Point2D;
import java.awt.image.BufferStrategy;
import java.awt.image.BufferedImage;

/** Times individual Java2D operations on a real page-flipped window to find what is slow on this GPU. */
public final class RenderProbe {
    public static void main(String[] args) throws Exception {
        System.setProperty("sun.java2d.uiScale", "1");
        JFrame f = new JFrame("probe");
        Canvas c = new Canvas();
        c.setPreferredSize(new Dimension(1280, 720));
        f.add(c);
        f.pack();
        f.setVisible(true);
        c.createBufferStrategy(2);
        Thread.sleep(800);
        GraphicsConfiguration gc = f.getGraphicsConfiguration();
        System.out.println("pipeline: " + gc.getClass().getName() + "  accelerated caps: " + gc.getImageCapabilities().isAccelerated());
        Assets.setScale(1);
        Theme.loadFonts();
        Sprite tile = Assets.background("bg_menu");
        Sprite enemy = Assets.enemy(EnemyKind.RAIDER);
        BufferedImage glow = Assets.glow(Color.CYAN, 32);
        BufferStrategy bs = c.getBufferStrategy();
        String[] names = { "clear", "tile x2 (scaled)", "radial vignette", "linear gradient panels x12", "200 sprites rotated", "300 glow dots alpha",
            "60 text strings", "chamfer panels x12 (Draw.panel)", "AA ovals x100", "scanlines 120 rects" };
        for (int test = 0; test < names.length; test++) {
            long total = 0;
            int frames = 60;
            for (int i = 0; i < frames + 10; i++) {
                long t0 = System.nanoTime();
                Graphics2D g = (Graphics2D) bs.getDrawGraphics();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g.setColor(Color.BLACK);
                g.fillRect(0, 0, 1280, 720);
                switch (test) {
                    case 1 -> { g.drawImage(tile.frames[0], 0, -i, 1280, 1920, null); g.drawImage(tile.frames[0], 0, 1900 - i, 1280, 1920, null); }
                    case 2 -> {
                        g.setPaint(new RadialGradientPaint(new Point2D.Double(640, 360), 960f, new float[] { 0.45f, 1f }, new Color[] { new Color(0, 0, 0, 0), new Color(0, 0, 8, 190) }));
                        g.fillRect(0, 0, 1280, 720);
                    }
                    case 3 -> { for (int k = 0; k < 12; k++) { g.setPaint(new GradientPaint(0, k * 50, Color.BLUE, 0, k * 50 + 50, Color.BLACK)); g.fillRect(100, k * 55, 400, 50); } }
                    case 4 -> { for (int k = 0; k < 200; k++) enemy.draw(g, enemy.frames[0], 40 + (k % 20) * 60, 40 + (k / 20) * 64, k * 0.1 + i * 0.02, 1); }
                    case 5 -> {
                        for (int k = 0; k < 300; k++) {
                            g.setComposite(Sprite.Alpha.get((k % 10) / 10.0));
                            g.drawImage(glow, (k * 37) % 1260, (k * 53) % 700, 24, 24, null);
                        }
                        g.setComposite(AlphaComposite.SrcOver);
                    }
                    case 6 -> { for (int k = 0; k < 60; k++) Draw.text(g, "Score 123,456 x8", Theme.bold(20), Color.WHITE, 20 + (k % 6) * 200, 30 + (k / 6) * 60, Draw.LEFT); }
                    case 7 -> { for (int k = 0; k < 12; k++) Draw.panel(g, 40 + (k % 4) * 300, 40 + (k / 4) * 220, 280, 200, Theme.CYAN); }
                    case 8 -> { for (int k = 0; k < 100; k++) { g.setColor(Theme.a(Theme.CYAN, 0.5)); g.fillOval((k * 37) % 1200, (k * 53) % 680, 30, 30); } }
                    case 9 -> { g.setColor(Theme.a(Theme.CYAN, 0.03)); for (int y = 0; y < 720; y += 6) g.fillRect(0, y, 1280, 1); }
                    default -> { }
                }
                g.dispose();
                bs.show();
                Toolkit.getDefaultToolkit().sync();
                if (i >= 10) total += System.nanoTime() - t0;
            }
            System.out.printf("%-34s %7.2f ms/frame%n", names[test], total / 1e6 / frames);
        }
        System.exit(0);
    }
}
