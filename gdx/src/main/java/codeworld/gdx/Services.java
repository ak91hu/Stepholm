package codeworld.gdx;

import codeworld.audio.SfxCatalog;
import codeworld.audio.SfxRecipe;
import codeworld.curriculum.Sector;
import codeworld.curriculum.Topic;
import codeworld.game.Progress;
import codeworld.gdx.level.WorkshopTech;
import codeworld.gdx.ui.Palette;
import codeworld.gdx.ui.PlateLight;
import codeworld.gdx.ui.SkinFactory;
import codeworld.gdx.ui.Tokens;
import codeworld.i18n.Lang;
import codeworld.i18n.Msg;
import codeworld.i18n.Pseudo;
import codeworld.learn.AdaptiveEngine;
import codeworld.learn.GeneratorRegistry;
import codeworld.learn.MasteryTracker;
import codeworld.learn.RepeatScheduler;
import codeworld.learn.SaveCode;
import codeworld.learn.SaveGame;
import codeworld.learn.TopicMastery;
import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Disposable;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Shared resources of the running game: fonts, sounds, textures, texts, settings and saves. */
public final class Services implements Disposable {

    private static final String PREFS = "codeworld";
    private static final String[] TIERS = {"mid", "low", "high"};
    /** The scene stays behind the interface sounds (−5 dB). */
    private static final float SCENE_LEVEL = 0.55f;

    /** Preference keys owned by the puzzle workshop. */
    private static boolean workshopKey(String key) {
        return key.startsWith("puzzle.P") || key.equals(WorkshopTech.STARTED_KEY);
    }

    public final Palette palette = new Palette();
    public final BitmapFont small;
    public final BitmapFont body;
    public final BitmapFont heading;
    public final BitmapFont large;
    public final BitmapFont title;
    public final BitmapFont mono;
    private final Map<String, Sound> sounds = new HashMap<>();
    private final Map<String, Texture> textures = new HashMap<>();
    private final Map<String, Sound> sceneSounds = new HashMap<>();
    private final Map<String, Long> sceneStarts = new HashMap<>();
    private final Preferences prefs;
    private final boolean pseudo;
    private final boolean probing;
    private final Tokens tokens;
    private Msg msg;
    private Lang lang;
    private float volume;
    private Progress progress;
    /** Haptic channel (platform implementation) with a Settings switch independent of the volume. */
    private final Haptics haptics;
    private boolean hapticsEnabled;
    /** Reduced motion (Settings): ambient light changes and dome flights stay static. */
    private boolean reducedMotion;
    /** Explanations (Settings, E in a level): the meaning of the executed pseudocode line beside the narration. */
    private boolean explanations;
    /** Background music switch (Settings); the sound effects and the ambience stay. */
    private boolean music;
    /** Platform-reported system-bar and cutout insets, in screen pixels. */
    private final DisplayState display;
    /** Files still downloading (web); everything is local elsewhere. */
    private AssetStream assets = AssetStream.LOCAL;
    /** Tone curve of the photographic plates. */
    private final PlateLight plates = new PlateLight();
    /** The save as loaded; practice answers replace it wholesale (see {@link #adoptSave}). */
    private SaveGame loaded;
    private final Map<String, MasteryTracker> mastery = new LinkedHashMap<>();

    public Services(LaunchOptions options) {
        this(options, new LibGdxHaptics(), new DisplayState());
    }

    /** Test and platform entry: a shared haptic channel and inset holder can be injected. */
    public Services(LaunchOptions options, Haptics haptics) {
        this(options, haptics, new DisplayState());
    }

