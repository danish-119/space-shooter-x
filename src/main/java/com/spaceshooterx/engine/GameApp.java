package com.spaceshooterx.engine;

import com.spaceshooterx.audio.SoundManager;
import com.spaceshooterx.core.GameConfig;
import com.spaceshooterx.gfx.Assets;
import com.spaceshooterx.gfx.Draw;
import com.spaceshooterx.gfx.Images;
import com.spaceshooterx.gfx.Theme;
import com.spaceshooterx.save.Profile;
import com.spaceshooterx.save.Settings;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferStrategy;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.function.Function;

/**
 * The application: window, game loop, global services (settings, profile, input, screens).
 *
 * The loop runs on its own thread with a fixed 60 Hz simulation step and renders straight into a
 * hardware-accelerated {@link BufferStrategy}. Everything is laid out in a 1280x720 virtual space that is
 * scaled (letterboxed) to the window, so the UI looks identical at any size.
 */
public final class GameApp {
    private static GameApp instance;

    private final boolean headless;
    private final Settings settings;
    private final Profile profile;
    private final Input input = new Input();
    private final ScreenManager screens;

    private JFrame frame;
    private Canvas canvas;
    private volatile boolean running;
    private volatile boolean rebuilding;
    /** Held while presenting a frame and while the window is rebuilt, so the two can never overlap. */
    private final Object renderLock = new Object();
    private Rectangle windowedBounds;

    private double fps;
    private double frameMs;
    private Cursor blankCursor;
    private boolean cursorHidden;

    private GameApp(boolean headless) {
        this.headless = headless;
        this.settings = Settings.load();
        this.profile = Profile.load();
        input.setSettings(settings);
        screens = new ScreenManager(this);
    }

    public static GameApp get() { return instance; }

    /** Creates the app for automated tests: no window, no audio device required. */
    public static GameApp headless() {
        instance = new GameApp(true);
        Theme.loadFonts();
        return instance;
    }

    public static void launch(Function<GameApp, Screen> firstScreen) {
        instance = new GameApp(false);
        GameApp app = instance;
        SoundManager.init(app.settings);
        try {
            SwingUtilities.invokeAndWait(app::createWindow);
        } catch (Exception e) {
            throw new IllegalStateException("Could not create the game window", e);
        }
        Theme.loadFonts();
        app.screens.set(firstScreen.apply(app));
        app.running = true;
        Thread loop = new Thread(app::loop, "game-loop");
        loop.setPriority(Thread.MAX_PRIORITY);
        loop.start();
    }

    // ------------------------------------------------------------------ services

    public Settings settings() { return settings; }
    public Profile profile() { return profile; }
    public Input input() { return input; }
    public ScreenManager screens() { return screens; }
    public double fps() { return fps; }
    public double frameMs() { return frameMs; }
    public boolean isHeadless() { return headless; }

    public void saveAll() {
        profile.save();
        settings.save();
    }

    private boolean quitRequested;

    /** True if something asked the game to quit (headless tests check this instead of exiting). */
    public boolean quitRequested() { return quitRequested; }

    public void quit() {
        quitRequested = true;
        if (headless) return;
        running = false;
        input.pad().stopRumble();
        saveAll();
        SoundManager.shutdown();
        if (frame != null) frame.dispose();
        System.exit(0);
    }

    // ------------------------------------------------------------------ window

