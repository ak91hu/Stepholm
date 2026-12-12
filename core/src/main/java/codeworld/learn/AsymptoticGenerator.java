package codeworld.learn;

import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Metrics;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.growth.AsymptoticOrder;
import codeworld.growth.Claim;
import codeworld.growth.GrowthFunction;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;

/**
 * T02 task generator: order of a function pair (LESS/THETA/GREATER as 0/1/2) plus the truth of one
 * or two O/Θ/Ω claims about it. The correct answers come from {@link AsymptoticOrder}; every decoy
 * is the verdict note of an {@link AsymptoticModel} on the same pair.
 *
 * <p>The reference trace is a carrier of the correct verdicts: one {@code t02.order} note and one
 * {@code t02.claim} note per claim, in the same layout as every model trace. Covered cases follow
 * from the pair's shape (log pair with different bases, n·lg n against n^1.01, or a Θ pair in
 * different forms).
 */
public final class AsymptoticGenerator implements TaskGenerator {

    /** Cases that can be forced via {@code mustCover}. */
    public enum Case {
        LOG_BASE, NLOGN_VS_N1_01, SAME_CLASS_OTHER_FORM;

        public CaseId id() {
            return new CaseId("T02", name());
        }
    }

    private static final int MAX_ATTEMPTS = 50;
    private static final GrowthFunction[][] FALLBACK_PAIRS = {
        {GrowthFunction.lg(), GrowthFunction.log(10)},
        {GrowthFunction.product(GrowthFunction.n(), GrowthFunction.lg()), GrowthFunction.power(101, 100)},
        {
            GrowthFunction.sum(GrowthFunction.product(GrowthFunction.constant(3), GrowthFunction.power(2)),
                GrowthFunction.product(GrowthFunction.constant(5), GrowthFunction.n())),
            GrowthFunction.power(2)
        },
    };
    private static final List<List<Claim.Kind>> FALLBACK_CLAIMS = List.of(
        List.of(Claim.Kind.THETA, Claim.Kind.OMEGA),
        List.of(Claim.Kind.O, Claim.Kind.OMEGA),
        List.of(Claim.Kind.THETA, Claim.Kind.O));

    private final List<AsymptoticModel> models = AsymptoticModels.all();

    @Override
    public String topic() {
        return "T02";
    }

    @Override
    public int version() {
        return 1;
    }

    public List<AsymptoticModel> models() {
        return models;
    }

