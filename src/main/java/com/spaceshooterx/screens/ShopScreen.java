package com.spaceshooterx.screens;

import com.spaceshooterx.audio.Sfx;
import com.spaceshooterx.audio.SoundManager;
import com.spaceshooterx.data.*;
import com.spaceshooterx.effects.ParticleSystem;
import com.spaceshooterx.engine.GameApp;
import com.spaceshooterx.game.Loadout;
import com.spaceshooterx.gfx.*;
import com.spaceshooterx.save.Profile;
import com.spaceshooterx.ui.TabBar;
import com.spaceshooterx.ui.Widget;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/** The shop: ships, weapons and weapon levels, ship systems and paint schemes. Every item changes gameplay or looks. */
public final class ShopScreen extends MenuScreen {
    private final TabBar tabs;
    private final List<Card> cards = new ArrayList<>();
    private final ParticleSystem fx = new ParticleSystem(400);
    private String message;
    private Color messageColor = Theme.RED;
    private double messageT;

    // ------------------------------------------------------------------ items

    private abstract static class Item {
        abstract String title();
        abstract String description();
        abstract String icon();
        abstract Color color();
        Sprite sprite() { return null; }
        abstract int price();
        int levelRequired() { return 0; }
        int level() { return -1; }
        int maxLevel() { return -1; }
        abstract boolean owned();
        boolean complete() { return owned() && (maxLevel() < 0 || level() >= maxLevel()); }
        abstract void buy(Profile p);
        /** Before -> after lines shown in the detail panel. */
        List<String[]> effects(Profile p) { return List.of(); }
        String ownedLabel() { return "OWNED"; }
        /** Unlocked by an achievement rather than credits. */
        Achievement unlockedBy() { return null; }
    }

    private final class ShipItem extends Item {
        final ShipType s;
        ShipItem(ShipType s) { this.s = s; }
        String title() { return s.title; }
        String description() { return s.lore; }
        String icon() { return "hangar"; }
        Color color() { return s.glow; }
        Sprite sprite() { return Assets.ship(s, app.profile().skin(s), 64); }
        int price() { return s.price; }
        int levelRequired() { return s.levelRequired; }
        boolean owned() { return app.profile().owns(s); }
        void buy(Profile p) { p.unlock(s); p.setShip(s); }
        List<String[]> effects(Profile p) {
            Loadout l = Loadout.from(p, s, p.weapon());
            return List.of(new String[] { "Hull", String.valueOf(Math.round(l.hullMax)) }, new String[] { "Shield", String.valueOf(Math.round(l.shieldMax)) },
                new String[] { "Speed", String.valueOf(Math.round(l.speed)) }, new String[] { "Damage", String.format("x%.2f", l.damageMul) },
                new String[] { "Ability", s.ability.title });
        }
    }

    private final class WeaponItem extends Item {
        final WeaponType w;
        WeaponItem(WeaponType w) { this.w = w; }
        String title() { return w.title; }
        String description() { return w.description; }
        String icon() { return w.icon; }
        Color color() { return w.color; }
        int price() { Profile p = app.profile(); return p.owns(w) ? w.upgradeCost(p.weaponLevel(w)) : w.price; }
        int levelRequired() { return app.profile().owns(w) ? 0 : w.levelRequired; }
        int level() { return app.profile().owns(w) ? app.profile().weaponLevel(w) : 0; }
        int maxLevel() { return WeaponType.MAX_LEVEL; }
        boolean owned() { return app.profile().owns(w); }
        boolean complete() { return owned() && level() >= maxLevel(); }
        void buy(Profile p) {
            if (!p.owns(w)) { p.unlock(w); p.setWeapon(w); }
            else p.setWeaponLevel(w, p.weaponLevel(w) + 1);
        }
        List<String[]> effects(Profile p) {
            int l = p.owns(w) ? p.weaponLevel(w) : 0;
            int nl = Math.min(WeaponType.MAX_LEVEL, l + 1);
            String dmg = l == 0 ? "+" + Math.round((WeaponType.levelDamage(1) - 1) * 100) + "%"
                : "+" + Math.round((WeaponType.levelDamage(l) - 1) * 100) + "%  >  +" + Math.round((WeaponType.levelDamage(nl) - 1) * 100) + "%";
            return List.of(new String[] { "Weapon level", l == 0 ? "Unlock (level 1)" : l + "  >  " + nl },
                new String[] { "Damage bonus", dmg },
                new String[] { "Starting power", (l == 0 ? 1 : WeaponType.startPower(l)) + "  >  " + WeaponType.startPower(nl) });
        }
        String ownedLabel() { return "MAX LEVEL"; }
    }

