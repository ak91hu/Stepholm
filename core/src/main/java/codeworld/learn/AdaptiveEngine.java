package codeworld.learn;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import codeworld.algo.heap.PriorityQueue;
import codeworld.algo.tree.BinarySearchTree;
import codeworld.algo.tree.BstInsertDelete;
import codeworld.algo.tree.IntervalTree;
import codeworld.algo.tree.OrderStatisticTree;
import codeworld.algo.tree.RedBlackTree;
import codeworld.util.SeededRandom;

/**
 * Adaptive task choice (spec 3.5, 4.8 step 2). Among the candidate topics the engine picks
 * the (difficulty, mustCover) pair whose success probability is closest to
 * {@link AdaptiveModel#TARGET_P} (0.75) and inside the 0.70–0.85 band; a still uncovered
 * mandatory case takes precedence; a canonical input hash is not repeated within 24 hours;
 * in mixed mode at most 2 consecutive tasks share a topic. The numbers of spec 3.5 are
 * used as-is: this class only reads {@link AdaptiveModel} and {@link SkillState}.
 */
public final class AdaptiveEngine {

    /** One choice: topic, difficulty and forced case, reproducible from {@code taskSeed}. */
    public record Selection(String topic, Difficulty difficulty, Set<CaseId> mustCover, long taskSeed) {
        public Selection {
            mustCover = Set.copyOf(mustCover);
        }
    }

    private record InputKey(String topic, int genVersion, long inputHash) {
    }

    private record Ladder(int minN, int maxN, int valueRange) {
    }

    /** Repetition window for canonical input hashes (spec 3.5, 5.7). */
    static final Duration REPEAT_WINDOW = Duration.ofHours(24);

    private static final int SEED_ATTEMPTS = 10;
    private static final int MAX_DECISIONS = 3;

    /**
     * Prerequisites of T01–T22 (spec 12, "Előfeltétel").
     */
    private static final Map<String, List<String>> PREREQUISITES = Map.ofEntries(
            Map.entry("T01", List.of()),
            Map.entry("T02", List.of("T01")),
            Map.entry("T03", List.of("T01")),
            Map.entry("T04", List.of("T02", "T03")),
            Map.entry("T05", List.of("T03")),
            Map.entry("T06", List.of("T03")),
            Map.entry("T07", List.of("T01")),
            Map.entry("T08", List.of("T07")),
            Map.entry("T09", List.of("T03", "T15")),
            Map.entry("T10", List.of("T05")),
            Map.entry("T11", List.of("T01")),
            Map.entry("T12", List.of("T06")),
            Map.entry("T13", List.of()),
            Map.entry("T14", List.of("T13")),
            Map.entry("T15", List.of("T13")),
            Map.entry("T16", List.of("T15")),
            Map.entry("T17", List.of("T15")),
            Map.entry("T18", List.of("T13")),
            Map.entry("T19", List.of("T15", "T18")),
            Map.entry("T20", List.of("T19")),
            Map.entry("T21", List.of("T19", "T20")),
            Map.entry("T22", List.of("T21")));

