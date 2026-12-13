package codeworld.gdx;

import codeworld.audio.SfxCatalog;
import codeworld.audio.SfxRecipe;
import codeworld.game.Progress;
import codeworld.gdx.ui.Palette;
import codeworld.gdx.ui.SkinFactory;
import codeworld.gdx.ui.Tokens;
import codeworld.i18n.Lang;
import codeworld.i18n.Msg;
import codeworld.i18n.Pseudo;
import codeworld.learn.MasteryTracker;
import codeworld.learn.SaveGame;
import codeworld.learn.TopicMastery;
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
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Shared resources of the running game: fonts, sounds, textures, texts, settings and saves. */
public final class Services implements Disposable {

    private static final String PREFS = "codeworld";

    public final Palette palette = new Palette();
    public final BitmapFont small;
    public final BitmapFont body;
    public final BitmapFont heading;
    public final BitmapFont large;
    public final BitmapFont title;
    public final BitmapFont mono;
    private final Map<String, Sound> sounds = new HashMap<>();
    private final Map<String, Texture> textures = new HashMap<>();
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
    /** Platform-reported system-bar and cutout insets, in screen pixels. */
    private final DisplayState display;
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
        small = font("inter-20");
        body = font("inter-26");
        heading = font("inter-34");
        large = font("inter-52");
        title = font("anton-96");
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
     * Lazily loaded texture, or null if the file does not exist. PNG files with straight alpha
     * (the object sprites) are converted to premultiplied alpha on load; the batch blends premultiplied.
     */
    public Texture texture(String path) {
        if (textures.containsKey(path)) {
            return textures.get(path);
        }
        FileHandle f = Gdx.files.internal(path);
        Texture t = null;
        if (f.exists()) {
            Pixmap pm = new Pixmap(f);
            if (path.endsWith(".png")) {
                SkinFactory.premultiply(pm);
            }
            t = new Texture(pm, true);
            pm.dispose();
            t.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
            t.setWrap(Texture.TextureWrap.ClampToEdge, Texture.TextureWrap.ClampToEdge);
        }
        textures.put(path, t);
        return t;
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

    /** Current save content: mastery levels and coverage plus skills, items and streak. */
    public SaveGame saveGame() {
        Map<String, TopicMastery> topics = new LinkedHashMap<>();
        mastery.forEach((k, v) -> topics.put(k, v.snapshot()));
        return new SaveGame(topics, loaded.skills(), loaded.items(), loaded.streak(),
                Map.of("lang", lang.code()));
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
        for (BitmapFont f : new BitmapFont[] {small, body, heading, large, title, mono}) {
            f.dispose();
        }
        for (Sound s : sounds.values()) {
            s.dispose();
        }
        for (Texture t : textures.values()) {
            if (t != null) {
                t.dispose();
            }
        }
    }
}
