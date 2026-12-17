package codeworld.gdx.audio;

import codeworld.audio.music.MixPlan;
import codeworld.audio.music.MusicData;
import codeworld.audio.music.MusicDirector;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.AudioDevice;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Desktop (development) engine: mixes the exact WAV masters from the {@code tools/audio}
 * build onto a libGDX {@link AudioDevice} (spec 8A.6, Asztali). Five layer voices loop
 * their stems sample-accurately, stinger cues play as one-shot voices, and every sample's
 * gains come from the director's plan evaluated at the engine's own clock — the same
 * evaluation {@link PlanEvaluator} tests without GL.
 *
 * <p>Asset ids come from {@link SceneSounds}: five stems and own cues in the recorded
 * sectors, a single full-mix bed elsewhere. Stems are loaded when their theme starts; a
 * recorded sector without masters in the build folder falls back to its short theme.
 *
 * <p>When the masters are missing (the {@code tools/audio} build lives in
 * {@code build/audio} and is not versioned) the factory returns a silent engine and logs
 * the cause instead of failing.
 */
public final class GdxAudioDeviceMusicEngine implements MusicEngine {

    /** Engine sample rate: the synthesis rate of the masters. */
    public static final int SAMPLE_RATE = 48000;

    /** Master limiter ceiling: −1 dBTP (spec 8A.2). */
    static final float LIMITER = (float) Math.pow(10, -1.0 / 20);

    private static final int CHUNK = 2048;
    private static final int MAX_VOICES = 12;

    private final MusicData data;
    /** Stems of the current theme. */
    private StemBank bank;
    /** Folder of the masters, or null when the bank was given. */
    private final Path dir;
    private final AmbiencePlayer ambience = new AmbiencePlayer();
    private final AudioDevice device;

    private final Object lock = new Object();
    private MusicDirector director;
    private String themeKey = "";
    private long themeStart;
    private double[] initialGains = new double[MusicData.LAYERS];
    private int cuesApplied;
    private final List<Voice> voices = new ArrayList<>();
    private volatile boolean open;
    private volatile boolean paused;
    private volatile float musicVolume = 1f;
    private volatile long clock;
    private Thread mixer;

    GdxAudioDeviceMusicEngine(MusicData data, StemBank bank, AudioDevice device) {
        this(data, bank, device, null);
    }

    private GdxAudioDeviceMusicEngine(MusicData data, StemBank bank, AudioDevice device, Path dir) {
        this.dir = dir;
        this.data = data;
        this.bank = bank;
        this.device = device;
    }

    /**
     * Creates the desktop engine when the WAV masters exist, otherwise a silent engine.
     * Looks in {@code codeworld.audioDir} (system property), {@code build/audio/master} and
     * {@code ../build/audio/master}; anything missing (or unreadable) means silent + logged.
     */
    public static MusicEngine create(MusicData data) {
        Path dir = mastersDir();
        if (dir == null || !hasWav(dir, SceneSounds.bed(SceneSounds.MENU, 1))) {
            log("Music", "WAV masters missing (tools/audio build in build/audio); music is silent.");
            return new SilentMusicEngine();
        }
        try {
            StemBank bank = WavLoader.load(dir, available(dir, SceneSounds.MENU));
            if (bank.sampleRate() != SAMPLE_RATE || Gdx.audio == null) {
                log("Music", "audio device unavailable; music is silent.");
                return new SilentMusicEngine();
            }
            AudioDevice device = Gdx.audio.newAudioDevice(SAMPLE_RATE, false);
            return new GdxAudioDeviceMusicEngine(data, bank, device, dir);
        } catch (Exception | OutOfMemoryError e) {
            log("Music", "cannot load WAV masters (" + e.getMessage() + "); music is silent.");
            return new SilentMusicEngine();
        }
    }

    /** Ids of a theme that exist as masters: its stems (or its short theme) and its cues. */
    private static List<String> available(Path dir, String themeKey) {
        List<String> ids = new ArrayList<>();
        for (int l = 0; l < MusicData.LAYERS; l++) {
            String id = SceneSounds.stem(themeKey, l);
            if (id != null && hasWav(dir, id)) {
                ids.add(id);
            }
        }
        if (ids.isEmpty()) {
            ids.add(themeKey.equals(SceneSounds.MENU) ? "mus_menu" : "mus_theme_s" + themeKey.substring(7));
        }
        for (String cue : SceneSounds.CUES) {
            if (hasWav(dir, SceneSounds.cue(themeKey, cue))) {
                ids.add(SceneSounds.cue(themeKey, cue));
            }
        }
        return ids;
    }

