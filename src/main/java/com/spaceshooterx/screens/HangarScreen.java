package com.spaceshooterx.screens;

import com.spaceshooterx.audio.Sfx;
import com.spaceshooterx.audio.SoundManager;
import com.spaceshooterx.data.*;
import com.spaceshooterx.effects.ParticleSystem;
import com.spaceshooterx.engine.GameApp;
import com.spaceshooterx.game.Loadout;
import com.spaceshooterx.gfx.*;
import com.spaceshooterx.save.Profile;
import com.spaceshooterx.ui.Button;
import com.spaceshooterx.ui.Widget;

import java.awt.*;

/** Choose and inspect your ship, weapon and paint job. */
public final class HangarScreen extends MenuScreen {
    private ShipType preview;
    private final ParticleSystem fx = new ParticleSystem(200);
    private final Button equip;
    private double swap = 1;

    public HangarScreen(GameApp app) {
        super(app, "HANGAR", "Configure your ship");
        addBackButton();
        preview = app.profile().ship();
        ShipType[] ships = ShipType.values();
        for (int i = 0; i < ships.length; i++) ui.add(new ShipCard(40, 120 + i * 86, 270, 78, ships[i]));
        WeaponType[] ws = WeaponType.values();
        for (int i = 0; i < ws.length; i++) ui.add(new WeaponCard(866 + (i % 2) * 192, 432 + (i / 2) * 80, 184, 72, ws[i]));
        Skin[] skins = Skin.values();
        for (int i = 0; i < skins.length; i++) ui.add(new SkinSwatch(352 + i * 58, 588, 50, 50, skins[i]));
        equip = ui.add(new Button(372, 520, 210, 48, "EQUIP SHIP", "check", Button.Style.PRIMARY, this::equip));
        ui.add(Button.of(600, 520, 210, 48, "SHOP", "shop", Button.Style.SECONDARY, () -> app.screens().go(new ShopScreen(app, 0))));
        for (Widget w : ui.widgets()) if (w instanceof ShipCard c && c.ship == preview) ui.setFocus(w);
        fx.setQuality(app.settings().quality);
    }

    private boolean equip() {
        Profile p = app.profile();
        if (!p.owns(preview)) {
            app.screens().go(new ShopScreen(app, 0));
            return true;
        }
        if (p.ship() == preview) return false;
        p.setShip(preview);
        p.save();
        SoundManager.play(Sfx.UI_PURCHASE, 0, 0.6, 1.2);
        fx.sparkle(590, 330, Theme.CYAN, 40);
        return true;
    }

    private void setPreview(ShipType s) {
        if (s != preview) {
            preview = s;
            swap = 0;
        }
    }

    @Override
    protected void tick(double dt, boolean handled) {
        fx.update(dt);
        swap = Math.min(1, swap + dt * 3.5);
        Profile p = app.profile();
        boolean owned = p.owns(preview);
        equip.label = !owned ? "UNLOCK IN SHOP" : (p.ship() == preview ? "EQUIPPED" : "EQUIP SHIP");
        equip.icon = !owned ? "lock" : "check";
        equip.enabled = !owned || p.ship() != preview;
        Color glow = p.skin(preview).glow(preview);
        for (int s = -1; s <= 1; s += 2) {
            fx.spawn(ParticleSystem.GLOW, 590 + s * 30 + (Math.random() - 0.5) * 6, 400, (Math.random() - 0.5) * 16, 220 + Math.random() * 100, 0.3, 14, 2, 1, glow);
        }
    }

