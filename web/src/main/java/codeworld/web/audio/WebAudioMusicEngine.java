package codeworld.web.audio;

import codeworld.audio.music.MixPlan;
import codeworld.audio.music.MusicData;
import codeworld.audio.music.MusicDirector;
import codeworld.gdx.audio.AutomationEvent;
import codeworld.gdx.audio.Mp3Calibration;
import codeworld.gdx.audio.MusicEngine;
import codeworld.gdx.audio.PlanEvaluator;
import codeworld.gdx.audio.SceneSounds;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.teavm.jso.JSObject;

/**
 * Web engine (spec 8A.6, Web Audio): one {@code AudioBufferSourceNode} per stem with a
 * common {@code start(when)}, {@code loopStart}/{@code loopEnd} in seconds converted from
 * the manifest samples (4096 turned-around padding on both ends plus the measured MP3
 * offset), a gain node per rendered layer and one music-bus gain node. Both curve shapes
 * ride {@code setValueCurveAtTime}.
 *
 * <p>Voice mapping ({@link SceneSounds}): a recorded sector plays the bed of its world state
 * (the music bus) plus the L2 melody stem and its ambience; the menu and the other sectors
 * play their single full-mix file as the bed. Files are fetched when their theme starts, and
 * the buffers of the previous theme are dropped. Economy mode
 * ({@code deviceMemory < 4} or iOS) plays the bed only and ducks the whole music by
 * −3 dB while a decision is open. Nothing starts before the first user gesture (S01):
 * the context resumes on pointer/key, and pending themes wait for it.
 *
 * <p>A wrong answer never reaches this engine: the screens only forward correct-answer
 * stingers, so there is no punitive music cue.
 */
public final class WebAudioMusicEngine implements MusicEngine {

    /** Buffer rate of the release MP3s and the engine's sample clock. */
    public static final int SAMPLE_RATE = 48_000;

    private static final String CALIB = "calib_impulse";
    private static final String BASE = "assets/audio/web/";
    private static final double LEAD = 0.15;
    /** Length of every ambience loop (tools/audio). */
    private static final double AMBIENCE_SECONDS = 60;

    private final MusicData data;
    private final boolean economy;

    private MusicDirector director;
    private String themeKey = "";
    private long themeStart;
    private final double[] initialGains = new double[MusicData.LAYERS];
    private int lastBedState = -1;
    private boolean startRequested;

    private JSObject ctx;
    private JSObject bus;
    private JSObject volume;
    /** Gain of the ambience, beside the music bus: it stays when the music is switched off. */
    private JSObject ambienceGain;
    private float ambienceVolume = 1f;
    private JSObject l2gain;
    private final Map<String, JSObject> bufs = new HashMap<>();
    private final java.util.Set<String> pending = new java.util.LinkedHashSet<>();
    private final List<MixPlan.Ramp> scheduledRamps = new ArrayList<>();
    private int cuesScheduled;
    private int mp3Offset;
    private boolean calibMeasured;
    private float musicVolume = 1f;

    private final List<BedVoice> beds = new ArrayList<>();
    private boolean l2started;
    private String ambienceId;
    private JSObject ambienceSrc;
    private boolean economyDucked;

    private double startCtxTime;
    private double playedSeconds;
    private double lastTick;
    private boolean graphReady;

    public WebAudioMusicEngine(MusicData data) {
        this.data = data;
        this.economy = JsMusic.economy();
    }

    /** Loop start of a decoded web stem in seconds: wrap padding plus the MP3 offset. */
    public static double loopStartSeconds(int mp3Offset) {
        return (Mp3Calibration.loopStartDecoded(mp3Offset)) / (double) SAMPLE_RATE;
    }

