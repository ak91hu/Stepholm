package codeworld.audio.music;

/**
 * Platform-independent adaptive music logic (spec 8A.2, 8A.4). Turns game events into a
 * sample-accurate {@link MixPlan}:
 * <ul>
 *   <li>layer changes start on the next bar line with a one-bar equal-power crossfade;</li>
 *   <li>a world-state raise plays the {@code worldstate} stinger and fades the new layer in over two
 *       bars from the next four-bar phrase line;</li>
 *   <li>stingers start on the next beat and duck the music by 4 dB (150 ms down, 600 ms back after the
 *       last overlapping stinger ends);</li>
 *   <li>an open decision ducks L2 and L4 by 6 dB within 400 ms, restored over 600 ms after the answer.</li>
 * </ul>
 * Positions are absolute samples of the looping music. Grid lines repeat every {@code loopSamples};
 * inside a loop the k-th line lies at {@code round(k × unit seconds × sample rate)}, exactly where the
 * synthesis ({@code tools/audio/music.py}) places its notes.
 */
public final class MusicDirector {

    /** Gain used for a silent layer. */
    public static final double SILENT = -96.0;
    /** Phrase length in bars. */
    public static final int PHRASE_BARS = 4;
    /** Decision duck of L2 and L4 in dB. */
    public static final double DECISION_DUCK = -6.0;

    /** Music-bus duck under a stinger in dB. */
    public static final double STINGER_DUCK = -4.0;

    private static final int[] DECISION_LAYERS = {2, 4};

    private final MusicData data;
    private final MusicData.Theme theme;
    private final MixPlan plan = new MixPlan();
    private final double[] gains = new double[MusicData.LAYERS];
    private MusicData.Profile profile;
    private int worldState;
    private boolean betweenTasks;
    private boolean decisionOpen;
    private MixPlan.Ramp stingerRelease;

    public MusicDirector(MusicData data, int sector, int worldState, String profileId) {
        this(data, data.theme(sector), worldState, profileId);
    }

    /**
     * Creates a director for an explicit theme; {@code data.menuTheme()} drives the menu and
     * sector-map music (spec 8A.4, Szabad profile) so stingers stay on its beat grid.
     */
    public MusicDirector(MusicData data, MusicData.Theme theme, int worldState, String profileId) {
        this.data = data;
        this.theme = theme;
        this.worldState = clampState(worldState);
        this.profile = data.profile(profileId);
        for (int l = 0; l < MusicData.LAYERS; l++) {
            gains[l] = target(l);
        }
    }

    public MixPlan plan() {
        return plan;
    }

    /** Current target gain of layer {@code l}. */
    public double gain(int layer) {
        return gains[layer];
    }

    public int worldState() {
        return worldState;
    }

    /** Whether a decision is open (L2 and L4 ducked). */
    public boolean decisionOpen() {
        return decisionOpen;
    }

    /** Length of the music loop in samples. */
    public long loopSamples() {
        return theme.loopSamples();
    }

    /** Sample position of absolute beat {@code i} (beat 0 = start of the first loop). */
    public long beatLine(long i) {
        return line(i, (long) theme.loopBars() * theme.beatsPerBar(), theme.beatSeconds());
    }

    /** Sample position of absolute bar {@code i} (bar 0 = start of the first loop). */
    public long barLine(long i) {
        return line(i, theme.loopBars(), theme.barSeconds());
    }

    /** First beat line at or after {@code at}. */
    public long nextBeat(long at) {
        return beatLine(firstBeat(at));
    }

    /** First bar line at or after {@code at}. */
    public long nextBar(long at) {
        return barLine(firstBar(at));
    }

    /** First phrase line (every {@link #PHRASE_BARS} bars from the loop start) at or after {@code at}. */
    public long nextPhrase(long at) {
        return barLine(Math.floorDiv(firstBar(at) + PHRASE_BARS - 1, PHRASE_BARS) * PHRASE_BARS);
    }

    public long ms(double ms) {
        return Math.round(ms / 1000.0 * data.sampleRate());
    }

    /** Switches the mode profile; changes start on the next bar line, one-bar crossfade. */
    public void setProfile(String profileId, long at) {
        profile = data.profile(profileId);
        retargetFromBar(firstBar(at), 1);
    }

    /** Between-task phase of the Focus profile (L2 audible only between tasks). */
    public void setBetweenTasks(boolean between, long at) {
        betweenTasks = between;
        retargetFromBar(firstBar(at), 1);
    }

