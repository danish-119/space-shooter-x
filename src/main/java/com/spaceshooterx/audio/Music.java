package com.spaceshooterx.audio;

/** Music tracks. Loops play forever; stings play once. All are composed in {@link MusicComposer}. */
public enum Music {
    MENU(true, 0.85),
    BATTLE_A(true, 0.75),
    BATTLE_B(true, 0.75),
    BOSS(true, 0.8),
    VICTORY(false, 0.8),
    DEFEAT(false, 0.8);

    public final boolean loop;
    public final double volume;

    Music(boolean loop, double volume) {
        this.loop = loop;
        this.volume = volume;
    }
}