    /** Full entry: everything the Android launcher shares with the game. */
    public Services(LaunchOptions options, Haptics haptics, DisplayState display) {
        small = font("barlow-20");
        body = font("barlow-26");
        heading = font("barlowc-34");
        large = font("barlowc-52");
        title = font("stencil-96");
        mono = font("mono-22");
        for (SfxRecipe r : SfxCatalog.all()) {
            FileHandle f = Gdx.files.internal("sfx/" + r.id() + ".wav");
            if (f.exists() && Gdx.audio != null) {
                sounds.put(r.id(), Gdx.audio.newSound(f));
            }
        }
        prefs = Gdx.app.getPreferences(PREFS);
        pseudo = options.pseudo();
        probing = options.probing();
        String tokenFile = text("ui/tokens.json");
        tokens = tokenFile == null ? Tokens.defaults() : Tokens.parse(tokenFile);
        Lang system = Lang.fromSystem(java.util.Locale.getDefault().toLanguageTag());
        if (options.lang() != null) {
            lang = Lang.fromCode(options.lang(), system);
        } else if (probing) {
            lang = Lang.HU;
        } else {
            lang = Lang.fromCode(prefs.getString("lang", ""), system);
        }
        volume = options.probing() ? 0f : prefs.getFloat("volume", 0.8f);
        this.haptics = haptics == null ? new LibGdxHaptics() : haptics;
        this.hapticsEnabled = options.probing() ? false : prefs.getBoolean("haptics", true);
        this.reducedMotion = prefs.getBoolean("reducedMotion", false);
        this.explanations = prefs.getBoolean("explanations", false);
        this.music = prefs.getBoolean("music", true);
        this.display = display == null ? new DisplayState() : display;
        Map<String, String> stored = new HashMap<>();
        if (!options.probing()) {
            for (Map.Entry<String, ?> e : prefs.get().entrySet()) {
                stored.put(e.getKey(), String.valueOf(e.getValue()));
            }
        }
        progress = Progress.fromMap(stored);
        loaded = SaveGame.fromMap(stored.containsKey("schemaVersion") ? stored : Map.of("schemaVersion", "4"), LocalDate.now());
        for (TopicMastery t : loaded.topics().values()) {
            mastery.put(t.topic(), new MasteryTracker(t));
        }
        loadMsg();
    }

    /** BMFont with its page converted to premultiplied alpha and mipmapped (for downscaled views). */
    private static BitmapFont font(String name) {
        Pixmap pm = new Pixmap(Gdx.files.internal("fonts/" + name + ".png"));
        SkinFactory.premultiply(pm);
        Texture page = new Texture(pm, true);
        pm.dispose();
        page.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
        BitmapFont f = new BitmapFont(Gdx.files.internal("fonts/" + name + ".fnt"), new TextureRegion(page), false);
        f.setOwnsTexture(true);
        f.setUseIntegerPositions(false);
        f.getData().markupEnabled = false;
        return f;
    }

    private void loadMsg() {
        Msg m = Msg.load(lang);
        if (pseudo) {
            Map<String, String> b = new LinkedHashMap<>();
            for (String k : m.keys()) {
                b.put(k, m.pattern(k));
            }
            m = new Msg(lang, Pseudo.localize(b));
        }
        msg = m;
    }

    public Msg msg() {
        return msg;
    }

    public Lang lang() {
        return lang;
    }

    /** Switches the language immediately and stores it. */
    public void setLang(Lang l) {
        lang = l;
        loadMsg();
        prefs.putString("lang", l.code());
        prefs.flush();
    }

    public float volume() {
        return volume;
    }

    public void setVolume(float v) {
        volume = Math.max(0f, Math.min(1f, v));
        prefs.putFloat("volume", volume);
        prefs.flush();
    }

    /** Whether the haptic channel is switched on (Settings; independent of the sound volume). */
    public boolean hapticsEnabled() {
        return hapticsEnabled;
    }

    public void setHapticsEnabled(boolean enabled) {
        hapticsEnabled = enabled;
        prefs.putBoolean("haptics", enabled);
        prefs.flush();
    }

    /** Whether ambient motion is reduced (Settings; static menu light, no flights). */
    public boolean reducedMotion() {
        return reducedMotion;
    }

    public void setReducedMotion(boolean reduced) {
        reducedMotion = reduced;
        prefs.putBoolean("reducedMotion", reduced);
        prefs.flush();
    }

    /**
     * Level of the background music relative to the sound volume: the music stays quietly behind the
     * learning (about −7 dB below the sound effects).
     */
    public static final float MUSIC_LEVEL = 0.45f;

    /** Whether the background music plays (Settings). */
    public boolean music() {
        return music;
    }

    public void setMusic(boolean on) {
        music = on;
        if (!probing) {
            prefs.putBoolean("music", on);
            prefs.flush();
        }
    }

    /** Volume of the music bus: the sound volume scaled down to {@link #MUSIC_LEVEL}, or 0 when the music is off. */
    public float musicVolume() {
        return music ? volume * MUSIC_LEVEL : 0f;
    }

    /** Whether the explanation of the executed pseudocode line is shown (Settings, E in a level). */
    public boolean explanations() {
        return explanations;
    }