    /** Loop length of {@code loopSamples} music samples in seconds. */
    public static double loopLengthSeconds(long loopSamples) {
        return loopSamples / (double) SAMPLE_RATE;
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
        if (key.equals(themeKey) && director != null) {
            director.setProfile(profileId, sampleNow());
            setWorldState(worldState);
            sync();
            return;
        }
        themeKey = key;
        themeStart = sampleNow();
        scheduledRamps.clear();
        cuesScheduled = 0;
        stopSources();
        l2started = false;
        graphReady = false;
        lastBedState = -1;
        startRequested = true;
        director = sector == null ? new MusicDirector(data, data.menuTheme(), worldState, profileId)
                : new MusicDirector(data, sector, worldState, profileId);
        for (int l = 0; l < MusicData.LAYERS; l++) {
            initialGains[l] = director.gain(l);
        }
        ensureContext();
        requestFiles();
    }

    @Override
    public void setProfile(String profileId) {
        if (director != null) {
            director.setProfile(profileId, sampleNow());
            sync();
        }
    }

    @Override
    public void setWorldState(int worldState) {
        if (director == null || director.worldState() == worldState) {
            return;
        }
        director.setWorldState(worldState, sampleNow());
        sync();
        requestFiles();
    }

    @Override
    public void setBetweenTasks(boolean between) {
        if (director != null) {
            director.setBetweenTasks(between, sampleNow());
            sync();
        }
    }

    @Override
    public void decisionOpened() {
        if (director != null) {
            director.decisionOpened(sampleNow());
            sync();
            if (economy && graphReady && !economyDucked) {
                economyDucked = true;
                double now = JsMusic.currentTime(ctx) + 0.02;
                JsMusic.cancelFrom(JsMusic.gainOf(bus), now);
                JsMusic.setValue(JsMusic.gainOf(bus), ampDb(busDbAt(sampleNow())), (float) now);
                JsMusic.rampTo(JsMusic.gainOf(bus), ampDb(busDbAt(sampleNow()) - 3), now + 0.4);
            }
        }
    }

    @Override
    public void decisionClosed() {
        if (director != null) {
            director.decisionClosed(sampleNow());
            sync();
            if (economy && graphReady && economyDucked) {
                economyDucked = false;
                double now = JsMusic.currentTime(ctx) + 0.02;
                JsMusic.cancelFrom(JsMusic.gainOf(bus), now);
                JsMusic.setValue(JsMusic.gainOf(bus), ampDb(busDbAt(sampleNow()) - 3), (float) now);
                JsMusic.rampTo(JsMusic.gainOf(bus), ampDb(busDbAt(sampleNow())), now + 0.6);
            }
        }
    }

    @Override
    public void playStinger(String id) {
        if (director != null) {
            director.stinger(id, sampleNow());
            sync();
        }
    }

    @Override
    public void setMusicVolume(float volume) {
        musicVolume = Math.max(0f, Math.min(1f, volume));
        if (this.volume != null && ctx != null && "running".equals(JsMusic.state(ctx))) {
            JsMusic.setValue(JsMusic.gainOf(this.volume), musicVolume,
                    JsMusic.currentTime(ctx) + 0.02);
        }
    }

    @Override
    public void setAmbienceVolume(float volume) {
        ambienceVolume = Math.max(0f, Math.min(1f, volume));
        if (ambienceGain != null && ctx != null && "running".equals(JsMusic.state(ctx))) {
            JsMusic.setValue(JsMusic.gainOf(ambienceGain), ambienceVolume, JsMusic.currentTime(ctx) + 0.02);
        }
    }

    @Override
    public void pause() {
        if (ctx != null) {
            JsMusic.suspend(ctx);
        }
    }

    @Override
    public void resume() {
        if (ctx != null) {
            JsMusic.resume(ctx);
        }
    }