    private void createWindow() {
        frame = new JFrame(GameConfig.TITLE + " - " + GameConfig.SUBTITLE);
        frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { quit(); }
            @Override public void windowActivated(WindowEvent e) { input.setWindowFocused(true); }
            @Override public void windowDeactivated(WindowEvent e) { input.setWindowFocused(false); input.releaseAll(); screens.focusLost(); }
            @Override public void windowIconified(WindowEvent e) { input.releaseAll(); screens.focusLost(); }
        });
        frame.setIconImages(List.of(Assets.emblem(16, false).frames[0], Assets.emblem(32, false).frames[0],
            Assets.emblem(64, false).frames[0], Assets.emblem(128, false).frames[0]));
        canvas = new Canvas();
        canvas.setBackground(Color.BLACK);
        canvas.setIgnoreRepaint(true);
        canvas.setFocusTraversalKeysEnabled(false); // let Tab reach the game
        canvas.addKeyListener(input);
        canvas.addMouseListener(input);
        canvas.addMouseMotionListener(input);
        canvas.addMouseWheelListener(input);
        canvas.addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_F11 || (e.getKeyCode() == KeyEvent.VK_ENTER && e.isAltDown())) {
                    setFullscreen(!settings.fullscreen);
                }
            }
        });
        frame.add(canvas);
        frame.setIgnoreRepaint(true);

        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int w = (int) Math.min(screen.width * 0.86, 1600);
        int h = w * 9 / 16;
        if (h > screen.height * 0.86) { h = (int) (screen.height * 0.86); w = h * 16 / 9; }
        canvas.setPreferredSize(new Dimension(w, h));
        frame.pack();
        frame.setMinimumSize(new Dimension(800, 480));
        frame.setLocationRelativeTo(null);
        windowedBounds = frame.getBounds();

        // sprites are rasterised for the largest size the window can reach (fullscreen), so they stay crisp
        Rectangle full = frame.getGraphicsConfiguration().getBounds();
        Assets.setScale(Math.min(full.width / (double) GameConfig.WIDTH, full.height / (double) GameConfig.HEIGHT));

        blankCursor = Toolkit.getDefaultToolkit().createCustomCursor(new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB), new Point(), "blank");
        if (settings.fullscreen) applyFullscreen(true);
        frame.setVisible(true);
        canvas.createBufferStrategy(2);
        canvas.requestFocus();
    }

    public void setFullscreen(boolean on) {
        settings.fullscreen = on;
        settings.save();
        if (frame == null) return;
        SwingUtilities.invokeLater(() -> {
            synchronized (renderLock) {
                rebuilding = true;
                try {
                    applyFullscreen(on);
                    frame.setVisible(true);
                    canvas.createBufferStrategy(2);
                } catch (RuntimeException e) {
                    System.err.println("[window] fullscreen switch failed: " + e);
                } finally {
                    rebuilding = false;
                }
            }
            canvas.requestFocus();
        });
    }

    private void applyFullscreen(boolean on) {
        boolean wasVisible = frame.isVisible();
        if (wasVisible) frame.dispose();
        if (on) {
            windowedBounds = wasVisible ? frame.getBounds() : windowedBounds;
            frame.setUndecorated(true);
            frame.setBounds(frame.getGraphicsConfiguration().getBounds());
        } else {
            frame.setUndecorated(false);
            if (windowedBounds != null) frame.setBounds(windowedBounds);
        }
    }

    public void setCursorHidden(boolean hidden) {
        if (canvas == null || hidden == cursorHidden) return;
        cursorHidden = hidden;
        SwingUtilities.invokeLater(() -> canvas.setCursor(hidden ? blankCursor : Cursor.getDefaultCursor()));
    }

    // ------------------------------------------------------------------ loop

    private void padEvents() {
        int ev = input.pad().event();
        if (ev > 0) {
            screens.toast("CONTROLLER CONNECTED", "Ready for launch", "gamepad", Theme.GREEN);
            input.rumble(0.35, 0.35, 0.2);
        } else if (ev < 0) {
            screens.toast("CONTROLLER DISCONNECTED", "Game paused", "gamepad", Theme.AMBER);
            screens.focusLost(); // pauses a running mission
        }
    }

    private void loop() {
        final long tick = 1_000_000_000L / GameConfig.TICKS_PER_SECOND;
        long next = System.nanoTime();
        long fpsTimer = System.nanoTime();
        int frames = 0;
        long tickCount = 0;
        while (running) {
            long now = System.nanoTime();
            if (now - next > tick * 8) next = now; // we fell far behind (debugger, sleep): resync, don't spiral
            int steps = 0;
            while (now >= next && steps < 4) {
                try {
                    input.poll();
                    padEvents();
                    screens.update(GameConfig.DT);
                } catch (Throwable t) {
                    handleCrash(t);
                }
                next += tick;
                steps++;
                tickCount++;
            }
            // 30 fps mode: the simulation still runs at 60 Hz, we just draw every other tick
            boolean drawThisTick = !settings.fps30 || (tickCount & 1) == 0 || steps > 1;
            if (steps > 0 && !rebuilding && drawThisTick) {
                long r0 = System.nanoTime();
                try {
                    render();
                } catch (Throwable t) {
                    handleCrash(t); // never let a rendering hiccup kill the loop
                }
                frameMs = frameMs * 0.9 + (System.nanoTime() - r0) / 1e6 * 0.1;
                frames++;
            }
            if (System.nanoTime() - fpsTimer >= 500_000_000L) {
                fps = frames * 1e9 / (System.nanoTime() - fpsTimer);
                frames = 0;
                fpsTimer = System.nanoTime();
            }
            sleepUntil(next);
        }
    }

    /** Sleeps most of the remaining time, then yields for the last stretch for accurate pacing. */
    private static void sleepUntil(long target) {
        while (true) {
            long remaining = target - System.nanoTime();
            if (remaining <= 0) return;
            if (remaining > 2_000_000L) {
                try { Thread.sleep((remaining - 1_500_000L) / 1_000_000L); } catch (InterruptedException e) { return; }
            } else {
                Thread.onSpinWait();
                Thread.yield();
            }
        }
    }

    private void render() {
        synchronized (renderLock) {
            if (rebuilding) return;
            renderLocked();
        }
    }

    private void renderLocked() {
        BufferStrategy bs = canvas.getBufferStrategy();
        if (bs == null || !canvas.isDisplayable()) return;
        int cw = canvas.getWidth(), ch = canvas.getHeight();
        if (cw <= 0 || ch <= 0) return;
        double scale = Math.min(cw / (double) GameConfig.WIDTH, ch / (double) GameConfig.HEIGHT);
        double ox = (cw - GameConfig.WIDTH * scale) / 2, oy = (ch - GameConfig.HEIGHT * scale) / 2;
        input.setMapping(scale, ox, oy);
        try {
            do {
                do {
                    Graphics2D g = (Graphics2D) bs.getDrawGraphics();
                    try {
                        g.setColor(Color.BLACK);
                        g.fillRect(0, 0, cw, ch);
                        g.translate(ox, oy);
                        g.scale(scale, scale);
                        g.clipRect(0, 0, GameConfig.WIDTH, GameConfig.HEIGHT);
                        renderFrame(g);
                    } finally {
                        g.dispose();
                    }
                } while (bs.contentsRestored());
                bs.show();
            } while (bs.contentsLost());
            Toolkit.getDefaultToolkit().sync();
        } catch (IllegalStateException | NullPointerException e) {
            // the buffer strategy was invalidated (window rebuilt, display change): recreate it next frame
            try {
                if (canvas.isDisplayable()) canvas.createBufferStrategy(2);
            } catch (RuntimeException ignored) {
            }
        }
    }

    /** Draws one frame into {@code g} (already transformed to virtual coordinates). Used by tests too. */
    public void renderFrame(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, settings.quality == Settings.Quality.LOW
            ? RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR : RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_SPEED);
        try {
            screens.render(g);
        } catch (Throwable t) {
            handleCrash(t);
        }
        if (settings.showFps) {
            String s = String.format("%.0f FPS  %.1f ms", fps, frameMs);
            double target = settings.fps30 ? 29 : 58;
            Draw.text(g, s, Theme.bold(14), Theme.a(Color.BLACK, 0.7), GameConfig.WIDTH - 11, 21, Draw.RIGHT);
            Draw.text(g, s, Theme.bold(14), fps >= target ? Theme.GREEN : Theme.AMBER, GameConfig.WIDTH - 12, 20, Draw.RIGHT);
        }
    }

    /** Headless test helper: advances one tick. */
    public void step() {
        input.poll();
        screens.update(GameConfig.DT);
    }

    /** Headless test helper: renders the current frame to an image. */
    public BufferedImage snapshot() {
        BufferedImage img = new BufferedImage(GameConfig.WIDTH, GameConfig.HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        Images.quality(g);
        renderFrame(g);
        g.dispose();
        return img;
    }

    private long lastCrashReport;

    /** A bug must never silently kill the loop: log it and keep the game alive. */
    private void handleCrash(Throwable t) {
        if (headless) {
            if (t instanceof RuntimeException re) throw re;
            if (t instanceof Error err) throw err;
            throw new RuntimeException(t);
        }
        long now = System.currentTimeMillis();
        if (now - lastCrashReport > 2000) {
            lastCrashReport = now;
            System.err.println("[game] recovered from an error:");
            t.printStackTrace();
        }
    }
}
