package com.spaceshooterx.data;

import java.util.ArrayList;
import java.util.List;

/**
 * One campaign stage. Stages are identified by a global index 0..19 (sector * 4 + stage).
 * The wave script itself is generated deterministically by {@code game.WaveDirector} from this definition.
 */
public final class StageDef {
    public static final int COUNT = Sector.values().length * Sector.STAGES;

    public final int index;
    public final Sector sector;
    public final int stageInSector;
    public final String name;
    public final boolean boss;
    public final int waves;
    public final Objective objective;
    public final int objectiveValue;

    private StageDef(int index) {
        this.index = index;
        this.sector = Sector.values()[index / Sector.STAGES];
        this.stageInSector = index % Sector.STAGES;
        this.name = sector.stageNames[stageInSector];
        this.boss = stageInSector == Sector.STAGES - 1;
        this.waves = boss ? 4 : 10 + stageInSector * 2 + sector.ordinal();
        Objective o;
        int v;
        if (boss) {
            o = Objective.BOSS_TIME;
            v = 100 + sector.ordinal() * 15;
        } else {
            int pick = (index * 7 + 3) % 6;
            boolean asteroids = sector.hazards.contains(Hazard.ASTEROIDS);
            switch (pick) {
                case 0 -> { o = Objective.KILL_PERCENT; v = 85; }
                case 1 -> { o = Objective.COMBO_CHAIN; v = 25 + sector.ordinal() * 5; }
                case 2 -> { o = Objective.COLLECT_CREDITS; v = 350 + index * 40; }
                case 3 -> { o = asteroids ? Objective.ASTEROIDS : Objective.HULL_ABOVE; v = asteroids ? 12 + index : 70; }
                case 4 -> { o = Objective.NO_BOMBS; v = 0; }
                default -> { o = Objective.NO_HULL_DAMAGE; v = 0; }
            }
        }
        this.objective = o;
        this.objectiveValue = v;
    }

    private static final List<StageDef> ALL = new ArrayList<>();
    static {
        for (int i = 0; i < COUNT; i++) ALL.add(new StageDef(i));
    }

    public static StageDef get(int index) { return ALL.get(Math.max(0, Math.min(COUNT - 1, index))); }

    public static List<StageDef> all() { return ALL; }

    public String code() { return (sector.ordinal() + 1) + "-" + (stageInSector + 1); }

    public String objectiveText() { return objective.describe(objectiveValue); }

    /** Base credits for clearing the stage (before difficulty and salvage modifiers). */
    public int clearReward() { return 250 + index * 110 + (boss ? 600 : 0); }
}