    private void loadTheme(String key) {
        if (dir == null) {
            return;
        }
        try {
            StemBank next = WavLoader.load(dir, available(dir, key));
            synchronized (lock) {
                bank = next;
            }
        } catch (java.io.IOException | OutOfMemoryError e) {
            log("Music", key + " cannot be loaded: " + e.getMessage());
        }
    }

    private static Path mastersDir() {
        String prop = System.getProperty("codeworld.audioDir", "");
        if (!prop.isEmpty() && Files.isDirectory(Path.of(prop))) {
            return Path.of(prop);
        }
        for (String c : List.of("build/audio/master", "../build/audio/master")) {
            Path p = Path.of(c);
            if (Files.isDirectory(p)) {
                return p;
            }
        }
        return null;
    }

    private static boolean hasWav(Path dir, String id) {
        return Files.isRegularFile(dir.resolve(id + ".wav")) || Files.isRegularFile(dir.resolve(id + ".pcm16.wav"));
    }

    private static void log(String tag, String msg) {
        if (Gdx.app != null) {
            Gdx.app.log(tag, msg);
        }
    }

    @Override
    public void startMenu(int worldState) {
        start(SceneSounds.MENU, null, worldState, "FREE");
    }

    @Override
    public void startSector(int sector, int worldState, String profileId) {
        start(SceneSounds.key(sector), sector, worldState, profileId);
    }

    private void start(String key, Integer sector, int worldState, String profileId) {
        ambience.play(SceneSounds.ambience(key, worldState));
        if (!key.equals(themeKey)) {
            loadTheme(key);
        }
        synchronized (lock) {
            if (key.equals(themeKey) && director != null) {
                director.setProfile(profileId, clock);
                director.setWorldState(worldState, clock);
                return;
            }
            themeKey = key;
            themeStart = clock;
            cuesApplied = 0;
            voices.clear();
            director = sector == null ? new MusicDirector(data, data.menuTheme(), worldState, profileId)
                    : new MusicDirector(data, sector, worldState, profileId);
            for (int l = 0; l < MusicData.LAYERS; l++) {
                initialGains[l] = director.gain(l);
            }
            ensureMixer();
        }
    }

    @Override
    public void setProfile(String profileId) {
        synchronized (lock) {
            if (director != null) {
                director.setProfile(profileId, clock);
            }
        }
    }

    @Override
    public void setWorldState(int worldState) {
        ambience.play(SceneSounds.ambience(themeKey, worldState));
        synchronized (lock) {
            if (director != null) {
                director.setWorldState(worldState, clock);
            }
        }
    }

    @Override
    public void setBetweenTasks(boolean between) {
        synchronized (lock) {
            if (director != null) {
                director.setBetweenTasks(between, clock);
            }
        }
    }

    @Override
    public void decisionOpened() {
        synchronized (lock) {
            if (director != null) {
                director.decisionOpened(clock);
            }
        }
    }

    @Override
    public void decisionClosed() {
        synchronized (lock) {
            if (director != null) {
                director.decisionClosed(clock);
            }
        }
    }

    @Override
    public void playStinger(String id) {
        synchronized (lock) {
            if (director != null) {
                director.stinger(id, clock);
            }
        }
    }

    @Override
    public void setMusicVolume(float volume) {
        musicVolume = Math.max(0f, Math.min(1f, volume));
    }

    @Override
    public void setAmbienceVolume(float volume) {
        ambience.setVolume(Math.max(0f, Math.min(1f, volume)));
    }

    @Override
    public void pause() {
        paused = true;
        ambience.pause();
        if (device != null) {
            try {
                device.pause();
            } catch (RuntimeException e) {
                log("Music", "pause failed: " + e.getMessage());
            }
        }
    }

    @Override
    public void resume() {
        if (device != null) {
            try {
                device.resume();
            } catch (RuntimeException e) {
                log("Music", "resume failed: " + e.getMessage());
            }
        }
        paused = false;
        ambience.resume();
    }

    @Override
    public void update(float deltaSeconds) {
        synchronized (lock) {
            if (device == null && director != null && !paused) {
                clock += Math.max(0, Math.round(deltaSeconds * SAMPLE_RATE));
            }
        }
    }

    @Override
    public long sampleNow() {
        return clock;
    }

    @Override
    public boolean isRunning() {
        return director != null && device != null;
    }

