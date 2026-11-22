package com.spaceshooterx.screens;

import com.spaceshooterx.audio.Sfx;
import com.spaceshooterx.audio.SoundManager;
import com.spaceshooterx.core.GameConfig;
import com.spaceshooterx.engine.Ease;
import com.spaceshooterx.engine.GameApp;
import com.spaceshooterx.engine.Screen;
import com.spaceshooterx.gfx.Assets;
import com.spaceshooterx.gfx.Draw;
import com.spaceshooterx.gfx.Theme;
import com.spaceshooterx.ui.Button;
import com.spaceshooterx.ui.UiGroup;

import java.awt.*;
import java.util.List;

/** Modal confirmation dialog (purchases, quitting, resetting progress). */
public final class Dialog extends Screen {
    private final String title, body, icon;
    private final Color accent;
    private final UiGroup ui = new UiGroup();
    private final Runnable onCancel;
    private final double w = 560, h;
    private final Long price;
    private boolean closing;
    private double closeT;
    private Runnable after;

    public Dialog(GameApp app, String title, String body, String icon, Color accent, String confirmLabel, String cancelLabel,
                  Long price, Runnable onConfirm, Runnable onCancel) {
        super(app);
        this.title = title;
        this.body = body;
        this.icon = icon;
        this.accent = accent;
        this.price = price;
        this.onCancel = onCancel;
        this.h = 250 + (price != null ? 40 : 0);
        double x = (GameConfig.WIDTH - w) / 2, y = (GameConfig.HEIGHT - h) / 2;
        double bw = cancelLabel != null ? 220 : 300;
        Button ok = Button.of(cancelLabel != null ? x + w - 36 - bw : x + (w - bw) / 2, y + h - 74, bw, 50, confirmLabel, null,
            accent == Theme.RED ? Button.Style.DANGER : Button.Style.PRIMARY, () -> close(onConfirm));
        ok.accent = accent;
        ok.sound = false;
        if (cancelLabel != null) {
            Button cancel = Button.of(x + 36, y + h - 74, bw, 50, cancelLabel, null, Button.Style.SECONDARY, this::cancel);
            ui.add(cancel);
            ui.add(ok);
            ui.setFocus(accent == Theme.RED ? cancel : ok);
        } else {
            ui.add(ok);
            ui.setFocus(ok);
        }
    }

    public static Dialog confirm(GameApp app, String title, String body, String icon, Color accent, String confirm, Runnable onConfirm) {
        return new Dialog(app, title, body, icon, accent, confirm, "Cancel", null, onConfirm, null);
    }

    public static Dialog info(GameApp app, String title, String body, String icon, Color accent) {
        return new Dialog(app, title, body, icon, accent, "OK", null, null, () -> { }, null);
    }

    public static Dialog purchase(GameApp app, String item, String detail, long price, Runnable onConfirm) {
        return new Dialog(app, "Confirm Purchase", item + "\n" + detail, "shop", Theme.AMBER, "Buy", "Cancel", price, onConfirm, null);
    }

    private void cancel() {
        SoundManager.play(Sfx.UI_BACK);
        close(onCancel);
    }

    private void close(Runnable then) {
        if (closing) return;
        closing = true;
        after = then;
    }

    @Override public boolean overlay() { return true; }

    @Override
    public void update(double dt) {
        if (closing) {
            closeT += dt;
            if (closeT > 0.16) {
                app.screens().pop(this);
                if (after != null) after.run();
            }
            return;
        }
        boolean handled = ui.update(dt, app.input(), focused);
        if (focused && !handled && app.input().back()) cancel();
    }

    @Override
    public void render(Graphics2D g) {
        double in = Ease.outCubic(time / 0.22) * (closing ? 1 - closeT / 0.16 : 1);
        Draw.scrim(g, 0.85 * in, GameConfig.WIDTH, GameConfig.HEIGHT);
        double x = (GameConfig.WIDTH - w) / 2, y = (GameConfig.HEIGHT - h) / 2 + (1 - in) * 30;
        Composite c = g.getComposite();
        g.setComposite(com.spaceshooterx.gfx.Sprite.Alpha.get(in));
        Draw.panel(g, x, y, w, h, accent);
        g.setColor(Theme.a(accent, 0.15));
        g.fillOval((int) x + 30, (int) y + 30, 56, 56);
        Assets.drawIcon(g, icon, x + 42, y + 42, 32, accent);
        Draw.text(g, title, Theme.display(24), Theme.TEXT, x + 104, y + 66, Draw.LEFT);
        double ty = y + 120;
        String[] parts = body.split("\n", 2);
        Draw.text(g, parts[0], Theme.bold(22), Theme.TEXT, x + 36, ty, Draw.LEFT);
        if (parts.length > 1) {
            List<String> lines = Draw.wrap(g, parts[1], Theme.medium(17), w - 72);
            double ly = ty + 26;
            for (String l : lines) {
                Draw.text(g, l, Theme.medium(17), Theme.TEXT_2, x + 36, ly, Draw.LEFT);
                ly += 22;
            }
        }
        if (price != null) {
            boolean ok = app.profile().canAfford(price.intValue());
            double py = y + h - 108;
            Draw.text(g, "PRICE", Theme.bold(13), Theme.TEXT_3, x + 36, py + 5, Draw.LEFT);
            Draw.credits(g, price, x + 96, py, 22, Draw.LEFT, Theme.AMBER);
            Draw.text(g, "BALANCE AFTER", Theme.bold(13), Theme.TEXT_3, x + w - 200, py + 5, Draw.RIGHT);
            Draw.credits(g, app.profile().credits() - price, x + w - 36, py, 18, Draw.RIGHT, ok ? Theme.TEXT_2 : Theme.RED);
        }
        ui.render(g);
        g.setComposite(c);
    }
}
