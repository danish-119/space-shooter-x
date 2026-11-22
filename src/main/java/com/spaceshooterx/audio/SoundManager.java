package com.spaceshooterx.audio;

import com.spaceshooterx.save.Settings;
import com.spaceshooterx.save.Storage;

import javax.sound.sampled.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.*;

/**
 * Audio engine: one software mixer thread feeding a single low-latency {@link SourceDataLine}.
 *
 * Sound effects are synthesised at startup (a few milliseconds each). Music is synthesised on a background
 * thread the first time the game runs and cached as raw PCM in the user's data folder, so later launches
 * load it instantly. If no audio device exists every call is a silent no-op.
 */
public final class SoundManager {
    private SoundManager() { }

    private static final int RATE = Synth.RATE;
    private static final int CHUNK = 512;          // frames mixed per pass (~11.6 ms)
    private static final int MAX_VOICES = 40;

    private static Settings settings;
    private static volatile boolean ready;
    private static SourceDataLine line;
    private static Thread mixer;
    private static volatile boolean running;

    private static final Map<Sfx, float[]> SFX = new EnumMap<>(Sfx.class);
    private static final Map<Music, float[]> MUSIC = new ConcurrentHashMap<>();
    private static final ExecutorService composer = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "music-composer");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY + 1);
        return t;
    });

    private static final class Voice {
        float[] data;       // mono sfx
        double pos, rate;
        float gl, gr;
        Sfx sfx;
        boolean active;
    }

    private static final Voice[] voices = new Voice[MAX_VOICES];
    private static final ConcurrentLinkedQueue<Voice> incoming = new ConcurrentLinkedQueue<>();

    // music state (touched by the mixer thread; requests come in through volatile fields)
    private static volatile Music requested;
    private static Music current;
    private static float[] musicData, fadingData;
    private static int musicPos, fadingPos;
    private static boolean musicLoop, fadingLoop;
    private static double musicGain, fadingGain, musicTrackVol = 1, fadingTrackVol = 1;
    private static boolean stingDone;
    private static volatile double duck = 1;  // pause menu dims the music
    private static double duckNow = 1;

    // ------------------------------------------------------------------ lifecycle

    public static synchronized void init(Settings s) {
        settings = s;
        for (int i = 0; i < MAX_VOICES; i++) voices[i] = new Voice();
        try {
            AudioFormat fmt = new AudioFormat(RATE, 16, 2, true, false);
            line = AudioSystem.getSourceDataLine(fmt);
            line.open(fmt, CHUNK * 4 * 4);
            line.start();
        } catch (Exception | LinkageError e) {
            System.err.println("[audio] no audio device, running silent: " + e.getMessage());
            line = null;
        }
        // effects are quick to make; do them now so the first click already has a sound
        for (Sfx x : Sfx.values()) SFX.put(x, x.render());
        // music: menu first, then the rest
        for (Music m : new Music[] { Music.MENU, Music.BATTLE_A, Music.BOSS, Music.BATTLE_B, Music.VICTORY, Music.DEFEAT }) {
            composer.submit(() -> MUSIC.put(m, loadOrCompose(m)));
        }
        ready = true;
        if (line != null) {
            running = true;
            mixer = new Thread(SoundManager::mixLoop, "audio-mixer");
            mixer.setDaemon(true);
            mixer.setPriority(Thread.MAX_PRIORITY);
            mixer.start();
        }
    }

    public static void shutdown() {
        running = false;
        composer.shutdownNow();
        if (line != null) {
            line.stop();
            line.close();
        }
    }

    /** True once every music track is composed (used by the boot screen's progress bar). */
    public static double musicProgress() { return MUSIC.size() / (double) Music.values().length; }

    // ------------------------------------------------------------------ music cache

    private static float[] loadOrCompose(Music m) {
        Path dir = Storage.dir().resolve("audio-cache");
        Path file = dir.resolve(m.name().toLowerCase() + "-v" + MusicComposer.VERSION + ".pcm");
        try {
            if (Files.isRegularFile(file)) {
                byte[] bytes = Files.readAllBytes(file);
                ByteBuffer bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
                float[] data = new float[bytes.length / 2];
                for (int i = 0; i < data.length; i++) data[i] = bb.getShort() / 32767f;
                if (data.length > 0) return data;
            }
        } catch (IOException e) {
            System.err.println("[audio] cache read failed for " + m + ": " + e.getMessage());
        }
        float[] data = MusicComposer.render(m);
        try {
            Files.createDirectories(dir);
            ByteBuffer bb = ByteBuffer.allocate(data.length * 2).order(ByteOrder.LITTLE_ENDIAN);
            for (float v : data) bb.putShort((short) Math.round(Math.max(-1, Math.min(1, v)) * 32767));
            Path tmp = dir.resolve(file.getFileName() + ".tmp");
            Files.write(tmp, bb.array());
            Files.move(tmp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            // drop caches from older composer versions
            try (var old = Files.list(dir)) {
                old.filter(p -> p.getFileName().toString().startsWith(m.name().toLowerCase() + "-v") && !p.equals(file))
                    .forEach(p -> { try { Files.deleteIfExists(p); } catch (IOException ignored) { } });
            }
        } catch (IOException e) {
            System.err.println("[audio] cache write failed for " + m + ": " + e.getMessage());
        }
        return data;
    }

    /** Synchronously composes every track (tests and the benchmark). */
    public static void composeAllNow() {
        for (Music m : Music.values()) MUSIC.computeIfAbsent(m, SoundManager::loadOrCompose);
    }

    // ------------------------------------------------------------------ public API

    public static void play(Sfx s) { play(s, 0, 1, 1); }

    /** Plays an effect panned by a horizontal screen position (0..1280). */
    public static void playAt(Sfx s, double x) { play(s, Math.max(-0.8, Math.min(0.8, (x / 640.0) - 1)), 1, 1); }

    public static void play(Sfx s, double pan, double volume, double pitch) {
        if (!ready || line == null || settings == null) return;
        float[] data = SFX.get(s);
        if (data == null) return;
        Voice v = new Voice();
        v.data = data;
        v.rate = pitch;
        v.sfx = s;
        double g = s.volume * volume;
        v.gl = (float) (g * Math.cos((pan + 1) * Math.PI / 4) * Math.sqrt(2));
        v.gr = (float) (g * Math.sin((pan + 1) * Math.PI / 4) * Math.sqrt(2));
        v.active = true;
        incoming.add(v);
    }

    /** Small random pitch variation so repeated sounds never feel robotic. */
    public static void playVaried(Sfx s, double x, double spread) {
        play(s, Math.max(-0.8, Math.min(0.8, (x / 640.0) - 1)), 1, 1 + (Math.random() * 2 - 1) * spread);
    }

    public static void music(Music m) { requested = m; }

    public static Music currentMusic() { return requested; }

    public static void setDuck(boolean ducked) { duck = ducked ? 0.35 : 1; }

    // ------------------------------------------------------------------ mixer thread

    private static void mixLoop() {
        float[] mix = new float[CHUNK * 2];
        byte[] out = new byte[CHUNK * 4];
        while (running) {
            try {
                java.util.Arrays.fill(mix, 0);
                acceptNewVoices();
                updateMusicRequest();
                double master = settings.masterVolume;
                double sfxVol = settings.sfxVolume * master;
                double musVol = settings.musicVolume * master * 0.8;
                mixMusic(mix, musVol);
                mixVoices(mix, sfxVol);
                for (int i = 0; i < mix.length; i++) {
                    float v = mix[i];
                    // gentle limiter: keeps sudden pile-ups of explosions from clipping harshly
                    v = (float) (v > 0.9 || v < -0.9 ? Math.tanh(v) : v);
                    int sv = Math.round(Math.max(-1f, Math.min(1f, v)) * 32767);
                    out[i * 2] = (byte) sv;
                    out[i * 2 + 1] = (byte) (sv >> 8);
                }
                line.write(out, 0, out.length);
            } catch (Throwable t) {
                System.err.println("[audio] mixer error: " + t);
            }
        }
    }

    private static void acceptNewVoices() {
        Voice v;
        while ((v = incoming.poll()) != null) {
            int same = 0, oldestSame = -1, free = -1;
            double oldestPos = -1;
            for (int i = 0; i < MAX_VOICES; i++) {
                Voice c = voices[i];
                if (!c.active) { if (free < 0) free = i; continue; }
                if (c.sfx == v.sfx) {
                    same++;
                    if (c.pos > oldestPos) { oldestPos = c.pos; oldestSame = i; }
                }
            }
            int slot;
            if (same >= v.sfx.limit && oldestSame >= 0) slot = oldestSame;      // restart the oldest copy
            else if (free >= 0) slot = free;
            else continue;                                                       // all voices busy: drop
            Voice dst = voices[slot];
            dst.data = v.data; dst.pos = 0; dst.rate = v.rate; dst.gl = v.gl; dst.gr = v.gr; dst.sfx = v.sfx; dst.active = true;
        }
    }

    private static void mixVoices(float[] mix, double vol) {
        for (Voice v : voices) {
            if (!v.active) continue;
            float gl = (float) (v.gl * vol), gr = (float) (v.gr * vol);
            float[] d = v.data;
            double pos = v.pos, rate = v.rate;
            int n = d.length - 1;
            for (int f = 0; f < CHUNK; f++) {
                int i = (int) pos;
                if (i >= n) { v.active = false; break; }
                double frac = pos - i;
                float s = (float) (d[i] + (d[i + 1] - d[i]) * frac);
                mix[f * 2] += s * gl;
                mix[f * 2 + 1] += s * gr;
                pos += rate;
            }
            v.pos = pos;
        }
    }

    private static void updateMusicRequest() {
        Music want = requested;
        if (want == current) {
            if (musicData == null && want != null && !stingDone) {
                float[] d = MUSIC.get(want);
                if (d != null) { musicData = d; musicPos = 0; musicGain = 0; musicLoop = want.loop; musicTrackVol = want.volume; }
            }
            return;
        }
        // start crossfade: current -> fading, requested -> current (if composed yet)
        fadingData = musicData;
        fadingPos = musicPos;
        fadingLoop = musicLoop;
        fadingGain = musicGain;
        fadingTrackVol = musicTrackVol;
        current = want;
        stingDone = false;
        musicData = want == null ? null : MUSIC.get(want);
        musicPos = 0;
        musicGain = 0;
        musicLoop = want != null && want.loop;
        musicTrackVol = want == null ? 1 : want.volume;
    }

    private static void mixMusic(float[] mix, double vol) {
        duckNow += (duck - duckNow) * 0.05;
        double fadeIn = 1.0 / (RATE * 0.9), fadeOut = 1.0 / (RATE * 0.7);
        if (fadingData != null) {
            for (int f = 0; f < CHUNK; f++) {
                if (fadingPos * 2 + 1 >= fadingData.length) {
                    if (fadingLoop) fadingPos = 0; else { fadingData = null; break; }
                }
                fadingGain -= fadeOut;
                if (fadingGain <= 0) { fadingData = null; break; }
                float g = (float) (fadingGain * vol * fadingTrackVol * duckNow);
                mix[f * 2] += fadingData[fadingPos * 2] * g;
                mix[f * 2 + 1] += fadingData[fadingPos * 2 + 1] * g;
                fadingPos++;
            }
        }
        if (musicData != null) {
            for (int f = 0; f < CHUNK; f++) {
                if (musicPos * 2 + 1 >= musicData.length) {
                    if (musicLoop) musicPos = 0; else { musicData = null; stingDone = true; break; }
                }
                musicGain = Math.min(1, musicGain + fadeIn);
                float g = (float) (musicGain * vol * musicTrackVol * duckNow);
                mix[f * 2] += musicData[musicPos * 2] * g;
                mix[f * 2 + 1] += musicData[musicPos * 2 + 1] * g;
                musicPos++;
            }
        }
    }

    /** Test hook: renders an effect so tests can check it is non-silent and finite. */
    public static float[] renderForTest(Sfx s) { return s.render(); }
}