    /** New world state; a raise is announced by a stinger and fades in on the next phrase line. */
    public void setWorldState(int state, long at) {
        int s = clampState(state);
        if (s == worldState) {
            return;
        }
        boolean raise = s > worldState;
        worldState = s;
        if (raise) {
            stinger("worldstate", at);
            retargetFromBar(Math.floorDiv(firstBar(at) + PHRASE_BARS - 1, PHRASE_BARS) * PHRASE_BARS, 2);
        } else {
            retargetFromBar(firstBar(at), 1);
        }
    }

    /** A decision opens: L2 and L4 duck by 6 dB within 400 ms. A second open is ignored. */
    public void decisionOpened(long at) {
        if (decisionOpen) {
            return;
        }
        decisionOpen = true;
        duckRamps(at, ms(400));
    }

    /** The answer is given: L2 and L4 return over 600 ms. Ignored without an open decision. */
    public void decisionClosed(long at) {
        if (!decisionOpen) {
            return;
        }
        decisionOpen = false;
        duckRamps(at, ms(600));
    }

    /**
     * Plays a stinger on the next beat and ducks the music bus by 4 dB for its rendered length. An
     * overlapping stinger ducks from the current gain and moves the release to the later end.
     * Returns its start.
     */
    public long stinger(String id, long at) {
        long start = nextBeat(at);
        long end = start + data.stingerSamples(id);
        double from = plan.gainDb("music", start, 0);
        MixPlan.Ramp previous = stingerRelease;
        if (previous != null && start < previous.end()) {
            plan.remove(previous);
            if (start > previous.start()) {
                plan.add(new MixPlan.Ramp("music", previous.start(), start - previous.start(), previous.fromDb(), from));
            }
            end = Math.max(end, previous.start());
        }
        plan.add(new MixPlan.Cue(id, start));
        if (from != STINGER_DUCK) {
            plan.add(new MixPlan.Ramp("music", start, ms(150), from, STINGER_DUCK));
        }
        stingerRelease = new MixPlan.Ramp("music", end, ms(600), STINGER_DUCK, 0);
        plan.add(stingerRelease);
        return start;
    }

    private void duckRamps(long at, long length) {
        for (int l : DECISION_LAYERS) {
            double t = target(l);
            if (t != gains[l]) {
                plan.add(new MixPlan.Ramp("L" + l, at, length, gains[l], t));
                gains[l] = t;
            }
        }
    }

    private void retargetFromBar(long bar, int fadeBars) {
        long start = barLine(bar);
        long fade = barLine(bar + fadeBars) - start;
        for (int l = 0; l < MusicData.LAYERS; l++) {
            double t = target(l);
            if (t != gains[l]) {
                plan.add(new MixPlan.Ramp("L" + l, start, fade, gains[l], t, MixPlan.Curve.EQUAL_POWER));
                gains[l] = t;
            }
        }
    }

    /** Target gain of a layer under the current profile, world state, phase and decision duck. */
    double target(int l) {
        double g = baseTarget(l);
        if (decisionOpen && g != SILENT && (l == 2 || l == 4)) {
            return g + DECISION_DUCK;
        }
        return g;
    }

    private double baseTarget(int l) {
        if (l >= worldState) {
            return SILENT;
        }
        if (profile.betweenTasks().contains(l)) {
            return betweenTasks ? 0 : SILENT;
        }
        if (profile.allUnlocked()) {
            return profile.gains().getOrDefault(l, 0.0);
        }
        Double g = profile.gains().get(l);
        return g == null ? SILENT : g;
    }

    private long firstBeat(long at) {
        return first(at, (long) theme.loopBars() * theme.beatsPerBar(), theme.beatSeconds());
    }

    private long firstBar(long at) {
        return first(at, theme.loopBars(), theme.barSeconds());
    }

    /** Absolute line {@code i} of a grid with {@code perLoop} lines of {@code unitSeconds} per loop. */
    private long line(long i, long perLoop, double unitSeconds) {
        long k = Math.floorMod(i, perLoop);
        return Math.floorDiv(i, perLoop) * theme.loopSamples() + Math.round(k * unitSeconds * data.sampleRate());
    }

    /** Smallest absolute line index whose position is at or after {@code at}. */
    private long first(long at, long perLoop, double unitSeconds) {
        long loops = Math.floorDiv(at, theme.loopSamples());
        long within = at - loops * theme.loopSamples();
        long k = Math.max(0, (long) Math.floor(within / (unitSeconds * data.sampleRate())) - 1);
        while (Math.round(k * unitSeconds * data.sampleRate()) < within) {
            k++;
        }
        return loops * perLoop + k;
    }

    private static int clampState(int s) {
        return Math.max(1, Math.min(5, s));
    }
}