    @Override
    protected void draw(Graphics2D g) {
        Profile p = app.profile();
        Skin skin = p.skin(preview);
        // ---------- centre preview
        double cx = 590, cy = 300 + Math.sin(time * 1.4) * 8;
        softSpot(g, cx, cy, 240, skin.glow(preview), 0.22);
        g.setStroke(Draw.stroke(1.5));
        for (int i = 0; i < 3; i++) {
            double r = 130 + i * 40;
            g.setColor(Theme.a(Theme.CYAN, 0.12 - i * 0.03));
            g.drawOval((int) (cx - r), (int) (cy + 70 - r * 0.25), (int) (r * 2), (int) (r * 0.5));
        }
        fx.render(g);
        Sprite big = Assets.ship(preview, skin, 220);
        double e = com.spaceshooterx.engine.Ease.outBack(swap);
        big.drawAlpha(g, cx, cy, 0, Math.sin(time * 0.8) * 0.04, 0.7 + 0.3 * e, (float) Math.min(1, swap * 1.5));
        Draw.text(g, preview.title.toUpperCase(), Theme.display(32), Theme.TEXT, cx, 152, Draw.CENTER);
        Draw.spaced(g, preview.role.toUpperCase(), Theme.bold(13), Theme.CYAN, cx, 176, 3, Draw.CENTER);
        Draw.text(g, "PAINT: " + skin.title.toUpperCase(), Theme.bold(12), Theme.TEXT_3, 352, 580, Draw.LEFT);

        // ---------- stats panel
        double px = 856, py = 110, pw = 390, ph = 290;
        Draw.panel(g, px, py, pw, ph, Theme.CYAN);
        Draw.text(g, "PERFORMANCE", Theme.bold(12), Theme.TEXT_3, px + 22, py + 30, Draw.LEFT);
        Draw.text(g, "with your upgrades", Theme.medium(13), Theme.TEXT_3, px + pw - 22, py + 30, Draw.RIGHT);
        Loadout cur = Loadout.from(p), pv = Loadout.from(p, preview, p.weapon());
        double sx = px + 22, sw = pw - 44, sy = py + 60;
        boolean cmp = preview != p.ship();
        Draw.statBar(g, "Hull", pv.hullMax / 270, cmp ? cur.hullMax / 270 : -1, String.valueOf(Math.round(pv.hullMax)), sx, sy, sw, Theme.GREEN);
        Draw.statBar(g, "Shield", pv.shieldMax / 160, cmp ? cur.shieldMax / 160 : -1, String.valueOf(Math.round(pv.shieldMax)), sx, sy + 30, sw, Theme.BLUE);
        Draw.statBar(g, "Speed", pv.speed / 560, cmp ? cur.speed / 560 : -1, String.valueOf(Math.round(pv.speed)), sx, sy + 60, sw, Theme.CYAN);
        Draw.statBar(g, "Fire rate", pv.fireRateMul / 1.6, cmp ? cur.fireRateMul / 1.6 : -1, String.format("x%.2f", pv.fireRateMul), sx, sy + 90, sw, Theme.AMBER);
        Draw.statBar(g, "Damage", pv.damageMul / 2.2, cmp ? cur.damageMul / 2.2 : -1, String.format("x%.2f", pv.damageMul), sx, sy + 120, sw, Theme.RED);
        // ability
        double ay = sy + 146;
        Draw.well(g, sx, ay, sw, 74);
        g.setColor(Theme.a(Theme.MAGENTA, 0.15));
        g.fillOval((int) sx + 10, (int) ay + 10, 44, 44);
        Assets.drawIcon(g, preview.ability.icon, sx + 18, ay + 18, 28, Theme.MAGENTA);
        Draw.text(g, preview.ability.title.toUpperCase() + "   " + Math.round(pv.abilityCooldown) + "s", Theme.bold(16), Theme.MAGENTA, sx + 66, ay + 24, Draw.LEFT);
        Draw.paragraph(g, preview.ability.description, Theme.medium(13), Theme.TEXT_2, sx + 66, ay + 44, sw - 76, 15);

        // ---------- weapon header
        Draw.text(g, "PRIMARY WEAPON", Theme.bold(12), Theme.TEXT_3, 866, 422, Draw.LEFT);
        Draw.text(g, String.format("%,.0f DPS at max power", Loadout.from(p).dps(5)), Theme.semi(14), Theme.AMBER, 1242, 422, Draw.RIGHT);
        // lore
        Draw.paragraph(g, preview.lore, Theme.medium(15), Theme.TEXT_3, 352, 470, 476, 19);
    }

    // ------------------------------------------------------------------ widgets

    private final class ShipCard extends Widget {
        final ShipType ship;

        ShipCard(double x, double y, double w, double h, ShipType ship) {
            super(x, y, w, h);
            this.ship = ship;
        }

        @Override public boolean focusable() { return true; }

        @Override public void animate(double dt) {
            super.animate(dt);
            if (focused) setPreview(ship);
        }

        @Override public boolean activate() {
            setPreview(ship);
            return equip();
        }

        @Override public void render(Graphics2D g) {
            Profile p = app.profile();
            boolean owned = p.owns(ship), sel = preview == ship, eq = p.ship() == ship;
            Draw.panel(g, x + hoverAnim * 6, y, w, h, sel ? Theme.CYAN : null, 0.7 + 0.3 * Math.max(hoverAnim, sel ? 1 : 0));
            double ox = x + hoverAnim * 6;
            Assets.ship(ship, p.skin(ship), 64).drawFit(g, ox + 10, y + 7, 64, 64, 0);
            if (!owned) {
                g.setColor(Theme.a(Theme.BG, 0.55));
                g.fillRect((int) ox + 12, (int) y + 9, 60, 60);
                Assets.drawIcon(g, "lock", ox + 32, y + 29, 20, Theme.TEXT_2);
            }
            Draw.text(g, ship.title.toUpperCase(), Theme.bold(19), owned ? Theme.TEXT : Theme.TEXT_2, ox + 84, y + 32, Draw.LEFT);
            if (eq) Draw.tag(g, "EQUIPPED", ox + 84, y + 54, Theme.CYAN, 11, true);
            else if (owned) Draw.text(g, ship.role, Theme.medium(14), Theme.TEXT_3, ox + 84, y + 58, Draw.LEFT);
            else if (p.level() < ship.levelRequired) Draw.text(g, "Requires pilot level " + ship.levelRequired, Theme.medium(14), Theme.RED, ox + 84, y + 58, Draw.LEFT);
            else Draw.credits(g, ship.price, ox + 84, y + 53, 15, Draw.LEFT, p.canAfford(ship.price) ? Theme.AMBER : Theme.TEXT_3);
        }
    }

