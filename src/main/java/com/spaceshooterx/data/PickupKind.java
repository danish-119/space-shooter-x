package com.spaceshooterx.data;

/** Things that drop from destroyed enemies. */
public enum PickupKind {
    POWER("power", "Weapon Power", 40),
    RAPID("rapid", "Rapid Fire", 40),
    SHIELD("shield", "Shield Cell", 40),
    REPAIR("repair", "Hull Repair", 40),
    MAGNET("magnet", "Tractor Surge", 40),
    BOMB("bomb", "Nova Bomb", 40),
    CREDIT("credit", "Credits", 20);

    public final String svg;
    public final String title;
    public final int size;

    PickupKind(String svg, String title, int size) {
        this.svg = svg;
        this.title = title;
        this.size = size;
    }
}
