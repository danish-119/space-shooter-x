package com.spaceshooterx.game;

import com.spaceshooterx.audio.Music;
import com.spaceshooterx.audio.Sfx;
import com.spaceshooterx.audio.SoundManager;
import com.spaceshooterx.core.Difficulty;
import com.spaceshooterx.core.GameConfig;
import com.spaceshooterx.data.*;
import com.spaceshooterx.effects.FloatingText;
import com.spaceshooterx.effects.ParticleSystem;
import com.spaceshooterx.effects.ScreenFx;
import com.spaceshooterx.engine.Input;
import com.spaceshooterx.entities.*;
import com.spaceshooterx.entities.Hazards.*;
import com.spaceshooterx.gfx.BulletArt;
import com.spaceshooterx.gfx.Theme;
import com.spaceshooterx.save.Settings;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * One mission in progress: every actor, the rules that connect them (collisions, damage, scoring, loot)
 * and the mission state machine (intro, combat, boss, clear, defeat). Rendering-agnostic except for
 * {@link #render}, which the play screen calls inside its camera transform.
 */
public final class World {
    public enum Mode { CAMPAIGN, SURVIVAL }
    public enum State { INTRO, PLAYING, BOSS_WARNING, BOSS, BOSS_DOWN, OUTRO, DEAD, FINISHED }

    public static final int W = GameConfig.WIDTH, H = GameConfig.HEIGHT;

    public final Mode mode;
    public final StageDef stage;
    public final Settings settings;
    public final Difficulty difficulty;
    public final Loadout loadout;
    public final Player player;

    public final List<Enemy> enemies = new ArrayList<>();
    public Boss boss;
    public final BulletPool playerShots = new BulletPool(700);
    public final BulletPool enemyShots = new BulletPool(1100);
    public final List<Pickup> pickups = new ArrayList<>();
    public final List<Asteroid> asteroids = new ArrayList<>();
    public final List<Mine> mines = new ArrayList<>();
    public final List<IonStrike> strikes = new ArrayList<>();
    public final List<GravityWell> wells = new ArrayList<>();
    public final List<Beam> beams = new ArrayList<>();
    public final List<Blast> blasts = new ArrayList<>();
    public final ParticleSystem particles = new ParticleSystem(2400);
    public final FloatingText texts = new FloatingText();
    public final ScreenFx fx = new ScreenFx();
    public final RunStats stats = new RunStats();
    public final List<BossKind> bossesDefeated = new ArrayList<>();
    public final WaveDirector director;
    public final Random rnd = new Random();

    public State state = State.INTRO;
    public double stateTime;
    public double time;
    private double chrono;
    public int chain;
    public double chainTimer;
    public int multiplier = 1;
    private int pity;
    private double hitSoundCooldown;
    private Sector sector;
    private int survivalWave;
    private BossKind pendingBoss;
    private boolean victory;

    /** Big centred announcements drawn by the HUD. */
    public record Banner(String title, String sub, Color color, double start) { }
    public final List<Banner> banners = new ArrayList<>();
    /** Set when the backdrop should change (Survival moves through sectors). */
    public boolean sectorChanged;

    private final List<Enemy> spawnBuffer = new ArrayList<>();
    /** Fragments from split asteroids; added after the collision pass so lists are never modified mid-iteration. */
    private final List<Asteroid> fragments = new ArrayList<>();

    public World(Mode mode, StageDef stage, Loadout loadout, Settings settings) {
        this.mode = mode;
        this.stage = stage;
        this.settings = settings;
        this.difficulty = settings.difficulty;
        this.loadout = loadout;
        this.sector = stage != null ? stage.sector : Sector.KEPLER;
        this.player = new Player(loadout);
        player.y = H + 80;
        player.controlsEnabled = false;
        fx.setSettings(settings);
        particles.setQuality(settings.quality);
        particles.prewarm(new Color(255, 140, 60), new Color(255, 80, 60), Color.WHITE, Theme.CYAN, Theme.AMBER, Theme.MAGENTA, Theme.BLUE);
        BulletArt.build(WeaponType.PULSE.color, WeaponType.SCATTER.color, WeaponType.PLASMA.color, WeaponType.SEEKER.color);
        director = new WaveDirector(this);
    }

    // ------------------------------------------------------------------ scaling helpers

    public int sectorIndex() { return sector.ordinal(); }

    public Sector currentSector() { return sector; }

    public double hpScale() {
        if (mode == Mode.SURVIVAL) return difficulty.enemyHealth * (1 + survivalWave * 0.075);
        return difficulty.enemyHealth * (1 + 0.32 * sector.ordinal() + 0.06 * stage.stageInSector);
    }

    public double dmgScale() {
        if (mode == Mode.SURVIVAL) return difficulty.enemyDamage * (1 + survivalWave * 0.025);
        return difficulty.enemyDamage * (1 + 0.1 * sector.ordinal());
    }

    /** Converts a base fire interval to this mission's difficulty. */
    public double fireInterval(double base) {
        double ramp = mode == Mode.SURVIVAL ? 1 + Math.min(0.8, survivalWave * 0.02) : 1 + 0.07 * sector.ordinal();
        return base / (difficulty.enemyFireRate * ramp);
    }

    public double rewardMul() { return difficulty.rewards; }

    public boolean victory() { return victory; }

    public boolean bossActive() { return boss != null || state == State.BOSS_WARNING; }

    public boolean hasTargets() { return !enemies.isEmpty() || (boss != null && !boss.invulnerable()) || !asteroids.isEmpty(); }

    public int hostilesAlive() { return enemies.size(); }

    // ------------------------------------------------------------------ main update

    public void update(double dt, Input in) {
        double scale = fx.update(dt);
        double sdt = dt * scale;
        time += sdt;
        stateTime += dt;
        hitSoundCooldown -= dt;
        chrono = Math.max(0, chrono - sdt);
        double es = chrono > 0 ? 0.35 : 1;

        updateState(dt);
        player.update(sdt, this, in);
        if (state == State.PLAYING || state == State.BOSS || state == State.BOSS_WARNING) director.update(sdt);

        // enemies (wardens protect neighbours)
        for (Enemy e : enemies) e.warded = false;
        for (Enemy e : enemies) {
            if (e.kind != EnemyKind.WARDEN || e.isEntering()) continue;
            for (Enemy o : enemies) {
                if (o != e && Math.hypot(o.x - e.x, o.y - e.y) < Enemy.WARD_RANGE) o.warded = true;
            }
        }
        for (int i = 0; i < enemies.size(); i++) enemies.get(i).update(sdt * es, this);
        if (!spawnBuffer.isEmpty()) {
            enemies.addAll(spawnBuffer);
            spawnBuffer.clear();
        }
        if (boss != null) {
            boss.update(sdt * es, this);
            if (state == State.BOSS) stats.bossTime += sdt;
            if (!boss.alive) onBossDestroyed();
        }
        for (int i = beams.size() - 1; i >= 0; i--) {
            Beam b = beams.get(i);
            b.update(sdt * es);
            if (b.done) beams.remove(i);
        }
        for (int i = strikes.size() - 1; i >= 0; i--) {
            IonStrike s = strikes.get(i);
            boolean before = s.active();
            s.update(sdt * es);
            if (!before && s.active()) {
                SoundManager.playAt(Sfx.LIGHTNING, s.x);
                fx.shake(0.15);
            }
            if (s.done) strikes.remove(i);
        }
        for (int i = wells.size() - 1; i >= 0; i--) {
            GravityWell gw = wells.get(i);
            gw.update(sdt);
            gravity(gw.x, gw.y, gw.strength * gw.fade(), sdt);
            if (player.alive && Math.hypot(player.x - gw.x, player.y - gw.y) < GravityWell.CORE) hurtPlayer(10 * dmgScale());
            if (gw.life <= 0) wells.remove(i);
        }
        for (Mine m : mines) m.update(sdt * es);
        for (Asteroid a : asteroids) a.update(sdt * es);
        double mr = player.magnetRadius();
        for (Pickup p : pickups) p.update(sdt, player.x, player.y, mr, player.alive);
        steerHoming(sdt);
        playerShots.update(sdt, 1);
        enemyShots.update(sdt, es);

        collide();
        if (!fragments.isEmpty()) {
            asteroids.addAll(fragments);
            fragments.clear();
        }

        // cleanup
        for (int i = enemies.size() - 1; i >= 0; i--) {
            Enemy e = enemies.get(i);
            if (!e.alive) {
                if (e.escaped) stats.escaped++;
                if (e.beam() != null) e.beam().done = true;
                enemies.remove(i);
            }
        }
        asteroids.removeIf(a -> !a.alive);
        mines.removeIf(m -> !m.alive);
        pickups.removeIf(p -> !p.alive);
        for (int i = blasts.size() - 1; i >= 0; i--) {
            Blast b = blasts.get(i);
            b.t += sdt;
            if (b.done()) blasts.remove(i);
        }
        particles.update(sdt);
        texts.update(sdt);

        // combo decay
        if (chain > 0) {
            chainTimer -= sdt;
            if (chainTimer <= 0) resetChain();
        }
        stats.time += sdt;
        banners.removeIf(b -> time - b.start > 3.2);
    }

    private void updateState(double dt) {
        switch (state) {
            case INTRO -> {
                player.y += (H - 120 - player.y) * Math.min(1, dt * 2.6);
                if (stateTime > 2.0) {
                    player.controlsEnabled = true;
                    setState(State.PLAYING);
                }
            }
            case PLAYING -> {
                if (mode == Mode.CAMPAIGN && director.finished()) {
                    if (stage.boss) startBossWarning(stage.sector.boss);
                    else stageCleared();
                }
            }
            case BOSS_WARNING -> {
                if (stateTime > 2.8) {
                    boss = new Boss(pendingBoss, difficulty.enemyHealth * (mode == Mode.SURVIVAL ? 0.45 + survivalWave * 0.03 : 1));
                    setState(State.BOSS);
                    SoundManager.music(Music.BOSS);
                }
            }
            case BOSS_DOWN -> {
                if (stateTime > 3.2) {
                    if (mode == Mode.CAMPAIGN) stageCleared();
                    else {
                        setState(State.PLAYING);
                        SoundManager.music(Music.BATTLE_B);
                    }
                }
            }
            case OUTRO -> {
                player.controlsEnabled = false;
                player.y -= (180 + stateTime * 900) * dt;
                if (stateTime > 2.6) setState(State.FINISHED);
            }
            case DEAD -> {
                if (stateTime > 3.0) setState(State.FINISHED);
            }
            default -> { }
        }
    }

    private void setState(State s) {
        state = s;
        stateTime = 0;
    }

    public boolean finished() { return state == State.FINISHED; }

    public boolean outro() { return state == State.OUTRO; }

    private void stageCleared() {
        victory = true;
        setState(State.OUTRO);
        enemyShots.clear();
        player.invuln = 99;
        // sweep remaining loot to the player
        for (Pickup p : pickups) p.magnet = true;
        banner("STAGE CLEAR", stage.code() + "  " + stage.name.toUpperCase(), Theme.CYAN);
        SoundManager.play(Sfx.WARP);
        SoundManager.music(Music.VICTORY);
    }

    public void startBossWarning(BossKind kind) {
        pendingBoss = kind;
        setState(State.BOSS_WARNING);
        SoundManager.play(Sfx.WARNING);
        SoundManager.music(null);
    }

    private void onBossDestroyed() {
        BossKind k = boss.kind;
        double bx = boss.x, by = boss.y;
        stats.bossKilled = true;
        bossesDefeated.add(k);
        boss = null;
        enemyShots.clear();
        beams.clear();
        explode(bx, by, 8, true);
        particles.shockwave(bx, by, 700, Theme.AMBER, 1.2);
        blasts.add(new Blast(bx, by, 220, 0.8));
        setState(State.BOSS_DOWN);
        banner(k.title.toUpperCase() + " DESTROYED", "+" + String.format("%,d", (long) (k.score * multiplier * rewardMul())), Theme.AMBER);
    }

    // ------------------------------------------------------------------ spawning API (used by director, enemies, bosses)

    public void addEnemy(Enemy e) {
        spawnBuffer.add(e);
        stats.spawned++;
    }

    public void launchScout(double x, double y, double vx, double vy) {
        if (enemies.size() + spawnBuffer.size() > 40) return;
        Enemy e = new Enemy(EnemyKind.SCOUT, hpScale() * 0.7, Enemy.Entry.LAUNCH).launch(x, y, vx, vy);
        spawnBuffer.add(e);
        stats.spawned++;
    }

    public Bullet fireEnemy(double x, double y, double angle, double speed, int style, double damage) {
        Bullet b = enemyShots.obtain();
        if (b == null) return null;
        b.x = x; b.y = y;
        b.vx = Math.cos(angle) * speed;
        b.vy = Math.sin(angle) * speed;
        b.speed = speed;
        b.style = style;
        b.damage = damage * dmgScale();
        b.radius = style == BulletArt.ORB_BIG ? 11 : (style == BulletArt.NEEDLE ? 4 : 6);
        b.life = 12;
        return b;
    }

    public Bullet fireEnemyAimed(double x, double y, double speed, int style, double damage, double angleOffset) {
        return fireEnemy(x, y, angleToPlayer(x, y) + angleOffset, speed, style, damage);
    }

    public double angleToPlayer(double x, double y) { return Math.atan2(player.y - y, player.x - x); }

    public void firePlayer(double x, double y, double vx, double vy, double dmg, double radius, int style, int pierce, boolean homing) {
        Bullet b = playerShots.obtain();
        if (b == null) return;
        b.x = x; b.y = y; b.vx = vx; b.vy = vy;
        b.speed = Math.hypot(vx, vy);
        b.damage = dmg;
        b.radius = radius;
        b.style = style;
        b.pierce = pierce;
        b.homing = homing;
        b.turnRate = homing ? (style == BulletArt.MISSILE ? 5 : 7) : 0;
        b.life = 3;
        stats.shots++;
        if (style != BulletArt.MISSILE && rnd.nextDouble() < 0.6) {
            Color mc = style == BulletArt.PLASMA ? WeaponType.PLASMA.color : (style == BulletArt.SCATTER ? WeaponType.SCATTER.color
                : (style == BulletArt.SEEKER ? WeaponType.SEEKER.color : WeaponType.PULSE.color));
            particles.spawn(ParticleSystem.GLOW, x, y + 4, vx * 0.05, vy * 0.05, 0.08, 7, 14, 0, mc);
        }
    }

    public void addMine(double x, double y, double vx, double vy) {
        if (mines.size() < 30) mines.add(new Mine(x, y, vx, vy));
    }

    public Beam addBeam(double x, double y, double angle, double width, double charge, double fire, double damage, Color c) {
        Beam b = new Beam(x, y, width, charge, fire, damage * dmgScale(), c);
        b.angle = angle;
        beams.add(b);
        return b;
    }

    public void addStrike(double x, double width) {
        if (strikes.size() < 8) {
            strikes.add(new IonStrike(Math.max(40, Math.min(W - 40, x)), width));
            SoundManager.playAt(Sfx.STRIKE_WARN, x);
        }
    }

    public void addWell(double x, double y, double vx, double vy, double life, double strength) {
        wells.add(new GravityWell(x, y, vx, vy, life, strength));
    }

    public void spawnAsteroid(int size) {
        double x = 60 + rnd.nextDouble() * (W - 120);
        double vx = (rnd.nextDouble() - 0.5) * 80, vy = 70 + rnd.nextDouble() * 70;
        asteroids.add(new Asteroid(x, -70, vx, vy, size, rnd.nextInt(3), hpScale() * 0.8));
    }

    /** Pulls the player toward (x, y). Negative strength pushes. */
    public void gravity(double x, double y, double strength, double dt) {
        if (!player.alive || player.dash > 0) return;
        double dx = x - player.x, dy = y - player.y;
        double d = Math.max(30, Math.hypot(dx, dy));
        double f = strength * Math.min(1.4, 260 / d);
        player.x = Math.max(28, Math.min(W - 28, player.x + dx / d * f * dt));
        player.y = Math.max(40, Math.min(H - 34, player.y + dy / d * f * dt));
    }

    public void setSurvivalSector(Sector s, int wave) {
        survivalWave = wave;
        if (s != sector) {
            sector = s;
            sectorChanged = true;
        }
    }

    // ------------------------------------------------------------------ banners and effects

    public void banner(String title, Color c) { banner(title, null, c); }

    public void banner(String title, String sub, Color c) {
        banners.add(new Banner(title, sub, c, time));
    }

    public void explode(double x, double y, double power, boolean sound) {
        Color c1 = new Color(255, 150, 60), c2 = new Color(255, 80, 60);
        particles.explosion(x, y, power, c1, c2);
        blasts.add(new Blast(x, y, power >= 3 ? 220 : 110, 0.5 + Math.min(0.3, power * 0.05)));
        if (sound) {
            Sfx s = power >= 5 ? Sfx.EXPLODE_L : (power >= 2 ? Sfx.EXPLODE_M : Sfx.EXPLODE_S);
            SoundManager.playVaried(s, x, 0.08);
        }
        fx.shake(Math.min(0.6, 0.06 * power));
    }

    public void startChrono(double seconds) { chrono = seconds; }

    public boolean chronoActive() { return chrono > 0; }

    public void emp(double stun) {
        for (int i = 0; i < enemyShots.count(); i++) {
            Bullet b = enemyShots.get(i);
            particles.spawn(ParticleSystem.GLOW, b.x, b.y, 0, 0, 0.35, 6, 1, 0, Theme.BLUE);
        }
        enemyShots.clear();
        for (Enemy e : enemies) e.stun = stun;
        for (Beam b : beams) b.done = true;
        strikes.clear();
        fx.flash(new Color(120, 200, 255), 0.25);
    }

    /** Nova bomb: clears projectiles into score, damages everything on screen. */
    public void bomb(double x, double y) {
        int n = enemyShots.count();
        for (int i = 0; i < n; i++) {
            Bullet b = enemyShots.get(i);
            particles.spawn(ParticleSystem.GLOW, b.x, b.y, 0, -40, 0.5, 7, 1, 0, Theme.AMBER);
        }
        addScore(n * 10L);
        enemyShots.clear();
        for (Beam b : beams) b.done = true;
        areaDamage(x, y, 2000, 650, false);
        particles.shockwave(x, y, 900, Theme.AMBER, 0.9);
        particles.shockwave(x, y, 500, Color.WHITE, 0.6);
        fx.flash(new Color(255, 230, 180), 0.55);
        fx.shake(0.8);
        fx.hitStop(0.08);
        SoundManager.play(Sfx.BOMB);
        banner("NOVA BOMB", Theme.AMBER);
    }

    /** Damages everything within {@code radius}. */
    public void areaDamage(double x, double y, double radius, double damage, boolean falloff) {
        for (Enemy e : enemies) {
            double d = Math.hypot(e.x - x, e.y - y);
            if (d < radius + e.radius) damageEnemy(e, falloff ? damage * (1 - 0.5 * d / radius) : damage, e.x, e.y, false);
        }
        if (boss != null && !boss.invulnerable() && Math.hypot(boss.x - x, boss.y - y) < radius + boss.kind.radius) {
            damageBoss(damage * 1.2, boss.x, boss.y);
        }
        if (boss != null) {
            for (Boss.Node n : boss.nodes) {
                if (n.alive && Math.hypot(n.x - x, n.y - y) < radius + Boss.Node.RADIUS) damageNode(n, damage);
            }
        }
        for (Asteroid a : asteroids) if (Math.hypot(a.x - x, a.y - y) < radius + a.radius) damageAsteroid(a, damage);
        for (Mine m : mines) if (Math.hypot(m.x - x, m.y - y) < radius) { m.alive = false; particles.explosion(m.x, m.y, 0.7, Theme.RED, Theme.AMBER); }
    }

    public void bossPhaseChange(Boss b) {
        for (int i = 0; i < enemyShots.count(); i++) {
            Bullet s = enemyShots.get(i);
            particles.spawn(ParticleSystem.GLOW, s.x, s.y, 0, 0, 0.4, 6, 1, 0, Theme.MAGENTA);
        }
        enemyShots.clear();
        particles.shockwave(b.x, b.y, 420, Theme.MAGENTA, 0.8);
        fx.flash(new Color(255, 120, 180), 0.3);
        fx.shake(0.5);
        SoundManager.play(Sfx.EXPLODE_L);
        banner("PHASE " + (b.phase + 1), b.kind.title.toUpperCase() + " IS ENRAGED", Theme.MAGENTA);
    }

    // ------------------------------------------------------------------ homing

    private void steerHoming(double dt) {
        for (int i = 0; i < playerShots.count(); i++) {
            Bullet b = playerShots.get(i);
            if (!b.homing) continue;
            double tx = Double.NaN, ty = 0, best = 650 * 650;
            for (Enemy e : enemies) {
                if (e.isEntering() && e.y < 0) continue;
                double d = (e.x - b.x) * (e.x - b.x) + (e.y - b.y) * (e.y - b.y);
                if (d < best) { best = d; tx = e.x; ty = e.y; }
            }
            if (boss != null && !boss.entering()) {
                if (boss.shielded()) {
                    for (Boss.Node n : boss.nodes) {
                        if (!n.alive) continue;
                        double d = (n.x - b.x) * (n.x - b.x) + (n.y - b.y) * (n.y - b.y);
                        if (d < best) { best = d; tx = n.x; ty = n.y; }
                    }
                } else {
                    double d = (boss.x - b.x) * (boss.x - b.x) + (boss.y - b.y) * (boss.y - b.y);
                    if (d < best * 2.5) { best = d; tx = boss.x; ty = boss.y; }
                }
            }
            if (Double.isNaN(tx)) {
                for (Asteroid a : asteroids) {
                    double d = (a.x - b.x) * (a.x - b.x) + (a.y - b.y) * (a.y - b.y);
                    if (d < best) { best = d; tx = a.x; ty = a.y; }
                }
            }
            double sp = Math.min(b.speed * 1.6, Math.hypot(b.vx, b.vy) + 900 * dt);
            if (!Double.isNaN(tx)) {
                double want = Math.atan2(ty - b.y, tx - b.x);
                double cur = Math.atan2(b.vy, b.vx);
                double diff = Math.atan2(Math.sin(want - cur), Math.cos(want - cur));
                double turn = Math.max(-b.turnRate * dt, Math.min(b.turnRate * dt, diff));
                cur += turn;
                b.vx = Math.cos(cur) * sp;
                b.vy = Math.sin(cur) * sp;
            } else {
                double cur = Math.atan2(b.vy, b.vx);
                b.vx = Math.cos(cur) * sp;
                b.vy = Math.sin(cur) * sp;
            }
            if (b.style == BulletArt.MISSILE && rnd.nextDouble() < 0.5) particles.smokePuff(b.x, b.y);
        }
    }

    // ------------------------------------------------------------------ collisions

    private void collide() {
        // player shots
        for (int i = 0; i < playerShots.count(); i++) {
            Bullet b = playerShots.get(i);
            if (!b.alive) continue;
            for (Enemy e : enemies) {
                if (!e.alive || (e.isEntering() && e.y < -20)) continue;
                double rr = b.radius + e.radius * 0.85;
                if ((e.x - b.x) * (e.x - b.x) + (e.y - b.y) * (e.y - b.y) < rr * rr && !b.alreadyHit(e.id)) {
                    damageEnemy(e, b.damage, b.x, b.y, true);
                    stats.hits++;
                    if (!consume(b, e.id)) break;
                }
            }
            if (!b.alive) continue;
            if (boss != null) {
                for (Boss.Node n : boss.nodes) {
                    if (!n.alive) continue;
                    double rr = b.radius + Boss.Node.RADIUS;
                    if ((n.x - b.x) * (n.x - b.x) + (n.y - b.y) * (n.y - b.y) < rr * rr && !b.alreadyHit(n.id)) {
                        damageNode(n, b.damage);
                        particles.impact(b.x, b.y, Theme.MAGENTA);
                        stats.hits++;
                        if (!consume(b, n.id)) break;
                    }
                }
                // shots always meet the boss: while it cannot be hurt they spark off the armour instead of passing through
                if (b.alive && boss.hits(b.x, b.y, b.radius) && !b.alreadyHit(-1)) {
                    if (boss.invulnerable()) {
                        particles.impact(b.x, b.y, new Color(200, 200, 255));
                        if (hitSoundCooldown <= 0) { SoundManager.playAt(Sfx.HIT_ARMOR, b.x); hitSoundCooldown = 0.08; }
                        b.alive = false;
                    } else {
                        damageBoss(b.damage, b.x, b.y);
                        stats.hits++;
                        consume(b, -1);
                    }
                }
            }
            if (!b.alive) continue;
            for (Asteroid a : asteroids) {
                if (!a.alive) continue;
                double rr = b.radius + a.radius;
                if ((a.x - b.x) * (a.x - b.x) + (a.y - b.y) * (a.y - b.y) < rr * rr && !b.alreadyHit(a.id)) {
                    damageAsteroid(a, b.damage);
                    particles.impact(b.x, b.y, new Color(200, 180, 160));
                    if (!consume(b, a.id)) break;
                }
            }
            if (!b.alive) continue;
            for (Mine m : mines) {
                if (!m.alive) continue;
                double rr = b.radius + Mine.RADIUS;
                if ((m.x - b.x) * (m.x - b.x) + (m.y - b.y) * (m.y - b.y) < rr * rr) {
                    m.hp -= b.damage;
                    b.alive = false;
                    if (m.hp <= 0) {
                        m.alive = false;
                        particles.explosion(m.x, m.y, 0.8, Theme.RED, Theme.AMBER);
                        SoundManager.playAt(Sfx.EXPLODE_S, m.x);
                        addScore(50);
                    }
                    break;
                }
            }
        }

        if (!player.alive) return;
        double px = player.x, py = player.y;

        // enemy shots vs player
        for (int i = 0; i < enemyShots.count(); i++) {
            Bullet b = enemyShots.get(i);
            if (!b.alive) continue;
            double rr = b.radius + Player.HITBOX;
            if ((b.x - px) * (b.x - px) + (b.y - py) * (b.y - py) < rr * rr) {
                if (player.invulnerable()) continue;
                b.alive = false;
                particles.impact(b.x, b.y, new Color(255, 120, 100));
                hurtPlayer(b.damage);
            }
        }
        // ship bodies
        for (Enemy e : enemies) {
            if (!e.alive) continue;
            double rr = e.radius * 0.8 + Player.BODY * 0.6;
            if ((e.x - px) * (e.x - px) + (e.y - py) * (e.y - py) < rr * rr) {
                if (!player.invulnerable()) hurtPlayer(26 * dmgScale());
                damageEnemy(e, e.kind == EnemyKind.DART ? 9999 : 90, e.x, e.y, false);
            }
        }
        if (boss != null && !boss.dying && boss.hits(px, py, Player.BODY * 0.5) && !player.invulnerable()) {
            hurtPlayer(32 * dmgScale());
            player.y = Math.min(H - 34, player.y + 60);
        }
        for (Asteroid a : asteroids) {
            if (!a.alive) continue;
            double rr = a.radius * 0.85 + Player.BODY * 0.55;
            if ((a.x - px) * (a.x - px) + (a.y - py) * (a.y - py) < rr * rr) {
                if (!player.invulnerable()) hurtPlayer(a.contactDamage() * dmgScale());
                damageAsteroid(a, 60);
            }
        }
        // mines: proximity fuse
        for (Mine m : mines) {
            if (!m.alive) continue;
            double d = Math.hypot(m.x - px, m.y - py);
            if (m.trigger < 0 && m.armed() && d < Mine.SENSE) {
                m.trigger = 0;
                SoundManager.playAt(Sfx.MINE_BEEP, m.x);
            }
            if (m.trigger >= Mine.FUSE) {
                m.alive = false;
                particles.explosion(m.x, m.y, 1.4, Theme.RED, Theme.AMBER);
                blasts.add(new Blast(m.x, m.y, 110, 0.5));
                SoundManager.playAt(Sfx.EXPLODE_M, m.x);
                for (int k = 0; k < 10; k++) fireEnemy(m.x, m.y, k * Math.PI / 5, 190, BulletArt.SHRAPNEL, 8);
                if (d < 70 && !player.invulnerable()) hurtPlayer(18 * dmgScale());
            }
        }
        // beams
        for (Beam b : beams) {
            if (b.firing() && b.distanceTo(px, py) < b.width / 2 + Player.HITBOX && !player.invulnerable()) hurtPlayer(b.damagePerSec * 0.32);
        }
        // ion strikes
        for (IonStrike s : strikes) {
            if (s.active() && !s.struck && Math.abs(px - s.x) < s.width / 2 + Player.HITBOX) {
                s.struck = true;
                if (!player.invulnerable()) hurtPlayer(24 * dmgScale());
            }
        }
        // pickups
        for (Pickup p : pickups) {
            if (!p.alive) continue;
            if ((p.x - px) * (p.x - px) + (p.y - py) * (p.y - py) < 34 * 34) collect(p);
        }
    }

    /** Handles piercing: returns true when the bullet survives the hit. */
    private boolean consume(Bullet b, int id) {
        if (b.pierce > 0) {
            b.pierce--;
            b.markHit(id);
            return true;
        }
        b.alive = false;
        return false;
    }

    /** Damages the player through the normal rules (shield, combo reset, death handling). */
    public void hurtPlayer(double dmg) {
        boolean hullBefore = player.hull > 0;
        double hullPrev = player.hull;
        boolean died = player.damage(dmg, this);
        if (player.hull < hullPrev) resetChain();
        if (died && hullBefore) onPlayerDeath();
    }

    private void onPlayerDeath() {
        explode(player.x, player.y, 5, true);
        particles.shockwave(player.x, player.y, 300, Theme.CYAN, 0.8);
        fx.slowMo(1.4, 0.3);
        fx.flash(Color.WHITE, 0.5);
        setState(State.DEAD);
        banner("HULL BREACHED", "MISSION FAILED", Theme.RED);
        SoundManager.music(Music.DEFEAT);
    }

    // ------------------------------------------------------------------ damage, kills, loot

    public void damageEnemy(Enemy e, double dmg, double hx, double hy, boolean fromShot) {
        if (!e.alive) return;
        if (e.warded) dmg *= 0.3;
        e.hp -= dmg;
        e.flash = 1;
        if (fromShot) {
            particles.impact(hx, hy, e.warded ? Theme.BLUE : new Color(255, 200, 140));
            if (hitSoundCooldown <= 0) {
                SoundManager.playAt(e.warded ? Sfx.HIT_ARMOR : Sfx.HIT, hx);
                hitSoundCooldown = 0.05;
            }
        }
        if (settings.damageNumbers && dmg >= 20) texts.add(String.valueOf((int) Math.round(dmg)), hx, hy - 10, e.warded ? Theme.BLUE : Theme.TEXT, 15, 0.6);
        if (e.hp <= 0) killEnemy(e);
    }

    private void killEnemy(Enemy e) {
        e.alive = false;
        stats.kills++;
        chain++;
        chainTimer = 2.6;
        stats.bestChain = Math.max(stats.bestChain, chain);
        int newMul = 1 + Math.min(7, chain / 6);
        if (newMul > multiplier) {
            multiplier = newMul;
            stats.bestMultiplier = Math.max(stats.bestMultiplier, multiplier);
            texts.add("x" + multiplier + " MULTIPLIER", player.x, player.y - 50, Theme.MAGENTA, 20, 1.2);
            SoundManager.play(Sfx.COMBO_UP, 0, 1, 0.9 + multiplier * 0.06);
        }
        long pts = Math.round(e.kind.score * multiplier * rewardMul());
        addScore(pts);
        double power = switch (e.kind) {
            case SCOUT, DART -> 1.0;
            case RAIDER, LANCER -> 1.6;
            case WARDEN, MINELAYER -> 2.2;
            case GUNSHIP -> 3.2;
            case CARRIER -> 5.0;
        };
        explode(e.x, e.y, power, true);
        if (power >= 3) fx.hitStop(0.05);
        dropLoot(e.x, e.y, e.kind.credits, e.kind);
    }

    private void damageBoss(double dmg, double hx, double hy) {
        boss.hp -= dmg;
        boss.flash = 0.6;
        particles.impact(hx, hy, new Color(255, 200, 140));
        if (hitSoundCooldown <= 0) {
            SoundManager.playAt(Sfx.HIT, hx);
            hitSoundCooldown = 0.06;
        }
        if (boss.hp <= 0 && !boss.dying) {
            boss.hp = 0;
            boss.dying = true;
            fx.slowMo(1.6, 0.35);
            fx.flash(Color.WHITE, 0.45);
            fx.shake(1);
            SoundManager.play(Sfx.BOSS_DIE);
            SoundManager.music(null);
            long pts = Math.round(boss.kind.score * multiplier * rewardMul());
            addScore(pts);
            enemyShots.clear();
            for (Enemy e : enemies) damageEnemy(e, 99999, e.x, e.y, false);
            // a shower of credits and power
            for (int i = 0; i < 18; i++) {
                double a = rnd.nextDouble() * Math.PI * 2, sp = 120 + rnd.nextDouble() * 260;
                spawnPickup(PickupKind.CREDIT, boss.x, boss.y, Math.cos(a) * sp, Math.sin(a) * sp,
                    (int) Math.round(boss.kind.credits / 18.0 * loadout.salvageMul * rewardMul()));
            }
        }
    }

    private void damageNode(Boss.Node n, double dmg) {
        n.hp -= dmg;
        n.flash = 0.8;
        if (n.hp <= 0) {
            n.alive = false;
            explode(n.x, n.y, 2.5, true);
            addScore(Math.round(1500 * multiplier * rewardMul()));
            if (!boss.shielded()) banner("SHIELD DOWN", "THE CORE IS EXPOSED", Theme.MAGENTA);
        }
    }

    private void damageAsteroid(Asteroid a, double dmg) {
        if (!a.alive) return;
        a.hp -= dmg;
        a.flash = 1;
        if (a.hp <= 0) {
            a.alive = false;
            stats.asteroids++;
            particles.explosion(a.x, a.y, 0.9 + (2 - a.size) * 0.5, new Color(200, 170, 140), new Color(120, 100, 90));
            SoundManager.playVaried(a.size == 0 ? Sfx.EXPLODE_M : Sfx.EXPLODE_S, a.x, 0.1);
            addScore((3 - a.size) * 40L);
            if (a.size < 2) {
                for (int s = -1; s <= 1; s += 2) {
                    fragments.add(new Asteroid(a.x + s * 10, a.y, a.vx + s * (60 + rnd.nextDouble() * 50), a.vy * 0.8 + rnd.nextDouble() * 30,
                        a.size + 1, a.variant, hpScale() * 0.8));
                }
            } else if (rnd.nextDouble() < 0.5) {
                spawnPickup(PickupKind.CREDIT, a.x, a.y, 0, 0, (int) Math.round(4 * loadout.salvageMul * rewardMul()));
            }
        }
    }

    private void dropLoot(double x, double y, int baseCredits, EnemyKind kind) {
        int total = (int) Math.round(baseCredits * loadout.salvageMul * rewardMul() * (0.85 + rnd.nextDouble() * 0.3));
        while (total > 0) {
            int v = total >= 25 ? 25 : Math.min(total, 5);
            total -= v;
            double a = rnd.nextDouble() * Math.PI * 2, sp = 40 + rnd.nextDouble() * 120;
            spawnPickup(PickupKind.CREDIT, x, y, Math.cos(a) * sp, Math.sin(a) * sp - 40, v);
        }
        double chance = switch (kind) {
            case SCOUT, DART -> 0.05;
            case RAIDER, LANCER -> 0.12;
            case WARDEN, MINELAYER -> 0.25;
            case GUNSHIP -> 0.45;
            case CARRIER -> 1.0;
        };
        pity++;
        if (rnd.nextDouble() < chance || pity >= 16) {
            pity = 0;
            spawnPickup(rollPickup(), x, y, (rnd.nextDouble() - 0.5) * 60, -60, 0);
        }
    }

    private PickupKind rollPickup() {
        double wPower = player.power < 5 ? 30 : 6;
        double wRepair = player.hullFrac() < 0.5 ? 26 : 10;
        double wShield = 16, wRapid = 16, wMagnet = 9, wBomb = player.bombs < loadout.bombs + 1 ? 7 : 2;
        double sum = wPower + wRepair + wShield + wRapid + wMagnet + wBomb;
        double r = rnd.nextDouble() * sum;
        if ((r -= wPower) < 0) return PickupKind.POWER;
        if ((r -= wRepair) < 0) return PickupKind.REPAIR;
        if ((r -= wShield) < 0) return PickupKind.SHIELD;
        if ((r -= wRapid) < 0) return PickupKind.RAPID;
        if ((r -= wMagnet) < 0) return PickupKind.MAGNET;
        return PickupKind.BOMB;
    }

    private void spawnPickup(PickupKind k, double x, double y, double vx, double vy, int value) {
        if (pickups.size() > 160) return;
        pickups.add(new Pickup(k, x, y, vx, vy, Math.max(1, value)));
    }

    private void collect(Pickup p) {
        p.alive = false;
        stats.pickups++;
        switch (p.kind) {
            case CREDIT -> {
                stats.credits += p.value;
                if (hitSoundCooldown <= 0.03) SoundManager.play(Sfx.PICKUP_CREDIT, 0, 1, 0.95 + rnd.nextDouble() * 0.15);
                if (p.value >= 25) texts.add("+" + p.value, p.x, p.y - 12, Theme.AMBER, 14, 0.7);
                return;
            }
            case POWER -> {
                if (player.power < 5) {
                    player.power++;
                    texts.add(player.power == 5 ? "MAX POWER" : "POWER " + player.power, player.x, player.y - 46, Theme.VIOLET, 20, 1.0);
                } else {
                    addScore(1000);
                    texts.add("+1,000", player.x, player.y - 46, Theme.VIOLET, 18, 0.9);
                }
                SoundManager.play(Sfx.PICKUP_POWER);
            }
            case RAPID -> {
                player.rapid = 8;
                texts.add("RAPID FIRE", player.x, player.y - 46, Theme.AMBER, 20, 1.0);
                SoundManager.play(Sfx.PICKUP);
            }
            case SHIELD -> {
                player.restoreShield();
                texts.add("SHIELD RESTORED", player.x, player.y - 46, Theme.BLUE, 20, 1.0);
                SoundManager.play(Sfx.PICKUP);
            }
            case REPAIR -> {
                player.heal(loadout.hullMax * 0.3);
                texts.add("+30% HULL", player.x, player.y - 46, Theme.GREEN, 20, 1.0);
                SoundManager.play(Sfx.REPAIR);
            }
            case MAGNET -> {
                player.magnetSurge = 8;
                for (Pickup o : pickups) o.magnet = true;
                texts.add("TRACTOR SURGE", player.x, player.y - 46, Theme.MAGENTA, 20, 1.0);
                SoundManager.play(Sfx.PICKUP);
            }
            case BOMB -> {
                player.bombs = Math.min(9, player.bombs + 1);
                texts.add("+1 NOVA BOMB", player.x, player.y - 46, Theme.ORANGE, 20, 1.0);
                SoundManager.play(Sfx.PICKUP);
            }
        }
        particles.implode(player.x, player.y, colorOf(p.kind), 50, 10);
    }

    public static Color colorOf(PickupKind k) {
        return switch (k) {
            case POWER -> Theme.VIOLET; case RAPID -> Theme.AMBER; case SHIELD -> Theme.BLUE; case REPAIR -> Theme.GREEN;
            case MAGNET -> Theme.MAGENTA; case BOMB -> Theme.ORANGE; case CREDIT -> Theme.AMBER;
        };
    }

    private void addScore(long pts) {
        stats.score += pts;
    }

    private void resetChain() {
        chain = 0;
        multiplier = 1;
        chainTimer = 0;
    }

    // ------------------------------------------------------------------ render

    public void render(Graphics2D g) {
        for (GravityWell gw : wells) gw.render(g, time);
        for (IonStrike s : strikes) if (s.t < IonStrike.WARN) s.render(g, time);
        for (Asteroid a : asteroids) a.render(g, time);
        for (Mine m : mines) m.render(g, time);
        for (Pickup p : pickups) if (p.kind == PickupKind.CREDIT) p.render(g, time);
        if (boss != null) boss.render(g, time);
        for (Enemy e : enemies) e.render(g, time);
        for (Pickup p : pickups) if (p.kind != PickupKind.CREDIT) p.render(g, time);
        for (Blast b : blasts) b.render(g);
        playerShots.render(g, false, false);
        player.render(g, this);
        particles.render(g);
        for (Beam b : beams) b.render(g, time);
        for (IonStrike s : strikes) if (s.t >= IonStrike.WARN) s.render(g, time);
        enemyShots.render(g, true, settings.highContrastBullets);
        texts.render(g);
    }
}