    private final class UpgradeItem extends Item {
        final Upgrade u;
        UpgradeItem(Upgrade u) { this.u = u; }
        String title() { return u.title; }
        String description() { return u.description; }
        String icon() { return u.icon; }
        Color color() { return Theme.CYAN; }
        int price() { return u.cost(app.profile().upgrade(u)); }
        int level() { return app.profile().upgrade(u); }
        int maxLevel() { return u.maxLevel; }
        boolean owned() { return level() >= maxLevel(); }
        boolean complete() { return owned(); }
        void buy(Profile p) { p.setUpgrade(u, p.upgrade(u) + 1); }
        List<String[]> effects(Profile p) {
            Loadout a = Loadout.from(p);
            int[] ups = new int[Upgrade.values().length];
            for (Upgrade x : Upgrade.values()) ups[x.ordinal()] = p.upgrade(x);
            ups[u.ordinal()] = Math.min(u.maxLevel, ups[u.ordinal()] + 1);
            Loadout b = new Loadout(a.ship, a.skin, a.weapon, a.weaponLevel, ups);
            String[] row = switch (u) {
                case HULL -> new String[] { "Hull (" + a.ship.title + ")", Math.round(a.hullMax) + "  >  " + Math.round(b.hullMax) };
                case SHIELD -> new String[] { "Shield", Math.round(a.shieldMax) + "  >  " + Math.round(b.shieldMax) };
                case ENGINE -> new String[] { "Speed", Math.round(a.speed) + "  >  " + Math.round(b.speed) };
                case REACTOR -> new String[] { "Fire rate", String.format("x%.2f  >  x%.2f", a.fireRateMul, b.fireRateMul) };
                case MISSILE_POD -> new String[] { "Missiles", missiles(a.missileLevel) + "  >  " + missiles(b.missileLevel) };
                case ABILITY_CORE -> new String[] { "Ability cooldown", String.format("%.1fs  >  %.1fs", a.abilityCooldown, b.abilityCooldown) };
                case BOMB_BAY -> new String[] { "Bombs per mission", a.bombs + "  >  " + b.bombs };
                case MAGNET -> new String[] { "Pickup radius", Math.round(a.magnetRadius) + "  >  " + Math.round(b.magnetRadius) };
                case SALVAGE -> new String[] { "Credit bonus", "+" + Math.round((a.salvageMul - 1) * 100) + "%  >  +" + Math.round((b.salvageMul - 1) * 100) + "%" };
            };
            return List.of(new String[] { "Level", level() + " / " + u.maxLevel }, row);
        }
        String ownedLabel() { return "MAXED"; }
    }

    private static String missiles(int lvl) {
        return switch (lvl) { case 0 -> "None"; case 1 -> "1 / 2.3s"; case 2 -> "2 / 2.3s"; default -> "2 / 1.5s"; };
    }

    private final class SkinItem extends Item {
        final Skin k;
        SkinItem(Skin k) { this.k = k; }
        String title() { return k.title; }
        String description() {
            if (k == Skin.STANDARD) return "The factory colours of each hull.";
            if (k.unlockedBy != null) return "Earned, not sold. Unlock the achievement \"" + k.unlockedBy.title + "\" to claim it.";
            return "A paint scheme for every ship in your fleet. Buy once, equip on any hull from the hangar.";
        }
        String icon() { return "skin"; }
        Color color() { return k.glow(app.profile().ship()); }
        Sprite sprite() { return Assets.ship(app.profile().ship(), k, 64); }
        int price() { return k.price; }
        boolean owned() { return app.profile().owns(k); }
        void buy(Profile p) { p.unlock(k); p.setSkin(p.ship(), k); }
        Achievement unlockedBy() { return k.unlockedBy; }
        String ownedLabel() { return app.profile().skin(app.profile().ship()) == k ? "EQUIPPED" : "OWNED"; }
    }

    // ------------------------------------------------------------------ screen