    @Override
    public void update(float deltaSeconds) {
        if (ctx == null) {
            return;
        }
        boolean running = "running".equals(JsMusic.state(ctx));
        double now = JsMusic.currentTime(ctx);
        if (running && graphReady) {
            playedSeconds += Math.max(0, now - lastTick);
        }
        lastTick = now;
        pollLoads();
        if (startRequested && running && pending.isEmpty() && allNeededReady()) {
            startRequested = false;
            playTheme(now + LEAD);
        }
        if (graphReady && director.worldState() != lastBedState && bufs.containsKey(bedId(director.worldState()))) {
            maybeSwapBed(director.worldState());
        }
        updateAmbience(now);
    }

    @Override
    public long sampleNow() {
        return themeStart + (long) (playedSeconds * SAMPLE_RATE);
    }

    @Override
    public boolean isRunning() {
        return startRequested || graphReady;
    }

    @Override
    public void dispose() {
        if (ctx != null) {
            JsMusic.close(ctx);
            ctx = null;
        }
        graphReady = false;
    }

    private void ensureContext() {
        if (ctx != null) {
            return;
        }
        ctx = JsMusic.createContext();
        if (ctx == null) {
            return;
        }
        bus = JsMusic.createGain(ctx);
        volume = JsMusic.createGain(ctx);
        JsMusic.connect(bus, volume);
        JsMusic.connect(volume, JsMusic.destination(ctx));
        JsMusic.setValue(JsMusic.gainOf(volume), musicVolume, 0);
        ambienceGain = JsMusic.createGain(ctx);
        JsMusic.connect(ambienceGain, JsMusic.destination(ctx));
        JsMusic.setValue(JsMusic.gainOf(ambienceGain), ambienceVolume, 0);
        l2gain = JsMusic.createGain(ctx);
        JsMusic.connect(l2gain, bus);
        JsMusic.armUnlock(ctx);
        lastTick = JsMusic.currentTime(ctx);
    }

    private boolean fullVoices() {
        return !economy && SceneSounds.layered(themeKey);
    }

    /** Ends the loops of the previous theme and drops its buffers (32 MB each once decoded). */
    private void stopSources() {
        double now = ctx == null ? 0 : JsMusic.currentTime(ctx);
        for (BedVoice v : beds) {
            JsMusic.stopAt(v.src, now + 0.05);
        }
        beds.clear();
        for (String id : new ArrayList<>(bufs.keySet())) {
            if (id.startsWith("mus_") || id.startsWith("stg_")) {
                bufs.remove(id);
                JsMusic.forget(id);
            }
        }
    }

    /** Starts the ambience of the scene once its file is there; a world state or sector change replaces it. */
    private void updateAmbience(double now) {
        String want = director == null ? null : SceneSounds.ambience(themeKey, director.worldState());
        if (ambienceId != null && !ambienceId.equals(want)) {
            JsMusic.stopAt(ambienceSrc, now + 0.05);
            bufs.remove(ambienceId);
            JsMusic.forget(ambienceId);
            ambienceId = null;
        }
        if (want != null && ambienceId == null && calibMeasured && bufs.containsKey(want)) {
            double start = loopStartSeconds(mp3Offset);
            ambienceSrc = JsMusic.startLoop(ctx, ambienceGain, bufs.get(want), now + LEAD, start, start, start + AMBIENCE_SECONDS);
            ambienceId = want;
        }
    }

    private String bedId(int worldState) {
        return SceneSounds.bed(themeKey, worldState);
    }

    private void requestFiles() {
        if (ctx == null) {
            return;
        }
        List<String> ids = new ArrayList<>();
        ids.add(CALIB);
        ids.add(bedId(director.worldState()));
        if (fullVoices()) {
            ids.add(SceneSounds.stem(themeKey, 2));
        }
        for (String cue : SceneSounds.CUES) {
            ids.add(SceneSounds.cue(themeKey, cue));
        }
        String around = SceneSounds.ambience(themeKey, director.worldState());
        if (around != null) {
            ids.add(around);
        }
        for (String id : ids) {
            if (!bufs.containsKey(id) && !pending.contains(id)) {
                pending.add(id);
                JsMusic.fetchDecode(ctx, id, BASE + id + ".mp3");
            }
        }
    }