    /**
     * Mandatory cases in canonical order (spec 12, "Kötelező esetek", plus the enforceable
     * cases of spec 4.7; see docs/decisions/0018-adaptive.md). T10–T12 come from the chapter-12
     * rows of story S3-07 (S3-01/S3-02 registered the generators).
     */
    private static final Map<String, List<String>> MANDATORY = Map.ofEntries(
            Map.entry("T01", List.of("AVERAGE", "BEST", "WORST")),
            Map.entry("T02", List.of("LOG_BASE", "NLOGN_VS_N1_01", "SAME_CLASS_OTHER_FORM")),
            Map.entry("T03", List.of("ELEMENT_STAYS", "EQUAL_KEYS", "KEY_TO_FRONT", "REVERSED", "SORTED_PREFIX")),
            Map.entry("T04", List.of("DUPLICATES", "ODD_N", "ONE_SIDE_EMPTY_EARLY")),
            Map.entry("T05", List.of("EQUAL_KEYS", "MULTI_LEVEL_SIFT", "ONE_CHILD_NODE")),
            Map.entry("T06", List.of("ALL_GT_PIVOT", "ALL_LE_PIVOT", "EQUAL_TO_PIVOT", "SORTED_INPUT")),
            Map.entry("T07", List.of("EQUAL_KEYS_ORDER", "ZERO_COUNT")),
            Map.entry("T08", List.of("EQUAL_DIGIT_STABILITY")),
            Map.entry("T09", List.of("CROWDED_BUCKET", "EMPTY_BUCKET")),
            Map.entry("T10", List.of("EXTRACT_LAST", "FLOAT_TO_ROOT", "KEY_STAYS")),
            Map.entry("T11", List.of("EVEN_N", "ODD_N")),
            Map.entry("T12", List.of("IMMEDIATE_HIT", "MULTIPLE_RIGHT")),
            Map.entry("T13", List.of("EMPTY_SET", "MISSING_KEY")),
            Map.entry("T14", List.of("OVERFLOW", "UNDERFLOW", "WRAPAROUND")),
            Map.entry("T15", List.of("SINGLE_ELEMENT", "TAIL_DELETE")),
            Map.entry("T16", List.of("OUT_OF_STORAGE", "REALLOCATE_SAME_SLOT")),
            Map.entry("T17", List.of("LEAF", "SINGLE_CHILD")),
            Map.entry("T18", List.of("DENSE", "WASTEFUL")),
            Map.entry("T19", List.of("EMPTY_SLOT", "LONG_CHAIN")),
            Map.entry("T20", List.of("MULT_UPPER_BITS", "TRAP_MODULUS")),
            Map.entry("T21", List.of("CLUSTERING", "WRAPAROUND")),
            Map.entry("T22", List.of("BIG_STEP")),
            Map.entry("T23", List.of("DEGENERATE")),
            Map.entry("T24", List.of("MINIMUM_AT_ROOT", "UNSUCCESSFUL")),
            Map.entry("T25", List.of("MULTI_LEVEL_UP", "SUCCESSOR_OF_MAX_NIL")),
            Map.entry("T26", List.of("DELETE_LEAF", "DELETE_ONE_CHILD", "DELETE_ROOT",
                    "DELETE_TWO_CHILDREN")),
            Map.entry("T27", List.of("LEFT_ROTATE", "RIGHT_ROTATE", "ROTATE_ROOT")),
            Map.entry("T28", List.of("CASE1_LEFT", "CASE1_RIGHT", "CASE2_LEFT", "CASE2_RIGHT",
                    "CASE3_LEFT", "CASE3_RIGHT", "ROOT_RECOLOR")),
            Map.entry("T29", List.of("RANK_QUERY", "SELECT_FIRST", "SELECT_LAST",
                    "SIZE_AFTER_ROTATE")),
            Map.entry("T30", List.of("HIT", "MISS", "MULTIPLE")));

    /** Input-size range and value-range parameter per topic (spec 4.7, 12). */
    private static final Map<String, Ladder> LADDERS = Map.ofEntries(
            Map.entry("T01", new Ladder(4, 12, 99)),
            Map.entry("T02", new Ladder(2, 2, 2)),
            Map.entry("T03", new Ladder(5, 10, 99)),
            Map.entry("T04", new Ladder(6, 16, 99)),
            Map.entry("T05", new Ladder(7, 15, 99)),
            Map.entry("T06", new Ladder(7, 12, 99)),
            Map.entry("T07", new Ladder(8, 14, 6)),
            Map.entry("T08", new Ladder(6, 10, 3)),
            Map.entry("T09", new Ladder(8, 12, 0)),
            Map.entry("T10", new Ladder(7, 15, 99)),
            Map.entry("T11", new Ladder(6, 15, 99)),
            Map.entry("T12", new Ladder(8, 15, 99)),
            Map.entry("T13", new Ladder(6, 12, 99)),
            Map.entry("T14", new Ladder(5, 12, 99)),
            Map.entry("T15", new Ladder(3, 8, 99)),
            Map.entry("T16", new Ladder(8, 12, 99)),
            Map.entry("T17", new Ladder(6, 12, 99)),
            Map.entry("T18", new Ladder(6, 12, 99)),
            Map.entry("T19", new Ladder(6, 14, 99)),
            Map.entry("T20", new Ladder(8, 12, 99)),
            Map.entry("T21", new Ladder(7, 13, 99)),
            Map.entry("T22", new Ladder(8, 12, 99)),
            Map.entry("T23", new Ladder(7, 15, 99)),
            Map.entry("T24", new Ladder(6, 14, 99)),
            Map.entry("T25", new Ladder(6, 14, 99)),
            Map.entry("T26", new Ladder(6, 14, 99)),
            Map.entry("T27", new Ladder(6, 12, 99)),
            Map.entry("T28", new Ladder(6, 12, 99)),
            Map.entry("T29", new Ladder(6, 14, 99)),
            Map.entry("T30", new Ladder(6, 12, 99)));