    public void setExplanations(boolean on) {
        explanations = on;
        if (!probing) {
            prefs.putBoolean("explanations", on);
            prefs.flush();
        }
    }

    /** The platform haptic channel (Android vibration, web navigator.vibrate, desktop no-op). */
    public Haptics haptics() {
        return haptics;
    }

    /** System-bar and cutout insets of the platform, in screen pixels. */
    public DisplayState display() {
        return display;
    }

    /** Plays a haptic pattern unless the player switched vibration off in the Settings. */
    public void buzz(Haptics.Effect effect) {
        if (hapticsEnabled && effect != null) {
            try {
                haptics.play(effect);
            } catch (RuntimeException ignored) {
                // Vibration is best-effort; the visual cue always remains.
            }
        }
    }

    public void play(String id) {
        play(id, 1f);
    }

    public void play(String id, float pitch) {
        Sound s = sounds.get(id);
        if (s != null && volume > 0) {
            s.play(volume, pitch, 0f);
        }
    }

    /**
     * Plays the diegetic sound of a step (spec 8A.5), if the platform has it; the same one does not start again
     * within 60 ms.
     */
    public void playScene(String id) {
        if (id == null || volume <= 0 || probing || Gdx.audio == null) {
            return;
        }
        long now = System.nanoTime();
        Long last = sceneStarts.put(id, now);
        if (last != null && now - last < 60_000_000L) {
            return;
        }
        if (!sceneSounds.containsKey(id)) {
            boolean web = Gdx.app.getType() == Application.ApplicationType.WebGL;
            FileHandle f = Gdx.files.internal(web ? "audio/web/" + id + ".mp3" : "audio/android/" + id + ".ogg");
            sceneSounds.put(id, f.exists() ? Gdx.audio.newSound(f) : null);
        }
        Sound s = sceneSounds.get(id);
        if (s != null) {
            s.play(volume * SCENE_LEVEL);
        }
    }

    /**
     * Lazily loaded texture, or null if the file does not exist. PNG files with straight alpha
     * (the object sprites) are converted to premultiplied alpha on load; the batch blends premultiplied.
     */
    public Texture texture(String path) {
        if (textures.containsKey(path)) {
            return textures.get(path);
        }
        FileHandle f = available(path);
        if (!f.exists() && !assets.ready(path)) {
            return null;
        }
        Texture t = null;
        if (f.exists()) {
            Pixmap pm = new Pixmap(f);
            if (path.endsWith(".png")) {
                SkinFactory.premultiply(pm);
            }
            t = new Texture(pm, true);
            if (path.startsWith("plates/") && path.endsWith(".jpg")) {
                plates.measure(t, pm);
            }
            pm.dispose();
            t.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
            t.setWrap(Texture.TextureWrap.ClampToEdge, Texture.TextureWrap.ClampToEdge);
        }
        textures.put(path, t);
        return t;
    }

    /** The file, or the same plate in another resolution: the web loads only the one that fits its window. */
    private static FileHandle available(String path) {
        FileHandle f = Gdx.files.internal(path);
        for (String tier : TIERS) {
            if (f.exists()) {
                return f;
            }
            f = Gdx.files.internal(path.replaceFirst("_(low|mid|high)(_blur)?\\.jpg$", "_" + tier + "$2.jpg"));
        }
        return f.exists() ? f : Gdx.files.internal(path);
    }

    /** Draws the photographic plates brighter (decision 0035). */
    public PlateLight plates() {
        return plates;
    }

    /** The platform's background download; the web launcher installs its own before the game starts. */
    public AssetStream assets() {
        return assets;
    }

    void setAssets(AssetStream stream) {
        assets = stream;
    }

    /** Text content of an internal file, or null if it does not exist. */
    public String text(String path) {
        FileHandle f = Gdx.files.internal(path);
        return f.exists() ? f.readString("UTF-8") : null;
    }

    public Tokens tokens() {
        return tokens;
    }

    public boolean probing() {
        return probing;
    }

    public FileHandle file(String path) {
        return Gdx.files.internal(path);
    }

    public Progress progress() {
        return progress;
    }

    public MasteryTracker mastery(String topic) {
        return mastery.computeIfAbsent(topic, MasteryTracker::new);
    }