    @Override
    public void dispose() {
        open = false;
        ambience.dispose();
        Thread m = mixer;
        mixer = null;
        if (m != null) {
            try {
                m.join(2000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        if (device != null) {
            try {
                device.dispose();
            } catch (RuntimeException e) {
                log("Music", "dispose failed: " + e.getMessage());
            }
        }
    }

    /** Renders {@code frames} stereo frames into {@code out} (interleaved) and advances the clock. */
    void render(float[] out, int frames) {
        MusicDirector dir;
        long start;
        double[] initials = new double[MusicData.LAYERS];
        synchronized (lock) {
            dir = director;
            start = clock;
            clock += frames;
            System.arraycopy(initialGains, 0, initials, 0, initials.length);
        }
        if (dir == null || paused) {
            for (int i = 0; i < frames * 2; i++) {
                out[i] = 0;
            }
            return;
        }
        List<AutomationEvent> events;
        List<MixPlan.Cue> cues;
        synchronized (lock) {
            events = PlanEvaluator.events(dir.plan());
            cues = dir.plan().cues();
        }
        for (int i = 0; i < frames; i++) {
            long s = start + i;
            drainCues(cues, s);
            double busDb = PlanEvaluator.gainDb(events, "music", s, 0);
            float bus = amp(busDb) * musicVolume;
            float l = 0;
            float r = 0;
            for (int layer = 0; layer < MusicData.LAYERS; layer++) {
                float[][] stem = stemFor(layer);
                if (stem == null || stem[0].length == 0) {
                    continue;
                }
                double g = PlanEvaluator.gainDb(events, "L" + layer, s, initials[layer]);
                if (g <= MusicDirector.SILENT) {
                    continue;
                }
                float a = amp(g);
                int pos = Math.floorMod(s - themeStart, stem[0].length);
                l += stem[0][pos] * a;
                r += stem[1][pos] * a;
            }
            synchronized (lock) {
                for (int v = voices.size() - 1; v >= 0; v--) {
                    Voice voice = voices.get(v);
                    int p = (int) (s - voice.start);
                    if (p < 0) {
                        continue;
                    }
                    if (p >= voice.buf[0].length) {
                        voices.remove(v);
                        continue;
                    }
                    l += voice.buf[0][p];
                    r += voice.buf[1][p];
                }
            }
            out[i * 2] = clamp(l * bus);
            out[i * 2 + 1] = clamp(r * bus);
        }
    }

    private void drainCues(List<MixPlan.Cue> cues, long sample) {
        synchronized (lock) {
            while (cuesApplied < cues.size()) {
                MixPlan.Cue cue = cues.get(cuesApplied);
                if (cue.start() > sample) {
                    break;
                }
                cuesApplied++;
                float[][] buf = bank.stem(SceneSounds.cue(themeKey, cue.id()));
                if (buf == null) {
                    continue;
                }
                long end = cue.start() + buf[0].length;
                if (end <= sample || voices.size() >= MAX_VOICES) {
                    continue;
                }
                voices.add(new Voice(buf, cue.start()));
            }
        }
    }

    /** Layer audio of the current theme; without its own stems the short theme plays on layer 0. */
    private float[][] stemFor(int layer) {
        String id = SceneSounds.stem(themeKey, layer);
        float[][] stem = id == null ? null : bank.stem(id);
        return stem == null && layer == 0 && themeKey.startsWith("sector:")
                ? bank.stem("mus_theme_s" + themeKey.substring(7)) : stem;
    }

    private void ensureMixer() {
        if (device == null || mixer != null) {
            return;
        }
        open = true;
        mixer = new Thread(this::loop, "music-mixer");
        mixer.setDaemon(true);
        mixer.start();
    }

    private void loop() {
        float[] chunk = new float[CHUNK * 2];
        while (open) {
            if (paused) {
                try {
                    Thread.sleep(30);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
                continue;
            }
            render(chunk, CHUNK);
            try {
                device.writeSamples(chunk, 0, chunk.length);
            } catch (RuntimeException e) {
                log("Music", "mixer stopped: " + e.getMessage());
                return;
            }
        }
    }

    static float amp(double db) {
        return db <= MusicDirector.SILENT ? 0 : (float) Math.pow(10, db / 20);
    }

    static float clamp(float v) {
        return Math.max(-LIMITER, Math.min(LIMITER, v));
    }

    private static final class Voice {
        final float[][] buf;
        final long start;

        Voice(float[][] buf, long start) {
            this.buf = buf;
            this.start = start;
        }
    }
}
