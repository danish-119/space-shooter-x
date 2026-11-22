package com.spaceshooterx.screens;

import com.spaceshooterx.audio.Sfx;
import com.spaceshooterx.audio.SoundManager;
import com.spaceshooterx.data.Achievement;
import com.spaceshooterx.engine.GameApp;
import com.spaceshooterx.gfx.Theme;

import java.util.List;

/** Shared bookkeeping after anything that can complete achievements. */
public final class Progress {
    private Progress() { }

    /** Grants newly completed achievements, queues a toast for each and saves. */
    public static List<Achievement> check(GameApp app) {
        List<Achievement> fresh = app.profile().checkAchievements();
        for (Achievement a : fresh) {
            app.screens().toast("ACHIEVEMENT UNLOCKED  +" + String.format("%,d", a.reward) + " CR", a.title, a.icon, Theme.AMBER);
        }
        if (!fresh.isEmpty()) SoundManager.play(Sfx.ACHIEVEMENT);
        app.profile().save();
        return fresh;
    }
}