    public ShopScreen(GameApp app, int tab) {
        super(app, "SHOP", "Spend your credits");
        tabs = new TabBar(400, 104, 135, 42, new String[] { "SHIPS", "WEAPONS", "SYSTEMS", "SKINS" }, new String[] { "hangar", "weapon", "settings", "skin" });
        tabs.set(tab);
        build();
        fx.setQuality(app.settings().quality);
    }

    private void build() {
        ui.clear();
        cards.clear();
        addBackButton();
        List<Item> items = new ArrayList<>();
        switch (tabs.index()) {
            case 0 -> { for (ShipType s : ShipType.values()) items.add(new ShipItem(s)); }
            case 1 -> { for (WeaponType w : WeaponType.values()) items.add(new WeaponItem(w)); }
            case 2 -> { for (Upgrade u : Upgrade.values()) items.add(new UpgradeItem(u)); }
            default -> { for (Skin k : Skin.values()) items.add(new SkinItem(k)); }
        }
        int cols = 3;
        double cw = 248, ch = 146, gx = 8, gy = 8, x0 = 40, y0 = 168;
        if (items.size() > 9) ch = 110;
        for (int i = 0; i < items.size(); i++) {
            Card c = ui.add(new Card(x0 + (i % cols) * (cw + gx), y0 + (i / cols) * (ch + gy), cw, ch, items.get(i)));
            cards.add(c);
        }
        if (!cards.isEmpty()) ui.setFocus(cards.get(0));
    }

    /** Number of items the player could buy right now (shown as a badge on the main menu). */
    public static int affordableCount(Profile p) {
        int n = 0;
        for (ShipType s : ShipType.values()) if (!p.owns(s) && p.level() >= s.levelRequired && p.canAfford(s.price)) n++;
        for (WeaponType w : WeaponType.values()) {
            if (!p.owns(w)) { if (p.level() >= w.levelRequired && p.canAfford(w.price)) n++; }
            else if (p.weaponLevel(w) < WeaponType.MAX_LEVEL && p.canAfford(w.upgradeCost(p.weaponLevel(w)))) n++;
        }
        for (Upgrade u : Upgrade.values()) if (p.upgrade(u) < u.maxLevel && p.canAfford(u.cost(p.upgrade(u)))) n++;
        return n;
    }

    private void flashMessage(String m, Color c) {
        message = m;
        messageColor = c;
        messageT = 2.6;
    }

    private boolean tryBuy(Card card) {
        Item it = card.item;
        Profile p = app.profile();
        if (it instanceof SkinItem s && it.owned()) {
            p.setSkin(p.ship(), s.k);
            p.save();
            flashMessage(s.k.title + " applied to " + p.ship().title, Theme.CYAN);
            return true;
        }
        if (it instanceof ShipItem s && it.owned()) {
            p.setShip(s.s);
            p.save();
            flashMessage(s.s.title + " is now your active ship", Theme.CYAN);
            return true;
        }
        if (it instanceof WeaponItem w && it.complete()) {
            p.setWeapon(w.w);
            p.save();
            flashMessage(w.w.title + " equipped", Theme.CYAN);
            return true;
        }
        if (it.complete()) { card.shake = 1; flashMessage("Already maxed out", Theme.TEXT_2); return false; }
        if (it.unlockedBy() != null) { card.shake = 1; flashMessage("Unlocked by the achievement \"" + it.unlockedBy().title + "\"", Theme.VIOLET); return false; }
        if (p.level() < it.levelRequired()) { card.shake = 1; flashMessage("Requires pilot level " + it.levelRequired(), Theme.RED); return false; }
        if (!p.canAfford(it.price())) {
            card.shake = 1;
            flashMessage("You need " + String.format("%,d", it.price() - p.credits()) + " more credits", Theme.RED);
            return false;
        }
        String detail = it.level() > 0 ? "Upgrade to level " + (it.level() + 1) + " of " + it.maxLevel() + "." : it.description();
        if (detail.length() > 140) detail = detail.substring(0, 137) + "...";
        int price = it.price();
        app.screens().push(Dialog.purchase(app, it.title(), detail, price, () -> {
            if (!p.spend(price)) return;
            it.buy(p);
            p.save();
            SoundManager.play(Sfx.UI_PURCHASE);
            fx.sparkle(card.cx(), card.cy(), Theme.AMBER, 50);
            fx.shockwave(card.cx(), card.cy(), 140, Theme.AMBER, 0.5);
            flashMessage("Purchased " + it.title(), Theme.GREEN);
            Progress.check(app);
        }));
        return true;
    }