    private final GeneratorRegistry registry;
    private final SeededRandom random;
    private final Deque<String> recentTopics = new ArrayDeque<>();
    private final Map<InputKey, Instant> recentInputs = new LinkedHashMap<>();

    public AdaptiveEngine(GeneratorRegistry registry, long seed) {
        this.registry = registry;
        this.random = new SeededRandom(seed);
    }

    /**
     * Prerequisites of the topic in canonical order (spec 12).
     */
    public static List<String> prerequisites(String topic) {
        return PREREQUISITES.getOrDefault(topic, List.of());
    }

    /**
     * True if the topic is unlocked: every prerequisite reached mastery level 3 (spec 3.3).
     * Unknown prerequisites (a later sprint's topic) count as missing.
     */
    public static boolean unlocked(String topic, Map<String, TopicMastery> mastery) {
        for (String pre : PREREQUISITES.getOrDefault(topic, List.of())) {
            TopicMastery m = mastery.get(pre);
            if (m == null || m.level() < 3) {
                return false;
            }
        }
        return true;
    }

    /** Mandatory cases of the topic in canonical order (spec 12). */
    public static List<CaseId> mandatoryCases(String topic) {
        List<CaseId> out = new ArrayList<>();
        for (String name : MANDATORY.getOrDefault(topic, List.of())) {
            out.add(new CaseId(topic, name));
        }
        return out;
    }

    /** Mandatory cases of the topic that {@code covered} does not contain yet, canonical order. */
    public static List<CaseId> uncoveredCases(String topic, Set<CaseId> covered) {
        List<CaseId> out = new ArrayList<>();
        for (String name : MANDATORY.getOrDefault(topic, List.of())) {
            CaseId id = new CaseId(topic, name);
            if (!covered.contains(id)) {
                out.add(id);
            }
        }
        return out;
    }

    /**
     * Chooses the next task. {@code candidates} holds the topics in play (one for the
     * practice yard, several for mixed mode); locked topics are skipped. Mixed mode applies
     * the at-most-2-consecutive-topics rule; with a single candidate the rule cannot apply.
     */
    public Selection next(Map<String, SkillState> skills, Map<String, TopicMastery> mastery,
            Collection<String> candidates, Instant now) {
        purge(now);
        List<String> open = new ArrayList<>();
        for (String topic : candidates) {
            if (unlocked(topic, mastery) && registry.hasTopic(topic)) {
                open.add(topic);
            }
        }
        if (open.isEmpty()) {
            throw new IllegalStateException("No unlocked topic among " + candidates);
        }
        List<String> playable = alternation(open);
        List<Proposal> inBand = new ArrayList<>();
        List<Proposal> all = new ArrayList<>();
        for (String topic : playable) {
            TopicMastery m = mastery.get(topic);
            Set<CaseId> covered = m == null ? Set.of() : m.covered();
            List<CaseId> uncovered = uncoveredCases(topic, covered);
            Set<CaseId> must = uncovered.isEmpty() ? Set.of() : Set.of(uncovered.get(0));
            for (int n : ladderN(topic)) {
                Proposal p = generate(topic, n, must, skills, now);
                if (p == null) {
                    continue;
                }
                all.add(p);
                if (AdaptiveModel.inBand(p.p)) {
                    inBand.add(p);
                }
            }
        }
        if (all.isEmpty()) {
            throw new IllegalStateException("No generatable task among " + playable);
        }
        List<Proposal> pool = inBand.isEmpty() ? all : inBand;
        List<Proposal> priority = new ArrayList<>();
        for (Proposal p : pool) {
            if (!p.selection.mustCover().isEmpty()) {
                priority.add(p);
            }
        }
        if (!priority.isEmpty()) {
            pool = priority;
        }
        Proposal best = pool.get(0);
        for (Proposal p : pool) {
            if (Math.abs(p.p - AdaptiveModel.TARGET_P) < Math.abs(best.p - AdaptiveModel.TARGET_P)) {
                best = p;
            }
        }
        commit(best, now);
        return best.selection;
    }

