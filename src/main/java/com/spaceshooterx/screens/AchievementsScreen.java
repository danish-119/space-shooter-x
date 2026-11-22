package com.spaceshooterx.screens;

import com.spaceshooterx.data.Achievement;
import com.spaceshooterx.engine.Ease;
import com.spaceshooterx.engine.GameApp;
import com.spaceshooterx.gfx.Assets;
import com.spaceshooterx.gfx.Draw;
import com.spaceshooterx.gfx.Theme;
import com.spaceshooterx.save.Profile;
import com.spaceshooterx.ui.Widget;

import java.awt.*;

/** Achievement gallery with progress toward each. Scrolls with the wheel or arrow keys. */
public final class AchievementsScreen extends MenuScreen {
    private static final double CW = 290, CH = 112, GX = 12, GY = 12, X0 = 40, Y0 = 170, VIEW_H = 470;
    private double scroll, scrollTarget;

    public AchievementsScreen(GameApp app) {
        super(app, "ACHIEVEMENTS", "Feats of a legendary pilot");
        addBackButton();
        Achievement[] all = Achievement.values();
        for (int i = 0; i < all.length; i++) {
            ui.add(new Card(X0 + (i % 4) * (CW + GX), Y0 + (i / 4) * (CH + GY), CW, CH, all[i]));
        }
        ui.setFocus(ui.widgets().get(1));
    }

    @Override
    protected void tick(double dt, boolean handled) {
        if (focused) scrollTarget += app.input().wheel() * 60;
        if (ui.focus() instanceof Card c) {
            double top = c.baseY - scrollTarget, bottom = top + CH;
            if (top < Y0) scrollTarget -= Y0 - top;
            if (bottom > Y0 + VIEW_H) scrollTarget += bottom - (Y0 + VIEW_H);
        }
        int rows = (Achievement.values().length + 3) / 4;
        double max = Math.max(0, rows * (CH + GY) - VIEW_H);
        scrollTarget = Math.max(0, Math.min(max, scrollTarget));
        scroll = Ease.approach(scroll, scrollTarget, 14, dt);
        for (var w : ui.widgets()) if (w instanceof Card c) c.y = c.baseY - scroll;
    }

    @Override
    public void render(Graphics2D g) {
        renderBackdrop(g, app.settings().quality);
        renderHeader(g);
        draw(g);
        Shape clip = g.getClip();
        g.clipRect(0, (int) Y0 - 6, W, (int) VIEW_H + 12);
        ui.render(g);
        g.setClip(clip);
        if (backButton != null) backButton.render(g);
        renderFooter(g);
    }

    @Override
    protected void draw(Graphics2D g) {
        Profile p = app.profile();
        int got = p.achievementCount(), total = Achievement.values().length;
        long earned = 0;
        for (Achievement a : Achievement.values()) if (p.has(a)) earned += a.reward;
        Draw.text(g, got + " / " + total + " unlocked", Theme.bold(20), Theme.TEXT, 40, 140, Draw.LEFT);
        Draw.bar(g, 230, 130, 360, 8, got / (double) total, Theme.AMBER, Theme.ORANGE);
        Draw.text(g, "Rewards earned", Theme.semi(16), Theme.TEXT_3, 640, 140, Draw.LEFT);
        Draw.credits(g, earned, 760, 134, 18, Draw.LEFT, Theme.AMBER);
    }

    @Override protected String[] footerHints() {
        return new String[] { "ARROWS", "Browse", "WHEEL", "Scroll", "ESC", "Back" };
    }

    private final class Card extends Widget {
        final Achievement a;
        final double baseY;

        Card(double x, double y, double w, double h, Achievement a) {
            super(x, y, w, h);
            this.a = a;
            this.baseY = y;
        }

        @Override public boolean focusable() { return true; }
        @Override public boolean activate() { return true; }

        @Override public void render(Graphics2D g) {
            if (y + h < Y0 - 10 || y > Y0 + VIEW_H + 10) return;
            Profile p = app.profile();
            boolean done = p.has(a);
            long prog = Math.min(a.target, a.progress(p));
            Draw.panel(g, x, y, w, h, done ? Theme.AMBER : (focused ? Theme.CYAN : null), done ? 1 : 0.75 + 0.25 * hoverAnim);
            Color c = done ? Theme.AMBER : Theme.TEXT_3;
            g.setColor(Theme.a(c, done ? 0.18 : 0.08));
            g.fillOval((int) x + 14, (int) y + 16, 48, 48);
            if (done) {
                g.setStroke(Draw.stroke(2));
                g.setColor(Theme.a(Theme.AMBER, 0.7));
                g.drawOval((int) x + 14, (int) y + 16, 48, 48);
            }
            Assets.drawIcon(g, a.icon, x + 26, y + 28, 24, c);
            Draw.text(g, a.title.toUpperCase(), Theme.bold(16), done ? Theme.TEXT : Theme.TEXT_2, x + 74, y + 32, Draw.LEFT);
            Draw.paragraph(g, a.description, Theme.medium(13), Theme.TEXT_3, x + 74, y + 50, w - 88, 15);
            double by = y + h - 22;
            if (done) {
                Assets.drawIcon(g, "check", x + 14, by - 9, 18, Theme.GREEN);
                Draw.textMid(g, "UNLOCKED", Theme.bold(13), Theme.GREEN, x + 36, by, Draw.LEFT);
            } else {
                Draw.bar(g, x + 14, by - 4, 120, 7, prog / (double) a.target, Theme.CYAN, Theme.BLUE);
                Draw.textMid(g, String.format("%,d / %,d", prog, a.target), Theme.semi(13), Theme.TEXT_3, x + 142, by, Draw.LEFT);
            }
            Draw.credits(g, a.reward, x + w - 14, by, 14, Draw.RIGHT, done ? Theme.a(Theme.AMBER, 0.6) : Theme.AMBER);
        }
    }
}