    private void pollLoads() {
        if (pending.isEmpty()) {
            return;
        }
        List<String> done = new ArrayList<>();
        for (String id : pending) {
            int st = JsMusic.status(id);
            if (st == 1) {
                bufs.put(id, JsMusic.take(id));
                if (id.equals(CALIB)) {
                    mp3Offset = Mp3Calibration.offsetOfPeak(JsMusic.peak(bufs.get(id)));
                    calibMeasured = true;
                }
                done.add(id);
            } else if (st == 2) {
                done.add(id);
            }
        }
        pending.removeAll(done);
    }

    private boolean allNeededReady() {
        if (!calibMeasured) {
            return false;
        }
        if (!bufs.containsKey(bedId(director.worldState()))) {
            return false;
        }
        return !fullVoices() || bufs.containsKey(SceneSounds.stem(themeKey, 2));
    }

    private void playTheme(double when) {
        startCtxTime = when;
        playedSeconds = 0;
        lastTick = JsMusic.currentTime(ctx);
        lastBedState = director.worldState();
        double loopStart = loopStartSeconds(mp3Offset);
        long loopSamples = loopSamples();
        double loopEnd = loopStart + loopLengthSeconds(loopSamples);
        JSObject bedGain = JsMusic.createGain(ctx);
        JsMusic.connect(bedGain, bus);
        JsMusic.setValue(JsMusic.gainOf(bedGain), 1f, when);
        JSObject src = JsMusic.startLoop(ctx, bedGain, bufs.get(bedId(lastBedState)), when, loopStart,
                loopStart, loopEnd);
        beds.add(new BedVoice(src, bedGain));
        if (fullVoices()) {
            JSObject l2src = JsMusic.startLoop(ctx, l2gain, bufs.get(SceneSounds.stem(themeKey, 2)), when, loopStart,
                    loopStart, loopEnd);
            l2started = true;
            JsMusic.setValue(JsMusic.gainOf(l2gain), 1f, when);
            beds.add(new BedVoice(l2src, null));
        }
        graphReady = true;
        sync();
    }

    private void maybeSwapBed(int worldState) {
        long phrase = director.nextPhrase(sampleNow());
        double when = toCtxTime(phrase);
        double bars2 = 2 * barSeconds();
        lastBedState = worldState;
        double loopStart = loopStartSeconds(mp3Offset);
        double loopEnd = loopStart + loopLengthSeconds(loopSamples());
        JSObject bedGain = JsMusic.createGain(ctx);
        JsMusic.connect(bedGain, bus);
        JsMusic.setValue(JsMusic.gainOf(bedGain), 0f, when);
        float[] in = PlanEvaluator.toValueCurve(
                new AutomationEvent("bed", 0, 1, codeworld.audio.music.MusicDirector.SILENT, 0,
                        MixPlan.Curve.EQUAL_POWER),
                64);
        JsMusic.setCurve(JsMusic.gainOf(bedGain), in, when, bars2);
        JSObject src = JsMusic.startLoop(ctx, bedGain, bufs.get(bedId(worldState)), when, loopStart, loopStart,
                loopEnd);
        BedVoice old = beds.set(0, new BedVoice(src, bedGain));
        float[] out = PlanEvaluator.toValueCurve(
                new AutomationEvent("bed", 0, 1, 0, codeworld.audio.music.MusicDirector.SILENT,
                        MixPlan.Curve.EQUAL_POWER),
                64);
        JsMusic.setCurve(JsMusic.gainOf(old.gain), out, when, bars2);
        JsMusic.stopAt(old.src, when + bars2 + 0.05);
    }

    private double barSeconds() {
        MusicData.Theme theme = themeKey.equals(SceneSounds.MENU) ? data.menuTheme()
                : data.theme(Integer.parseInt(themeKey.substring("sector:".length())));
        return theme.barSeconds();
    }

