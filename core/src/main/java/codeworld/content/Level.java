package codeworld.content;

import codeworld.algo.heap.PriorityQueue;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.curriculum.Topic;
import codeworld.game.ChallengeProfile;
import codeworld.game.ChallengeSession;
import codeworld.game.CostTable;
import codeworld.game.LevelSession;
import codeworld.game.Mode;
import codeworld.game.OpKind;
import codeworld.game.PlayerAction;
import codeworld.learn.BuggyModel;
import codeworld.learn.BstBuggyModels;
import codeworld.learn.HashBuggyModels;
import codeworld.learn.IntervalBuggyModels;
import codeworld.learn.ListBuggyModels;
import codeworld.learn.MinMaxBuggyModels;
import codeworld.learn.ObjectBuggyModels;
import codeworld.learn.OrderStatisticBuggyModels;
import codeworld.learn.PriorityQueueBuggyModels;
import codeworld.learn.RedBlackBuggyModels;
import codeworld.learn.SelectBuggyModels;
import codeworld.learn.SelectGenerator;
import codeworld.learn.SetBuggyModels;
import codeworld.learn.SortingBuggyModels;
import codeworld.learn.StackQueueBuggyModels;
import codeworld.learn.TreeBuggyModels;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A playable level: topic, algorithm (CLRS identifier, resolved through an {@link AlgorithmRegistry}),
 * typed input, seed, available modes and the step types the player performs in EXECUTE mode.
 * Texts come from the i18n keys {@code level.<id>.title} and {@code level.<id>.goal}.
 */