    /** Persists progress and mastery (save schema 4); a probe never touches the player's save. */
    public void save() {
        if (probing) {
            return;
        }
        Map<String, String> all = new LinkedHashMap<>(progress.toMap());
        all.putAll(saveGame().toMap());
        prefs.put(all);
        prefs.flush();
    }

    /** Current save content: mastery levels and coverage plus skills, items, streak and settings. */
    public SaveGame saveGame() {
        Map<String, TopicMastery> topics = new LinkedHashMap<>();
        mastery.forEach((k, v) -> {
            TopicMastery m = v.snapshot();
            if (m.level() > 0 || !m.covered().isEmpty()) {
                topics.put(k, m);
            }
        });
        Map<String, String> settings = new LinkedHashMap<>(loaded.settings());
        settings.put("lang", lang.code());
        return new SaveGame(topics, loaded.skills(), loaded.items(), loaded.streak(), settings);
    }

    /** A value stored with the save (weekly record, finished blocks of the day …), or {@code def}. */
    public String setting(String key, String def) {
        return loaded.settings().getOrDefault(key, def);
    }

    /** Stores a value with the save; {@link #save()} persists it. */
    public void putSetting(String key, String value) {
        SaveGame now = saveGame();
        Map<String, String> settings = new LinkedHashMap<>(now.settings());
        settings.put(key, value);
        adoptSave(new SaveGame(now.topics(), now.skills(), now.items(), now.streak(), settings));
    }

    /** The player's calendar day; fixed in probes, so their pictures do not depend on the date. */
    public LocalDate day() {
        return probing ? LocalDate.of(2026, 12, 14) : LocalDate.now();
    }

    /** The daily plan (spec 9.6 S18). */
    public RepeatScheduler.Dose today() {
        return scheduler().plan(day(), saveGame());
    }

    /** Whether the review and the new step of the day are finished. */
    public boolean dayDone() {
        return scheduler().completedOn(day());
    }

    /** Whether a block ({@code rep} or {@code step}) of today's plan is finished. */
    public boolean blockDone(String block) {
        return day().toString().equals(setting("today." + block, ""));
    }

    /** Closes a block of today's plan; the streak grows once nothing but the bonus blocks is left. */
    public void closeBlock(String block) {
        LocalDate day = day();
        putSetting("today." + block, day.toString());
        RepeatScheduler scheduler = scheduler();
        RepeatScheduler.Dose dose = scheduler.plan(day, saveGame());
        boolean reviews = blockDone("rep") || dose.repetitions().isEmpty() && dose.refresher().isEmpty();
        boolean step = blockDone("step") || dose.newStep().isEmpty();
        if (reviews && step && !scheduler.completedOn(day)) {
            adoptSave(scheduler.completeDose(saveGame(), day));
        }
    }

    /** Average mastery of a sector as shown to the player: an overdue topic counts one level less. */
    public double sectorMastery(Sector sector) {
        RepeatScheduler scheduler = scheduler();
        return Arrays.stream(Topic.values()).filter(t -> t.sector() == sector)
                .mapToInt(t -> scheduler.shownLevel(t.name(), mastery(t.name()).level(), day())).average().orElse(0);
    }

    /** Whether a completion run of the topic has been finished (the rung before the execution). */
    public boolean completed(String topic) {
        return !setting("complete." + topic, "").isEmpty();
    }

    /** The forgetting model over the current save. */
    public RepeatScheduler scheduler() {
        return new RepeatScheduler(GeneratorRegistry.sortingYard(), saveGame());
    }

    /**
     * Feeds a finished prediction or execution into the forgetting model (spec 9.6 S07): its mistakes return
     * in the daily plan. Topics whose practice is still locked have no generated repetition yet.
     */
    public void recordPlay(String topic, boolean flawless, LocalDate today) {
        SaveGame now = saveGame();
        if (!GeneratorRegistry.sortingYard().hasTopic(topic) || !AdaptiveEngine.unlocked(topic, now.topics())) {
            return;
        }
        RepeatScheduler scheduler = new RepeatScheduler(GeneratorRegistry.sortingYard(), now);
        if (!flawless) {
            scheduler.recordAnswer(topic, GeneratorRegistry.decisionType(topic), null, false);
        }
        scheduler.reviewToday(topic, flawless, today, false);
        adoptSave(scheduler.store(now));
    }

