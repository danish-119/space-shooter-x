package com.spaceshooterx.screens;

import com.spaceshooterx.audio.Music;
import com.spaceshooterx.audio.Sfx;
import com.spaceshooterx.audio.SoundManager;
import com.spaceshooterx.core.GameConfig;
import com.spaceshooterx.engine.Ease;
import com.spaceshooterx.engine.GameApp;
import com.spaceshooterx.engine.Screen;
import com.spaceshooterx.gfx.*;
import com.spaceshooterx.save.Profile;
import com.spaceshooterx.ui.Button;
import com.spaceshooterx.ui.UiGroup;

import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;

/**
 * Base for every menu screen: the shared animated backdrop (it keeps moving across screen changes),
 * the header with back button and title, the pilot/credits chips and a footer with key hints.
 */
public abstract class MenuScreen extends Screen {
    protected static final int W = GameConfig.WIDTH, H = GameConfig.HEIGHT;
    private static SpaceBackground backdrop;
    private static double backdropTime;

    protected final UiGroup ui = new UiGroup();
    protected final String title;
    protected final String subtitle;
    protected Button backButton;
    /** Smoothly animated credit counter so purchases visibly "spend". */
    private double shownCredits = -1;
    private double creditPulse;
    private int lastCredits;

    protected MenuScreen(GameApp app, String title, String subtitle) {
        super(app);
        this.title = title;
        this.subtitle = subtitle;
    }

    public static synchronized SpaceBackground backdrop() {
        if (backdrop == null) backdrop = new SpaceBackground("bg_menu", null, Theme.VIOLET);
        return backdrop;
    }

    @Override public Music music() { return Music.MENU; }

    protected void addBackButton() {
        backButton = ui.add(Button.of(36, 30, 52, 46, "", "back", Button.Style.SECONDARY, this::back));
        backButton.hint = "Back";
    }

    /** Default back behaviour: return to the main menu. */
    protected void back() {
        SoundManager.play(Sfx.UI_BACK);
        app.screens().go(new MainMenuScreen(app));
    }

    @Override
    public void update(double dt) {
        if (backdropOwner()) {
            backdropTime += dt;
            backdrop().update(dt);
        }
        Profile p = app.profile();
        if (shownCredits < 0) { shownCredits = p.credits(); lastCredits = p.credits(); }
        if (p.credits() != lastCredits) {
            creditPulse = 1;
            lastCredits = p.credits();
        }
        shownCredits = Ease.approach(shownCredits, p.credits(), 7, dt);
        if (Math.abs(shownCredits - p.credits()) < 0.5) shownCredits = p.credits();
        creditPulse = Math.max(0, creditPulse - dt * 2);
        boolean handled = ui.update(dt, app.input(), focused);
        if (focused && !handled && !ui.capturing() && app.input().back() && backButton != null) {
            backButton.press();
            back();
        }
        tick(dt, handled);
    }

    /** Only the bottom screen advances the shared backdrop (overlays don't speed it up). */
    private boolean backdropOwner() {
        var st = app.screens().stack();
        for (Screen s : st) if (s instanceof MenuScreen) return s == this;
        return true;
    }

    /** Screen-specific logic. {@code handledByUi} is true if a widget consumed input this tick. */
    protected abstract void tick(double dt, boolean handledByUi);

    @Override
    public void render(Graphics2D g) {
        renderBackdrop(g, app.settings().quality);
        renderHeader(g);
        draw(g);
        ui.render(g);
        renderFooter(g);
    }

    private static java.awt.image.BufferedImage vignette;

    private static synchronized java.awt.image.BufferedImage vignette() {
        if (vignette == null) {
            double s = Assets.scale();
            vignette = Images.translucent((int) (W * s / 2), (int) (H * s / 2));
            Graphics2D vg = vignette.createGraphics();
            vg.scale(s / 2, s / 2);
            vg.setPaint(new RadialGradientPaint(new java.awt.geom.Point2D.Double(W / 2.0, H / 2.0), W * 0.75f,
                new float[] { 0.45f, 1f }, new Color[] { new Color(0, 0, 0, 0), new Color(0, 0, 8, 190) }));
            vg.fill(new Rectangle2D.Double(0, 0, W, H));
            vg.dispose();
        }
        return vignette;
    }