    @Override
    protected void tick(double dt, boolean handled) {
        fx.update(dt);
        messageT = Math.max(0, messageT - dt);
        if (tabs.update(dt, app.input(), focused)) build();
    }

    @Override protected String[] footerHints() {
        return new String[] { "Q / E", "Category", "ENTER", "Buy / Equip", "ESC", "Back" };
    }

    @Override
    protected void draw(Graphics2D g) {
        tabs.render(g);
        Widget f = ui.focus();
        Item it = f instanceof Card c ? c.item : (cards.isEmpty() ? null : cards.get(0).item);
        double px = 820, py = 168, pw = 424, ph = 466;
        Draw.panel(g, px, py, pw, ph, it != null ? it.color() : Theme.CYAN);
        if (it != null) {
            Profile p = app.profile();
            double cx = px + pw / 2;
            softSpot(g, cx, py + 100, 120, it.color(), 0.25);
            Sprite sp = it instanceof ShipItem s ? Assets.ship(s.s, p.skin(s.s), 140)
                : it instanceof SkinItem k ? Assets.ship(p.ship(), k.k, 140) : null;
            if (sp != null) sp.draw(g, sp.frames[0], cx, py + 100 + Math.sin(time * 1.5) * 5, 0, 1);
            else {
                g.setColor(Theme.a(it.color(), 0.14));
                g.fillOval((int) cx - 56, (int) py + 44, 112, 112);
                Assets.drawIcon(g, it.icon(), cx - 32, py + 68, 64, it.color());
            }
            Draw.text(g, it.title().toUpperCase(), Theme.display(24), Theme.TEXT, px + 26, py + 208, Draw.LEFT);
            java.util.List<String> lines = Draw.wrap(g, it.description(), Theme.medium(15), pw - 52);
            var effects = it.effects(p);
            double ty = py + 232;
            // the stats rows are anchored to the bottom; keep the description clear of the first one
            double statsTop = py + ph - 80 - effects.size() * 22;
            int maxLines = Math.max(1, (int) ((statsTop - 24 - ty) / 19) + 1);
            for (int i = 0; i < Math.min(maxLines, lines.size()); i++) {
                String l = lines.get(i);
                if (i == maxLines - 1 && lines.size() > maxLines) l = l + "...";
                Draw.text(g, l, Theme.medium(15), Theme.TEXT_2, px + 26, ty, Draw.LEFT);
                ty += 19;
            }
            ty = py + ph - 80 - effects.size() * 22;
            for (String[] row : effects) {
                Draw.text(g, row[0], Theme.semi(16), Theme.TEXT_3, px + 26, ty, Draw.LEFT);
                Draw.text(g, row[1], Theme.bold(16), Theme.TEXT, px + pw - 26, ty, Draw.RIGHT);
                ty += 22;
            }
            // price / status footer
            double fy = py + ph - 46;
            Draw.divider(g, px + 20, fy - 26, pw - 40, Theme.PANEL_EDGE);
            if (it.complete() && !(it instanceof ShipItem) && !(it instanceof SkinItem)) {
                Draw.tag(g, it.ownedLabel(), px + 26, fy, Theme.CYAN, 14, true);
            } else if (it.owned() && (it instanceof ShipItem || it instanceof SkinItem)) {
                Draw.tag(g, it.ownedLabel(), px + 26, fy, Theme.CYAN, 14, true);
                Draw.text(g, "ENTER to equip", Theme.semi(15), Theme.TEXT_3, px + pw - 26, fy + 5, Draw.RIGHT);
            } else if (it.unlockedBy() != null) {
                Draw.tag(g, "ACHIEVEMENT REWARD", px + 26, fy, Theme.VIOLET, 13, false);
            } else {
                boolean lvlOk = p.level() >= it.levelRequired();
                Draw.credits(g, it.price(), px + 26, fy, 24, Draw.LEFT, p.canAfford(it.price()) && lvlOk ? Theme.AMBER : Theme.RED);
                if (!lvlOk) Draw.text(g, "Pilot level " + it.levelRequired() + " required", Theme.bold(15), Theme.RED, px + pw - 26, fy + 5, Draw.RIGHT);
                else Draw.text(g, p.canAfford(it.price()) ? "ENTER to buy" : "Not enough credits", Theme.semi(15),
                    p.canAfford(it.price()) ? Theme.TEXT_2 : Theme.RED, px + pw - 26, fy + 5, Draw.RIGHT);
            }
        }
        fx.render(g);
        if (messageT > 0) {
            double a = Math.min(1, messageT * 2);
            double mw = Draw.width(g, message, Theme.bold(18)) + 40;
            Draw.panel(g, (W - mw) / 2, H - 104, mw, 40, messageColor, a);
            Draw.textMid(g, message, Theme.bold(18), Theme.a(messageColor, a), W / 2.0, H - 84, Draw.CENTER);
        }
    }