public record Level(String id, Topic topic, String algorithmId, LevelInput levelInput, long seed, List<Mode> modes,
        Set<Class<? extends Step>> executable) {

    public Level {
        modes = modes.contains(Mode.EXECUTE) && !modes.contains(Mode.COMPLETE) ? withCompletion(modes) : List.copyOf(modes);
        executable = Set.copyOf(executable);
    }

    /** The completion rung stands before the execution wherever there is one (spec 3.3). */
    private static List<Mode> withCompletion(List<Mode> modes) {
        List<Mode> out = new ArrayList<>(modes);
        out.add(out.indexOf(Mode.EXECUTE), Mode.COMPLETE);
        return List.copyOf(out);
    }

    /** Level without a per-level EXECUTE configuration (the player performs every step type). */
    public Level(String id, Topic topic, String algorithmId, LevelInput levelInput, long seed, List<Mode> modes) {
        this(id, topic, algorithmId, levelInput, seed, modes, PlayerAction.executableSteps());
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

    /** Buggy models behind the Predict decoys and the EXECUTE judging of T04–T22 (empty elsewhere). */
    public static List<BuggyModel> predictModels(Topic topic) {
        if (topic == Topic.T10) {
            return PriorityQueueBuggyModels.all();
        }
        if (topic == Topic.T11) {
            return MinMaxBuggyModels.all();
        }
        if (topic == Topic.T12) {
            return SelectBuggyModels.all();
        }
        if (topic == Topic.T13) {
            return SetBuggyModels.all();
        }
        if (topic == Topic.T14) {
            return StackQueueBuggyModels.all();
        }
        if (topic == Topic.T15) {
            return ListBuggyModels.all();
        }
        if (topic == Topic.T16) {
            return ObjectBuggyModels.all();
        }
        if (topic == Topic.T17) {
            return TreeBuggyModels.all();
        }
        if (topic.ordinal() >= Topic.T18.ordinal() && topic.ordinal() <= Topic.T22.ordinal()) {
            return HashBuggyModels.forTopic(topic.name());
        }
        if (topic == Topic.T23 || topic == Topic.T24 || topic == Topic.T25 || topic == Topic.T26) {
            return BstBuggyModels.forTopic(topic.name());
        }
        if (topic == Topic.T27 || topic == Topic.T28) {
            return RedBlackBuggyModels.forTopic(topic.name());
        }
        if (topic == Topic.T29) {
            return OrderStatisticBuggyModels.forTopic(topic.name());
        }
        if (topic == Topic.T30) {
            return IntervalBuggyModels.forTopic(topic.name());
        }
        if (topic.ordinal() < Topic.T04.ordinal() || topic.ordinal() > Topic.T09.ordinal()) {
            return List.of();
        }
        return SortingBuggyModels.forTopic(topic.name());
    }

    /** A new session of this level in {@code mode}, with the standard registry. */
    public LevelSession session(Mode mode) {
        return session(mode, AlgorithmRegistry.standard());
    }

    /** A new session of this level in {@code mode}; the algorithm and its question selection come from {@code registry}. */
    public LevelSession session(Mode mode, AlgorithmRegistry registry) {
        Trace t = trace(registry);
        if (mode.performs()) {
            return new LevelSession(id, t, mode, executable, predictModels(topic), seed, modelInput(seed));
        }
        return new LevelSession(id, t, mode, registry.get(algorithmId).questions().select(levelInput, t),
                seed, predictModels(topic), modelInput(seed));
    }

    /**
     * Challenge session of this level (spec 9.6 S09, story S3-03): the player replays the
     * reference operation sequence within the textbook frame
     * ({@link ChallengeProfile#frameFor(Trace)} with multiplier 1.0, so the textbook sequence
     * itself exactly fits) at unit costs, with aggregated feedback only at the end. T10-L3's
     * frame is the 6-operation sequence of the mastery run; T12 frames match the textbook
     * partition counts of the run.
     */
    public ChallengeSession challenge() {
        Trace t = trace();
        Map<OpKind, Integer> frame = new ChallengeProfile(seed, 1.0).frameFor(t);
        return new ChallengeSession(id, t, executable, frame, CostTable.unit(), predictModels(topic),
                modelInput(seed));
    }

    /**
     * The input the EXECUTE judging replays the buggy models on: scenarios carry their own
     * operations, select queries their own rank and pivot seed, stack and queue inputs their
     * vessel capacity and operations, hash queries their own computation; plain arrays replay
     * as they are.
     */
    private Object modelInput(long seed) {
        if (levelInput instanceof LevelInput.HeapOps ops) {
            return new PriorityQueue.Scenario(ops.heap(), ops.ops());
        }
        if (levelInput instanceof LevelInput.SelectQuery query) {
            return new SelectGenerator.Input(query.values(), query.rank(), seed);
        }
        if (levelInput instanceof LevelInput.DynamicSetOps ops) {
            return ops.scenario();
        }
        if (levelInput instanceof LevelInput.StackOps ops) {
            return new StackQueueBuggyModels.StackInput(ops.capacity(), ops.ops());
        }
        if (levelInput instanceof LevelInput.QueueOps ops) {
            return new StackQueueBuggyModels.QueueInput(ops.capacity(), ops.ops());
        }
        if (levelInput instanceof LevelInput.ListOps ops) {
            return ops.scenario();
        }
        if (levelInput instanceof LevelInput.ObjectOps ops) {
            return ops.scenario();
        }
        if (levelInput instanceof LevelInput.TreeOps ops) {
            return ops.scenario();
        }
        if (levelInput instanceof LevelInput.DirectOps ops) {
            return ops.scenario();
        }
        if (levelInput instanceof LevelInput.ChainedOps ops) {
            return ops.scenario();
        }
        if (levelInput instanceof LevelInput.HashQueryOps query) {
            return query.query();
        }
        if (levelInput instanceof LevelInput.LinearOps ops) {
            return ops.scenario();
        }
        if (levelInput instanceof LevelInput.QuadraticOps ops) {
            return ops.scenario();
        }
        if (levelInput instanceof LevelInput.DoubleOps ops) {
            return ops.scenario();
        }
        if (levelInput instanceof LevelInput.BstOps ops) {
            return ops.scenario();
        }
        if (levelInput instanceof LevelInput.BstEditOps ops) {
            return ops.scenario();
        }
        if (levelInput instanceof LevelInput.RbOps ops) {
            return ops.scenario();
        }
        if (levelInput instanceof LevelInput.OsOps ops) {
            return ops.scenario();
        }
        if (levelInput instanceof LevelInput.IntervalOps ops) {
            return ops.scenario();
        }
        return levelInput.values();
    }
}