    /** The whole save as one line of text (spec 9.6 S16): progress, mastery, settings and workshop answers. */
    public String saveCode() {
        Map<String, String> all = new LinkedHashMap<>(progress.toMap());
        all.putAll(saveGame().toMap());
        all.put("volume", Float.toString(volume));
        all.put("haptics", Boolean.toString(hapticsEnabled));
        all.put("reducedMotion", Boolean.toString(reducedMotion));
        all.put("explanations", Boolean.toString(explanations));
        all.put("music", Boolean.toString(music));
        all.put("puzzle.seed", Long.toString(puzzleSeed()));
        for (Map.Entry<String, ?> e : prefs.get().entrySet()) {
            if (workshopKey(e.getKey())) {
                all.put(e.getKey(), String.valueOf(e.getValue()));
            }
        }
        return SaveCode.encode(all);
    }

    /**
     * Replaces the current save by the one in {@code code}.
     *
     * @throws RuntimeException if the code is damaged; the current save is untouched then
     */
    public void loadSaveCode(String code) {
        Map<String, String> all = SaveCode.decode(code);
        Progress newProgress = Progress.fromMap(all);
        SaveGame newSave = SaveGame.fromMap(all, LocalDate.now());
        float newVolume = Float.parseFloat(all.getOrDefault("volume", Float.toString(volume)));
        long seed = Long.parseLong(all.getOrDefault("puzzle.seed", Long.toString(puzzleSeed())));
        prefs.clear();
        for (Map.Entry<String, String> e : all.entrySet()) {
            if (workshopKey(e.getKey())) {
                if (e.getKey().endsWith("stage") || e.getKey().contains("fails")) {
                    prefs.putInteger(e.getKey(), Integer.parseInt(e.getValue()));
                } else {
                    prefs.putString(e.getKey(), e.getValue());
                }
            }
        }
        prefs.putLong("puzzle.seed", seed);
        progress = newProgress;
        adoptSave(newSave);
        setVolume(newVolume);
        setHapticsEnabled(Boolean.parseBoolean(all.getOrDefault("haptics", "true")));
        setReducedMotion(Boolean.parseBoolean(all.getOrDefault("reducedMotion", "false")));
        setExplanations(Boolean.parseBoolean(all.getOrDefault("explanations", "false")));
        setMusic(Boolean.parseBoolean(all.getOrDefault("music", "true")));
        setLang(Lang.fromCode(newSave.settings().getOrDefault("lang", lang.code()), lang));
        save();
    }

    /**
     * Replaces the save with the practice session's result (updated skill, coverage and
     * streak); call {@link #save()} afterwards to persist it.
     */
    public void adoptSave(SaveGame save) {
        mastery.clear();
        for (TopicMastery t : save.topics().values()) {
            mastery.put(t.topic(), new MasteryTracker(t));
        }
        loaded = save;
    }

    /**
     * Stable per-install puzzle seed (spec 4.7: the player's own input always comes from
     * the same seed); generated once and then stored.
     */
    public long puzzleSeed() {
        if (probing) {
            return 1;
        }
        long seed = prefs.getLong("puzzle.seed", Long.MIN_VALUE);
        if (seed == Long.MIN_VALUE) {
            seed = (System.currentTimeMillis() ^ 0x9E3779B97F4A7C15L) & Long.MAX_VALUE;
            prefs.putLong("puzzle.seed", seed);
            prefs.flush();
        }
        return seed;
    }

    /** An integer preference (workshop progress, per-puzzle keys). */
    public int prefInt(String key, int def) {
        return prefs.getInteger(key, def);
    }

    /** Stores an integer preference immediately. */
    public void putPrefInt(String key, int value) {
        prefs.putInteger(key, value);
        prefs.flush();
    }

    /** A string preference (workshop answers). */
    public String prefString(String key, String def) {
        return prefs.getString(key, def);
    }

    /** Stores a string preference immediately. */
    public void putPrefString(String key, String value) {
        prefs.putString(key, value);
        prefs.flush();
    }

    @Override
    public void dispose() {
        plates.dispose();
        for (BitmapFont f : new BitmapFont[] {small, body, heading, large, title, mono}) {
            f.dispose();
        }
        for (Sound s : sounds.values()) {
            s.dispose();
        }
        for (Sound s : sceneSounds.values()) {
            if (s != null) {
                s.dispose();
            }
        }
        for (Texture t : textures.values()) {
            if (t != null) {
                t.dispose();
            }
        }
    }
}