    /** Fixed difficulty of step {@code i} out of {@code last}: the input grows from the smallest to the largest size. */
    public static Difficulty difficultyAt(String topic, int i, int last) {
        Ladder ladder = LADDERS.get(topic);
        if (ladder == null) {
            throw new IllegalArgumentException("No ladder for topic " + topic);
        }
        int n = ladder.minN() + (ladder.maxN() - ladder.minN()) * i / last;
        return new Difficulty(n, ladder.valueRange(), MAX_DECISIONS, false);
    }

    /** Topics that name {@code topic} as a prerequisite, in canonical order. */
    public static List<String> dependents(String topic) {
        return PREREQUISITES.entrySet().stream().filter(e -> e.getValue().contains(topic)).map(Map.Entry::getKey)
                .sorted().toList();
    }

    /** Canonical hash of the task input: the same task never counts twice in the window. */
    public static long inputHash(Task task) {
        long content;
        Object in = task.input();
        if (in instanceof int[] a) {
            content = java.util.Arrays.hashCode(a);
        } else if (in instanceof PriorityQueue.Scenario || in instanceof SelectGenerator.Input
                || in instanceof BinarySearchTree.Scenario || in instanceof BstInsertDelete.Scenario
                || in instanceof RedBlackTree.Scenario || in instanceof OrderStatisticTree.Scenario
                || in instanceof IntervalTree.Scenario
                || Structures.covers(task.reference().algorithmId())) {
            // these records hold arrays, whose own hash is their identity: the recorded run is canonical
            content = 31L * java.util.Arrays.hashCode(task.reference().initial()) + task.reference().steps().hashCode();
        } else {
            content = in.hashCode();
        }
        return 31L * (31L * task.topic().hashCode() + task.genVersion()) + content;
    }

    private record Proposal(Selection selection, Task task, double p) {
    }

    private Proposal generate(String topic, int n, Set<CaseId> must, Map<String, SkillState> skills,
            Instant now) {
        Ladder ladder = LADDERS.get(topic);
        Difficulty d = new Difficulty(n, ladder.valueRange(), MAX_DECISIONS, false);
        TaskGenerator gen = registry.forTopic(topic);
        for (int i = 0; i < SEED_ATTEMPTS; i++) {
            long seed = random.nextLong();
            Task task;
            try {
                task = gen.generate(seed, d, must);
            } catch (IllegalStateException | IllegalArgumentException e) {
                return null;
            }
            InputKey key = new InputKey(topic, task.genVersion(), inputHash(task));
            if (!recentInputs.containsKey(key)) {
                SkillState s = skills.get(GeneratorRegistry.skillKey(topic));
                double theta = s == null ? 0.0 : s.theta();
                return new Proposal(new Selection(topic, d, must, seed), task,
                        AdaptiveModel.probability(theta, task.b()));
            }
        }
        return null;
    }

    private void commit(Proposal best, Instant now) {
        recentTopics.addLast(best.selection.topic());
        while (recentTopics.size() > 8) {
            recentTopics.removeFirst();
        }
        Task task = best.task;
        recentInputs.put(new InputKey(task.topic(), task.genVersion(), inputHash(task)), now);
    }

    private List<String> alternation(List<String> open) {
        if (open.size() < 2 || recentTopics.size() < 2) {
            return open;
        }
        List<String> last = new ArrayList<>(recentTopics);
        String a = last.get(last.size() - 1);
        String b = last.get(last.size() - 2);
        if (!a.equals(b) || !open.contains(a)) {
            return open;
        }
        List<String> rest = new ArrayList<>();
        for (String t : open) {
            if (!t.equals(a)) {
                rest.add(t);
            }
        }
        return rest.isEmpty() ? open : rest;
    }

    private void purge(Instant now) {
        recentInputs.entrySet().removeIf(e -> !e.getValue().plus(REPEAT_WINDOW).isAfter(now));
    }

    private static List<Integer> ladderN(String topic) {
        Ladder ladder = LADDERS.get(topic);
        if (ladder == null) {
            throw new IllegalArgumentException("No ladder for topic " + topic);
        }
        List<Integer> out = new ArrayList<>();
        for (int n = ladder.minN(); n <= ladder.maxN(); n += 2) {
            out.add(n);
        }
        if (out.get(out.size() - 1) != ladder.maxN()) {
            out.add(ladder.maxN());
        }
        return out;
    }
}
