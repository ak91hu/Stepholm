package codeworld.audio.music;

import codeworld.util.Json;
import codeworld.util.Resources;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Mode profiles and sector themes from {@code audio/music_profiles.json}. */
public final class MusicData {

    /** Number of music layers L0–L4. */
    public static final int LAYERS = 5;

    /** A mode profile; {@code gains} holds the dB offset of the listed layers. */
    public record Profile(String id, List<String> modes, boolean allUnlocked, Map<Integer, Double> gains,
                          List<Integer> betweenTasks) {
    }

    /**
     * Tempo and metre of a sector theme. {@code bpm} counts quarter notes; the beat lasts
     * {@code beatQuarters} quarter notes (6/8: a dotted quarter, 1.5), as in {@code tools/audio/music.py}.
     * The loop is {@code loopBars} bars and exactly {@code loopSamples} samples long, as rendered.
     */
    public record Theme(int sector, int bpm, String meter, int beatsPerBar, double beatQuarters, double loopSeconds,
                        int loopBars, long loopSamples) {

        /** Length of one beat in seconds. */
        public double beatSeconds() {
            return 60.0 / bpm * beatQuarters;
        }

        /** Length of one bar in seconds. */
        public double barSeconds() {
            return beatSeconds() * beatsPerBar;
        }
    }

    private final int sampleRate;
    private final List<Profile> profiles;
    private final List<Theme> themes;
    private final Theme menuTheme;
    private final Map<String, Long> stingerSamples;

    private MusicData(int sampleRate, List<Profile> profiles, List<Theme> themes, Theme menuTheme,
            Map<String, Long> stingerSamples) {
        this.sampleRate = sampleRate;
        this.profiles = List.copyOf(profiles);
        this.themes = List.copyOf(themes);
        this.menuTheme = menuTheme;
        this.stingerSamples = Map.copyOf(stingerSamples);
    }

    public static MusicData load() {
        return parse(Resources.text("audio/music_profiles.json"));
    }

    @SuppressWarnings("unchecked")
    public static MusicData parse(String json) {
        Map<String, Object> root = Json.object(json);
        List<Profile> ps = new ArrayList<>();
        for (Object o : (List<Object>) root.get("profiles")) {
            Map<String, Object> p = (Map<String, Object>) o;
            Map<Integer, Double> gains = new LinkedHashMap<>();
            ((Map<String, Object>) p.get("layers")).forEach((k, v) -> gains.put(layer(k), (Double) v));
            List<Integer> between = new ArrayList<>();
            for (Object b : (List<Object>) p.get("betweenTasks")) {
                between.add(layer((String) b));
            }
            List<String> modes = new ArrayList<>();
            for (Object m : (List<Object>) p.get("modes")) {
                modes.add((String) m);
            }
            ps.add(new Profile((String) p.get("id"), modes, (Boolean) p.get("allUnlocked"), gains, between));
        }
        List<Theme> ts = new ArrayList<>();
        for (Object o : (List<Object>) root.get("sectors")) {
            ts.add(readTheme((Map<String, Object>) o));
        }
        Theme menu = readTheme((Map<String, Object>) root.get("menu"));
        Map<String, Long> stingers = new LinkedHashMap<>();
        ((Map<String, Object>) root.get("stingerSamples")).forEach((k, v) -> stingers.put(k, ((Double) v).longValue()));
        return new MusicData(((Double) root.get("sampleRate")).intValue(), ps, ts, menu, stingers);
    }

    private static Theme readTheme(Map<String, Object> t) {
        return new Theme(((Double) t.get("sector")).intValue(), ((Double) t.get("bpm")).intValue(),
                (String) t.get("meter"), ((Double) t.get("beatsPerBar")).intValue(), (Double) t.get("beatQuarters"),
                (Double) t.get("loopSeconds"), ((Double) t.get("loopBars")).intValue(),
                ((Double) t.get("loopSamples")).longValue());
    }

    private static int layer(String name) {
        return Integer.parseInt(name.substring(1));
    }

    public int sampleRate() {
        return sampleRate;
    }

    public List<Profile> profiles() {
        return profiles;
    }

    public Profile profile(String id) {
        for (Profile p : profiles) {
            if (p.id().equals(id)) {
                return p;
            }
        }
        throw new IllegalArgumentException("Unknown profile: " + id);
    }

    /** Profile used by a game mode name (e.g. PREDICT → FOCUS). */
    public Profile profileForMode(String mode) {
        for (Profile p : profiles) {
            if (p.modes().contains(mode)) {
                return p;
            }
        }
        throw new IllegalArgumentException("No profile for mode: " + mode);
    }

    public Theme theme(int sector) {
        for (Theme t : themes) {
            if (t.sector() == sector) {
                return t;
            }
        }
        throw new IllegalArgumentException("No theme for sector " + sector);
    }

    public List<Theme> themes() {
        return themes;
    }

    /** The menu and sector-map theme (spec 8A.4, Szabad profile): loop length and beat grid. */
    public Theme menuTheme() {
        return menuTheme;
    }

    /** Rendered length of a stinger in samples. */
    public long stingerSamples(String id) {
        Long n = stingerSamples.get(id);
        if (n == null) {
            throw new IllegalArgumentException("Unknown stinger: " + id);
        }
        return n;
    }
}
