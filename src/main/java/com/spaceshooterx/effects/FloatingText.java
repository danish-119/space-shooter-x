package com.spaceshooterx.effects;

import com.spaceshooterx.engine.Ease;
import com.spaceshooterx.gfx.Draw;
import com.spaceshooterx.gfx.Theme;

import java.awt.*;

/** Pooled pop-up texts: damage numbers, "+25" credits, "x4" multiplier callouts. */
public final class FloatingText {
    private static final int CAP = 96;
    private final String[] text = new String[CAP];
    private final double[] x = new double[CAP], y = new double[CAP], age = new double[CAP], life = new double[CAP], size = new double[CAP];
    private final Color[] color = new Color[CAP];
    private int count;

    public void add(String s, double px, double py, Color c, double sz, double lifeS) {
        int i;
        if (count < CAP) i = count++;
        else {
            // replace the oldest
            i = 0;
            for (int k = 1; k < CAP; k++) if (age[k] / life[k] > age[i] / life[i]) i = k;
        }
        text[i] = s; x[i] = px; y[i] = py; age[i] = 0; life[i] = lifeS; size[i] = sz; color[i] = c;
    }

    public void update(double dt) {
        for (int i = 0; i < count; ) {
            age[i] += dt;
            y[i] -= dt * 38 * (1 - age[i] / life[i]);
            if (age[i] >= life[i]) {
                int last = --count;
                text[i] = text[last]; x[i] = x[last]; y[i] = y[last]; age[i] = age[last]; life[i] = life[last];
                size[i] = size[last]; color[i] = color[last];
                continue;
            }
            i++;
        }
    }

    public void render(Graphics2D g) {
        for (int i = 0; i < count; i++) {
            double t = age[i] / life[i];
            double pop = t < 0.15 ? Ease.outBack(t / 0.15) : 1;
            double a = t > 0.7 ? 1 - (t - 0.7) / 0.3 : 1;
            float sz = (float) Math.max(6, size[i] * (0.6 + 0.4 * pop));
            Font f = Theme.bold(Math.round(sz));
            Draw.text(g, text[i], f, Theme.a(Color.BLACK, 0.6 * a), x[i] + 1.5, y[i] + 1.5, Draw.CENTER);
            Draw.text(g, text[i], f, Theme.a(color[i], a), x[i], y[i], Draw.CENTER);
        }
    }

    public void clear() { count = 0; }
}