    @Override
    public Task generate(long seed, Difficulty d, Set<CaseId> mustCover) {
        Set<Case> must = EnumSet.noneOf(Case.class);
        for (CaseId c : mustCover) {
            must.add(Case.valueOf(c.name()));
        }
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            SplittableRandom r = new SplittableRandom(seed * 0x9E3779B97F4A7C15L + attempt * 1_000_003L + version());
            GrowthFunction[] pair = draw(r, must);
            if (pair == null) {
                continue;
            }
            Task t = tryBuild(pair[0], pair[1], pickKinds(r, d), seed, must);
            if (t != null) {
                return t;
            }
        }
        for (int i = 0; i < FALLBACK_PAIRS.length; i++) {
            GrowthFunction[] pair = FALLBACK_PAIRS[i];
            List<Claim.Kind> kinds = FALLBACK_CLAIMS.get(i).subList(0, claimCount(d));
            Task t = tryBuild(pair[0], pair[1], kinds, seed, must);
            if (t != null) {
                return t;
            }
        }
        throw new IllegalStateException("No T02 task for " + must);
    }

    /** Builds the task, or null when the pair misses a forced case or yields &lt; 2 decoys. */
    Task tryBuild(GrowthFunction f, GrowthFunction g, List<Claim.Kind> kinds, long seed, Set<Case> must) {
        if (kinds.isEmpty() || !casesOf(f, g).containsAll(must) || isTextbook(f, g)) {
            return null;
        }
        AsymptoticInput input = new AsymptoticInput(f, g, kinds);
        Trace ref = referenceTrace(seed, f, g, kinds);
        List<Trace> buggy = new ArrayList<>();
        for (AsymptoticModel m : models) {
            buggy.add(m.run(input));
        }
        List<DecisionPoint> decisions = new ArrayList<>();
        List<List<Choice>> choices = new ArrayList<>();
        SplittableRandom order = new SplittableRandom(seed ^ 0x5DEECE66DL);
        int decoys = 0;
        for (int p = 0; p < ref.size(); p++) {
            DecisionKind kind = p == 0 ? DecisionKind.ASY_ORDER : DecisionKind.ASY_CLAIM;
            List<Choice> opts = new ArrayList<>();
            opts.add(new Choice(ref.step(p), null));
            for (int i = 0; i < models.size(); i++) {
                Step note = buggy.get(i).step(p);
                boolean distinct = true;
                for (Choice o : opts) {
                    distinct &= !o.step().equals(note);
                }
                if (distinct) {
                    opts.add(new Choice(note, models.get(i).misconceptionId()));
                }
            }
            if (opts.size() < 2) {
                continue;
            }
            for (int i = opts.size() - 1; i > 0; i--) {
                int j = order.nextInt(i + 1);
                Choice t = opts.get(i);
                opts.set(i, opts.get(j));
                opts.set(j, t);
            }
            int correct = 0;
            List<Integer> cand = new ArrayList<>();
            for (int i = 0; i < opts.size(); i++) {
                cand.add(i);
                if (opts.get(i).correct()) {
                    correct = i;
                }
            }
            decisions.add(new DecisionPoint(p, kind, correct, cand));
            choices.add(opts);
            decoys += opts.size() - 1;
        }
        if (decoys < 2) {
            return null;
        }
        Set<CaseId> coveredIds = new HashSet<>();
        for (Case c : casesOf(f, g)) {
            coveredIds.add(c.id());
        }
        double b = AdaptiveModel.difficulty(Stage.ENDLESS_PRACTICE, DecisionType.CASE_IDENTIFICATION,
                2, 2, !must.isEmpty());
        return new Task(topic(), seed, version(), input, ref, decisions, coveredIds, b, choices);
    }

    /** Reference verdicts as a trace: order note first, then one claim note per kind. */
    static Trace referenceTrace(long seed, GrowthFunction f, GrowthFunction g, List<Claim.Kind> kinds) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step.Note("t02.order", AsymptoticOrder.compare(f, g).ordinal()));
        for (Claim.Kind kind : kinds) {
            steps.add(new Step.Note("t02.claim", new Claim(f, kind, g).holds() ? 1 : 0));
        }
        return new Trace("ASYMPTOTIC-ORDER", seed, new int[0], steps, List.of(),
                new Metrics(0, 0, 0, 0));
    }

    /** Draws a pair for the forced case, or a seeded family when nothing is forced; null if torn. */
    static GrowthFunction[] draw(SplittableRandom r, Set<Case> must) {
        if (must.size() > 1) {
            return null;
        }
        Case family = must.stream().findFirst().orElseGet(() -> Case.values()[r.nextInt(3)]);
        return switch (family) {
            case LOG_BASE -> logPair(r);
            case NLOGN_VS_N1_01 -> nlogPair(r);
            case SAME_CLASS_OTHER_FORM -> sameClass(r);
        };
    }

    private static GrowthFunction[] logPair(SplittableRandom r) {
        int[] bases = {2, 3, 10};
        int a = bases[r.nextInt(bases.length)];
        int b = bases[r.nextInt(bases.length)];
        while (b == a) {
            b = bases[r.nextInt(bases.length)];
        }
        GrowthFunction f = r.nextBoolean() ? scaledLog(r, a) : GrowthFunction.log(a);
        GrowthFunction g = r.nextBoolean() ? scaledLog(r, b) : GrowthFunction.log(b);
        if (r.nextBoolean()) {
            return new GrowthFunction[] {f, g};
        }
        return new GrowthFunction[] {g, f};
    }

    private static GrowthFunction scaledLog(SplittableRandom r, int base) {
        return GrowthFunction.product(GrowthFunction.constant(2 + r.nextInt(3)), GrowthFunction.log(base));
    }

    private static GrowthFunction[] nlogPair(SplittableRandom r) {
        GrowthFunction nlogn = GrowthFunction.product(GrowthFunction.n(), GrowthFunction.lg());
        GrowthFunction near = GrowthFunction.power(101, 100);
        if (r.nextBoolean()) {
            return new GrowthFunction[] {nlogn, near};
        }
        return new GrowthFunction[] {near, nlogn};
    }

    private static GrowthFunction[] sameClass(SplittableRandom r) {
        GrowthFunction[][] options = {
            {
                GrowthFunction.sum(GrowthFunction.product(GrowthFunction.constant(3), GrowthFunction.power(2)),
                    GrowthFunction.product(GrowthFunction.constant(5), GrowthFunction.n())),
                GrowthFunction.power(2)
            },
            {
                GrowthFunction.sum(GrowthFunction.product(GrowthFunction.constant(2), GrowthFunction.n()),
                    GrowthFunction.constant(8)),
                GrowthFunction.n()
            },
            {
                GrowthFunction.sum(
                    GrowthFunction.product(GrowthFunction.constant(4),
                        GrowthFunction.product(GrowthFunction.n(), GrowthFunction.lg())),
                    GrowthFunction.product(GrowthFunction.constant(6), GrowthFunction.n())),
                GrowthFunction.product(GrowthFunction.n(), GrowthFunction.lg())
            },
        };
        GrowthFunction[] pair = options[r.nextInt(options.length)];
        if (r.nextBoolean()) {
            return new GrowthFunction[] {pair[0], pair[1]};
        }
        return new GrowthFunction[] {pair[1], pair[0]};
    }

    /** One claim kind, two when the difficulty asks for at least three decisions. */
    static List<Claim.Kind> pickKinds(SplittableRandom r, Difficulty d) {
        Claim.Kind first = Claim.Kind.values()[r.nextInt(Claim.Kind.values().length)];
        if (claimCount(d) < 2) {
            return List.of(first);
        }
        Claim.Kind second = Claim.Kind.values()[(first.ordinal() + 1 + r.nextInt(2)) % 3];
        return List.of(first, second);
    }

    /** Always at least one claim (two decisions); at most two claims (three decisions). */
    static int claimCount(Difficulty d) {
        if (d.decisions() <= 1) {
            return 1;
        }
        return Math.min(2, d.decisions() - 1);
    }

    /** Cases a pair exercises, derived from its shape. */
    public static Set<Case> casesOf(GrowthFunction f, GrowthFunction g) {
        Integer baseF = AsymptoticModels.logBase(f);
        Integer baseG = AsymptoticModels.logBase(g);
        if (baseF != null && baseG != null && !baseF.equals(baseG)) {
            return EnumSet.of(Case.LOG_BASE);
        }
        if ((AsymptoticModels.isNLogN(f) && AsymptoticModels.isNearPower(g))
                || (AsymptoticModels.isNLogN(g) && AsymptoticModels.isNearPower(f))) {
            return EnumSet.of(Case.NLOGN_VS_N1_01);
        }
        if (AsymptoticOrder.compare(f, g) == AsymptoticOrder.THETA) {
            return EnumSet.of(Case.SAME_CLASS_OTHER_FORM);
        }
        return EnumSet.noneOf(Case.class);
    }

    /**
     * The golden textbook pair (half n² minus 3n against n²) never appears in the generated
     * stream; the templates cannot produce it (no negative constants), this only double-checks.
     */
    static boolean isTextbook(GrowthFunction f, GrowthFunction g) {
        GrowthFunction witness = GrowthFunction.sum(
                GrowthFunction.product(GrowthFunction.constant(1, 2), GrowthFunction.power(2)),
                GrowthFunction.product(GrowthFunction.constant(-3), GrowthFunction.n()));
        GrowthFunction square = GrowthFunction.power(2);
        return (f.equals(witness) && g.equals(square)) || (f.equals(square) && g.equals(witness));
    }
}