    private final class WeaponCard extends Widget {
        final WeaponType weapon;

        WeaponCard(double x, double y, double w, double h, WeaponType weapon) {
            super(x, y, w, h);
            this.weapon = weapon;
        }

        @Override public boolean focusable() { return true; }

        @Override public boolean activate() {
            Profile p = app.profile();
            if (!p.owns(weapon)) {
                app.screens().go(new ShopScreen(app, 1));
                return true;
            }
            if (p.weapon() == weapon) return false;
            p.setWeapon(weapon);
            p.save();
            SoundManager.play(Sfx.UI_PURCHASE, 0, 0.5, 1.3);
            return true;
        }

        @Override public void render(Graphics2D g) {
            Profile p = app.profile();
            boolean owned = p.owns(weapon), eq = p.weapon() == weapon;
            Draw.panel(g, x, y, w, h, eq ? weapon.color : null, 0.7 + 0.3 * Math.max(hoverAnim, eq ? 1 : 0));
            if (hoverAnim > 0.01) {
                g.setColor(Theme.a(weapon.color, 0.08 * hoverAnim));
                g.fill(Draw.chamfer(x, y, w, h, 12));
            }
            g.setColor(Theme.a(weapon.color, owned ? 0.15 : 0.05));
            g.fillOval((int) x + 12, (int) y + 15, 44, 44);
            Assets.drawIcon(g, weapon.icon, x + 22, y + 25, 24, owned ? weapon.color : Theme.TEXT_3);
            Draw.text(g, weapon.title.toUpperCase(), Theme.bold(15), owned ? Theme.TEXT : Theme.TEXT_2, x + 66, y + 30, Draw.LEFT);
            if (owned) Draw.pips(g, x + 66, y + 44, WeaponType.MAX_LEVEL, p.weaponLevel(weapon), 7, weapon.color);
            else Assets.drawIcon(g, "lock", x + 66, y + 40, 16, Theme.TEXT_3);
            if (eq) Assets.drawIcon(g, "check", x + w - 28, y + 10, 18, weapon.color);
            if (focused && focusAnim > 0.05) {
                g.setStroke(Draw.stroke(1.6));
                g.setColor(Theme.a(Color.WHITE, 0.7 * focusAnim));
                g.draw(Draw.chamfer(x - 3, y - 3, w + 6, h + 6, 14));
            }
        }
    }

    private final class SkinSwatch extends Widget {
        final Skin skin;

        SkinSwatch(double x, double y, double w, double h, Skin skin) {
            super(x, y, w, h);
            this.skin = skin;
            hint = skin.title;
        }

        @Override public boolean focusable() { return true; }

        @Override public boolean activate() {
            Profile p = app.profile();
            if (!p.owns(skin)) {
                app.screens().go(new ShopScreen(app, 3));
                return true;
            }
            p.setSkin(preview, skin);
            p.save();
            SoundManager.play(Sfx.UI_TOGGLE);
            fx.sparkle(590, 300, skin.glow(preview), 30);
            return true;
        }

        @Override public void render(Graphics2D g) {
            Profile p = app.profile();
            boolean owned = p.owns(skin), eq = p.skin(preview) == skin;
            double s = 1 + hoverAnim * 0.08;
            double cx = cx(), cy = cy(), r = w / 2 * s;
            g.setPaint(new GradientPaint((float) (cx - r), (float) (cy - r), skin.light(preview), (float) (cx + r), (float) (cy + r), skin.dark(preview)));
            g.fillOval((int) (cx - r), (int) (cy - r), (int) (r * 2), (int) (r * 2));
            g.setColor(skin.accent(preview));
            g.fillOval((int) (cx - r * 0.3), (int) (cy - r * 0.3), (int) (r * 0.6), (int) (r * 0.6));
            g.setStroke(Draw.stroke(eq ? 3 : 1.2));
            g.setColor(eq ? Theme.CYAN : Theme.a(Color.WHITE, 0.3 + 0.5 * hoverAnim));
            g.drawOval((int) (cx - r), (int) (cy - r), (int) (r * 2), (int) (r * 2));
            if (!owned) {
                g.setColor(Theme.a(Theme.BG, 0.6));
                g.fillOval((int) (cx - r), (int) (cy - r), (int) (r * 2), (int) (r * 2));
                Assets.drawIcon(g, "lock", cx - 9, cy - 9, 18, Theme.TEXT_2);
            }
            if (hoverAnim > 0.3) Draw.text(g, skin.title, Theme.bold(13), Theme.a(Theme.TEXT, hoverAnim), cx, y + h + 18, Draw.CENTER);
        }
    }
}