    private long loopSamples() {
        MusicData.Theme theme = themeKey.equals(SceneSounds.MENU) ? data.menuTheme()
                : data.theme(Integer.parseInt(themeKey.substring("sector:".length())));
        return theme.loopSamples();
    }

    private double toCtxTime(long sample) {
        return startCtxTime + (sample - themeStart) / (double) SAMPLE_RATE;
    }

    private double busDbAt(long sample) {
        List<AutomationEvent> events = PlanEvaluator.events(director.plan());
        return PlanEvaluator.gainDb(events, "music", sample, 0);
    }

    private void sync() {
        if (!graphReady || director == null) {
            return;
        }
        List<MixPlan.Ramp> all = director.plan().ramps();
        boolean musicRemoved = false;
        for (MixPlan.Ramp r : scheduledRamps) {
            if (!all.contains(r) && r.target().equals("music")) {
                musicRemoved = true;
            }
        }
        scheduledRamps.retainAll(all);
        double now = JsMusic.currentTime(ctx) + 0.02;
        if (musicRemoved) {
            JsMusic.cancelFrom(JsMusic.gainOf(bus), now);
            JsMusic.setValue(JsMusic.gainOf(bus), ampDb(busDbAt(sampleNow())), (float) now);
        }
        for (MixPlan.Ramp r : all) {
            if (scheduledRamps.contains(r)) {
                continue;
            }
            scheduleRamp(r, now);
            scheduledRamps.add(r);
        }
        List<MixPlan.Cue> cues = director.plan().cues();
        while (cuesScheduled < cues.size()) {
            scheduleCue(cues.get(cuesScheduled));
            cuesScheduled++;
        }
    }

    private void scheduleRamp(MixPlan.Ramp r, double now) {
        JSObject param = null;
        if (r.target().equals("music")) {
            param = JsMusic.gainOf(bus);
        } else if (r.target().equals("L2") && l2started) {
            param = JsMusic.gainOf(l2gain);
        }
        if (param == null) {
            return;
        }
        double when = Math.max(toCtxTime(r.start()), now);
        double fromDb = when <= toCtxTime(r.start()) + 1e-9 ? r.fromDb()
                : PlanEvaluator.gainDb(PlanEvaluator.events(director.plan()), r.target(), sampleNow(),
                        initialOf(r.target()));
        float[] curve = PlanEvaluator.toValueCurve(
                new AutomationEvent(r.target(), 0, 1, fromDb, r.toDb(), r.curve()),
                Math.min(512, Math.max(2, (int) (r.length() / 128))));
        JsMusic.setValue(param, ampDb(fromDb), when);
        JsMusic.setCurve(param, curve, when, Math.max(0.01, r.length() / (double) SAMPLE_RATE));
    }

    private void scheduleCue(MixPlan.Cue cue) {
        JSObject buf = bufs.get(SceneSounds.cue(themeKey, cue.id()));
        if (buf == null) {
            return;
        }
        double when = Math.max(toCtxTime(cue.start()), JsMusic.currentTime(ctx) + 0.02);
        JsMusic.startOnce(ctx, bus, buf, when);
    }

    private double initialOf(String target) {
        if (target.equals("music")) {
            return 0;
        }
        try {
            return initialGains[Integer.parseInt(target.substring(1))];
        } catch (NumberFormatException | IndexOutOfBoundsException e) {
            return codeworld.audio.music.MusicDirector.SILENT;
        }
    }

    private static float ampDb(double db) {
        return db <= codeworld.audio.music.MusicDirector.SILENT ? 0 : (float) Math.pow(10, db / 20);
    }

    private static final class BedVoice {
        final JSObject src;
        final JSObject gain;

        BedVoice(JSObject src, JSObject gain) {
            this.src = src;
            this.gain = gain;
        }
    }
}
