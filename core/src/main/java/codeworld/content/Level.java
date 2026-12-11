package codeworld.content;

import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.curriculum.Topic;
import codeworld.game.LevelSession;
import codeworld.game.Mode;
import java.util.ArrayList;
import java.util.List;

/**
 * A playable level: topic, algorithm (CLRS identifier, resolved through an {@link AlgorithmRegistry}),
 * typed input, seed and available modes. Texts come from the i18n keys {@code level.<id>.title} and
 * {@code level.<id>.goal}.
 */
public record Level(String id, Topic topic, String algorithmId, LevelInput levelInput, long seed, List<Mode> modes) {

    public Level {
        modes = List.copyOf(modes);
    }

    /** Initial main array of the run (empty for inputs that are not a single array). */
    public int[] input() {
        return levelInput.values();
    }

    public String titleKey() {
        return "level." + id + ".title";
    }

    public String goalKey() {
        return "level." + id + ".goal";
    }

    /** True when this is the textbook (golden) input. */
    public boolean textbook() {
        return seed == 0;
    }

    /** The level's algorithm in the standard registry. */
    public PlayableAlgorithm algorithm() {
        return AlgorithmRegistry.standard().get(algorithmId);
    }

    public Trace trace() {
        return trace(AlgorithmRegistry.standard());
    }

    /** Trace of the level's algorithm from {@code registry} on the level input and seed. */
    public Trace trace(AlgorithmRegistry registry) {
        return registry.get(algorithmId).run(levelInput, seed);
    }

    /**
     * Predict-mode questions of INSERTION-SORT: the key position in every round, plus the first
     * shift-or-stop question of the round with the most shifts (for the textbook input: 5 + 1 = 6 questions).
     */
    public static List<DecisionPoint> questions(Trace trace) {
        List<DecisionPoint> result = new ArrayList<>();
        DecisionPoint bestFirstCompare = null;
        int bestShifts = -1;
        List<DecisionPoint> ds = trace.decisions();
        for (int k = 0; k < ds.size(); k++) {
            DecisionPoint d = ds.get(k);
            if (d.kind() != DecisionKind.INSERT_POSITION) {
                continue;
            }
            int end = trace.size();
            for (int m = k + 1; m < ds.size(); m++) {
                if (ds.get(m).kind() == DecisionKind.INSERT_POSITION) {
                    end = ds.get(m).stepIndex();
                    break;
                }
            }
            int shifts = 0;
            for (int s = d.stepIndex(); s < end; s++) {
                if (trace.step(s) instanceof Step.Write) {
                    shifts++;
                }
            }
            if (shifts > bestShifts && k + 1 < ds.size() && ds.get(k + 1).kind() == DecisionKind.SHIFT_OR_STOP) {
                bestShifts = shifts;
                bestFirstCompare = ds.get(k + 1);
            }
        }
        for (DecisionPoint d : ds) {
            if (d.kind() == DecisionKind.INSERT_POSITION || d == bestFirstCompare) {
                result.add(d);
            }
        }
        return result;
    }

    /** A new session of this level in {@code mode}, with the standard registry. */
    public LevelSession session(Mode mode) {
        return session(mode, AlgorithmRegistry.standard());
    }

    /** A new session of this level in {@code mode}; the algorithm and its question selection come from {@code registry}. */
    public LevelSession session(Mode mode, AlgorithmRegistry registry) {
        Trace t = trace(registry);
        return new LevelSession(id, t, mode, registry.get(algorithmId).questions().select(t), seed);
    }
}