    // ------------------------------------------------------------------ card widget

    private final class Card extends Widget {
        final Item item;
        double shake;

        Card(double x, double y, double w, double h, Item item) {
            super(x, y, w, h);
            this.item = item;
        }

        @Override public boolean focusable() { return true; }

        @Override public boolean activate() { return tryBuy(this); }

        @Override public void animate(double dt) {
            super.animate(dt);
            shake = Math.max(0, shake - dt * 3);
        }

        @Override public void render(Graphics2D g) {
            Profile p = app.profile();
            double ox = Math.sin(shake * 40) * 6 * shake;
            double x = this.x + ox, y = this.y - hoverAnim * 3;
            boolean affordable = !item.complete() && item.unlockedBy() == null && p.level() >= item.levelRequired() && p.canAfford(item.price());
            Color accent = focused ? item.color() : (affordable ? Theme.AMBER : null);
            Draw.panel(g, x, y, w, h, accent, 0.75 + 0.25 * hoverAnim);
            if (hoverAnim > 0.01) {
                g.setColor(Theme.a(item.color(), 0.07 * hoverAnim));
                g.fill(Draw.chamfer(x, y, w, h, 14));
            }
            boolean small = h < 130;
            Sprite sp = item.sprite();
            double iconBox = small ? 52 : 70;
            if (sp != null) sp.drawFit(g, x + 14, y + 14, iconBox, iconBox, 0);
            else {
                g.setColor(Theme.a(item.color(), 0.13));
                g.fillOval((int) (x + 14), (int) (y + 14), (int) iconBox, (int) iconBox);
                int is = (int) (iconBox * 0.5);
                Assets.drawIcon(g, item.icon(), x + 14 + (iconBox - is) / 2, y + 14 + (iconBox - is) / 2, is, item.color());
            }
            double tx = x + iconBox + 26;
            Draw.text(g, item.title().toUpperCase(), Theme.bold(small ? 16 : 18), Theme.TEXT, tx, y + 34, Draw.LEFT);
            if (item.maxLevel() > 0) Draw.pips(g, tx, y + 46, item.maxLevel(), Math.max(0, item.level()), 7, item.color());
            double sy = y + h - 24;
            if (item.complete() || (item.owned() && (item instanceof ShipItem || item instanceof SkinItem))) {
                Draw.tag(g, item.ownedLabel(), x + 14, sy, Theme.CYAN, 12, false);
            } else if (item.unlockedBy() != null) {
                Draw.tag(g, "ACHIEVEMENT", x + 14, sy, Theme.VIOLET, 12, false);
            } else if (p.level() < item.levelRequired()) {
                Assets.drawIcon(g, "lock", x + 14, sy - 9, 18, Theme.RED);
                Draw.textMid(g, "Level " + item.levelRequired(), Theme.bold(15), Theme.RED, x + 38, sy, Draw.LEFT);
                Draw.credits(g, item.price(), x + w - 14, sy, 15, Draw.RIGHT, Theme.TEXT_3);
            } else {
                Draw.credits(g, item.price(), x + 14, sy, 17, Draw.LEFT, affordable ? Theme.AMBER : Theme.TEXT_3);
                if (item.level() > 0 && item.maxLevel() > 0) Draw.text(g, "UPGRADE", Theme.bold(12), Theme.TEXT_3, x + w - 14, sy + 4, Draw.RIGHT);
            }
        }
    }
}
