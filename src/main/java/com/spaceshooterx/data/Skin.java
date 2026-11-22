package com.spaceshooterx.data;

import java.awt.Color;

/**
 * Paint schemes. STANDARD uses each ship's factory colours; the others recolour any hull.
 * Some are bought, two are earned through achievements.
 */
public enum Skin {
    STANDARD("Factory", 0, null, null, null, null, null, null),
    CRIMSON("Crimson Fang", 3600, null, "#ffd6dc", "#c0283e", "#3a0812", "#ffc247", "#ff4a4a"),
    ARCTIC("Arctic Ghost", 3600, null, "#ffffff", "#c8dcf0", "#5a7090", "#3ef2ff", "#9ff8ff"),
    TOXIC("Toxic Venom", 4800, null, "#e8ffd6", "#5ab83a", "#173a10", "#d6ff3a", "#7aff4a"),
    AUREATE("Aureate", 12000, null, "#fff6c8", "#e0a82a", "#5a3a06", "#ffffff", "#ffd06a"),
    SYNTHWAVE("Synthwave", 8400, null, "#ffd6f6", "#7a3ad0", "#1a0a3a", "#3ef2ff", "#ff3d8b"),
    VOID("Void Walker", 0, Achievement.OMEGA_DOWN, "#b0a0d0", "#2a2040", "#08060e", "#b06bff", "#7a3aff"),
    PRISM("Prism", 0, Achievement.PERFECTIONIST, "#ffffff", "#9ad0ff", "#3a2a7a", "#ff3d8b", "#3ef2ff");

    public final String title;
    public final int price;
    /** When non-null the skin is unlocked by this achievement instead of being sold. */
    public final Achievement unlockedBy;
    private final Color light, mid, dark, accent, glow;

    Skin(String title, int price, Achievement unlockedBy, String light, String mid, String dark, String accent, String glow) {
        this.title = title;
        this.price = price;
        this.unlockedBy = unlockedBy;
        this.light = light == null ? null : Color.decode(light);
        this.mid = mid == null ? null : Color.decode(mid);
        this.dark = dark == null ? null : Color.decode(dark);
        this.accent = accent == null ? null : Color.decode(accent);
        this.glow = glow == null ? null : Color.decode(glow);
    }

    public Color light(ShipType s) { return light != null ? light : s.hullLight; }
    public Color mid(ShipType s) { return mid != null ? mid : s.hullMid; }
    public Color dark(ShipType s) { return dark != null ? dark : s.hullDark; }
    public Color accent(ShipType s) { return accent != null ? accent : s.accent; }
    public Color glow(ShipType s) { return glow != null ? glow : s.glow; }

    public static Skin byId(String id) {
        for (Skin s : values()) if (s.name().equalsIgnoreCase(id)) return s;
        return STANDARD;
    }
}