    public static void renderBackdrop(Graphics2D g, com.spaceshooterx.save.Settings.Quality q) {
        backdrop().render(g, q);
        // calm the nebula down so panels and text read clearly on every menu screen
        g.setColor(Theme.a(Theme.BG, 0.32));
        g.fillRect(0, 0, W, H);
        // vignette + subtle scanline grid for the "tactical display" feel (the full-screen alpha blend is
        // too expensive for the software renderer, so it is dropped there)
        if (Images.accelerated() || GraphicsEnvironment.isHeadless()) g.drawImage(vignette(), 0, 0, W, H, null);
        g.setColor(Theme.a(Theme.CYAN, 0.025));
        int off = (int) (backdropTime * 18) % 6;
        for (int y = off; y < H; y += 6) g.fillRect(0, y, W, 1);
    }

    protected void renderHeader(Graphics2D g) {
        if (title == null) {
            renderChips(g);
            return;
        }
        double tx = backButton != null ? 108 : 48;
        Draw.text(g, title, Theme.display(34), Theme.TEXT, tx, 66, Draw.LEFT);
        if (subtitle != null) Draw.spaced(g, subtitle.toUpperCase(), Theme.bold(13), Theme.CYAN, tx + 2, 88, 2.2, Draw.LEFT);
        renderChips(g);
    }

    /** Pilot level + XP ring and credits, top right. */
    protected void renderChips(Graphics2D g) {
        Profile p = app.profile();
        double right = W - 36;
        // credits chip
        String cs = String.format("%,d", Math.round(shownCredits));
        double cw = Draw.width(g, cs, Theme.bold(22)) + 64;
        double cx = right - cw;
        Draw.panel(g, cx, 30, cw, 46, null);
        if (creditPulse > 0) {
            g.setColor(Theme.a(Theme.AMBER, 0.25 * creditPulse));
            g.fill(Draw.chamfer(cx, 30, cw, 46, 10));
        }
        Assets.drawIcon(g, "credits", cx + 14, 41, 24, Theme.AMBER);
        Draw.textMid(g, cs, Theme.bold(22), Theme.AMBER, cx + 46, 53, Draw.LEFT);
        // pilot chip
        int lvl = p.level();
        double frac = p.xpIntoLevel() / (double) Profile.xpForLevel(lvl);
        double pw = 150, px = cx - pw - 12;
        Draw.panel(g, px, 30, pw, 46, null);
        double rcx = px + 26, rcy = 53;
        Draw.ring(g, rcx, rcy, 15, frac, Theme.VIOLET, 3.5);
        Draw.textMid(g, String.valueOf(lvl), Theme.bold(15), Theme.TEXT, rcx, rcy, Draw.CENTER);
        Draw.text(g, "PILOT LEVEL", Theme.bold(11), Theme.TEXT_3, px + 50, 48, Draw.LEFT);
        Draw.text(g, Math.round(frac * 100) + "% to " + (lvl + 1), Theme.semi(15), Theme.VIOLET, px + 50, 66, Draw.LEFT);
    }

    protected void renderFooter(Graphics2D g) {
        String[] hints = footerHints();
        if (hints == null) return;
        double x = 40, y = H - 30;
        g.setPaint(new GradientPaint(0, H - 60, Theme.a(Color.BLACK, 0), 0, H, Theme.a(Color.BLACK, 0.55)));
        g.fillRect(0, H - 60, W, 60);
        for (int i = 0; i + 1 < hints.length; i += 2) {
            x += Draw.keycap(g, app.input().hint(hints[i]), x, y, 24) + 8;
            x += Draw.text(g, hints[i + 1], Theme.semi(15), Theme.TEXT_2, x, y + 5, Draw.LEFT) + 26;
        }
        Draw.text(g, "v" + GameConfig.VERSION, Theme.semi(13), Theme.TEXT_3, W - 36, y + 5, Draw.RIGHT);
    }

    protected String[] footerHints() {
        return new String[] { "ARROWS", "Navigate", "ENTER", "Select", "ESC", "Back" };
    }

    /** Screen-specific content, drawn under the widgets. */
    protected abstract void draw(Graphics2D g);

    // ------------------------------------------------------------------ helpers used by several menus

    /** Entrance animation factor 0..1 for staggered reveals. */
    protected double reveal(double delay) { return Ease.outCubic((time - delay) / 0.45); }

    protected static void softSpot(Graphics2D g, double cx, double cy, double r, Color c, double a) {
        g.setPaint(new RadialGradientPaint(new java.awt.geom.Point2D.Double(cx, cy), (float) r, new float[] { 0, 1 },
            new Color[] { Theme.a(c, a), Theme.a(c, 0) }));
        g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
    }
}
