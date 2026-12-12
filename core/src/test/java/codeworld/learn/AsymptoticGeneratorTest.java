package codeworld.learn;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.growth.AsymptoticOrder;
import codeworld.growth.Claim;
import codeworld.growth.GrowthFunction;
import codeworld.growth.Ratio;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class AsymptoticGeneratorTest {

    private final AsymptoticGenerator gen = new AsymptoticGenerator();

    @Test
    void tenThousandSeedsWithoutViolation() {
        Map<String, AsymptoticModel> models = new HashMap<>();
        for (AsymptoticModel m : gen.models()) {
            models.put(m.misconceptionId(), m);
        }
        for (long seed = 0; seed < 10_000; seed++) {
            Difficulty d = new Difficulty(6, 99, 3, false);
            Task t = gen.generate(seed, d, Set.of());
            assertThat(t.topic()).isEqualTo("T02");
            assertThat(t.seed()).isEqualTo(seed);
            assertThat(t.genVersion()).isEqualTo(1);
            AsymptoticInput input = (AsymptoticInput) t.input();
            assertThat(input.claims()).hasSizeBetween(1, 2);
            assertThat(t.reference().algorithmId()).isEqualTo("ASYMPTOTIC-ORDER");
            assertThat(t.reference().decisions()).isEmpty();
            assertThat(t.reference().metrics().compares()).isZero();
            assertThat(t.decisions()).hasSameSizeAs(t.choices());
            assertThat(t.decisions().size()).isBetween(1, t.reference().size());
            assertThat(AsymptoticGenerator.casesOf(input.first(), input.second())).isEqualTo(t.covered()
                    .stream().map(id -> AsymptoticGenerator.Case.valueOf(id.name()))
                    .collect(Collectors.toSet()));
            int decoys = 0;
            for (int k = 0; k < t.decisions().size(); k++) {
                DecisionPoint dp = t.decisions().get(k);
                List<Choice> cs = t.choices().get(k);
                int p = dp.stepIndex();
                assertThat(dp.stepIndex()).isEqualTo(p);
                assertThat(dp.kind()).isEqualTo(p == 0 ? DecisionKind.ASY_ORDER : DecisionKind.ASY_CLAIM);
                assertThat(cs.stream().filter(Choice::correct).count()).isEqualTo(1);
                assertThat(cs.get(dp.correctAnswer()).correct()).isTrue();
                assertThat(cs.get(dp.correctAnswer()).step()).isEqualTo(t.reference().step(p));
                Step.Note correct = (Step.Note) t.reference().step(p);
                if (p == 0) {
                    assertThat(correct.messageKey()).isEqualTo("t02.order");
                    assertThat(correct.args()).containsExactly(
                            AsymptoticOrder.compare(input.first(), input.second()).ordinal());
                } else {
                    Claim.Kind kind = input.claims().get(p - 1);
                    assertThat(correct.messageKey()).isEqualTo("t02.claim");
                    assertThat(correct.args()).containsExactly(
                            new Claim(input.first(), kind, input.second()).holds() ? 1 : 0);
                }
                Set<Step> seen = new HashSet<>();
                for (Choice c : cs) {
                    assertThat(seen.add(c.step())).as("options distinct").isTrue();
                    if (!c.correct()) {
                        decoys++;
                        assertThat(c.misconceptionId()).isNotNull();
                        AsymptoticModel model = models.get(c.misconceptionId());
                        assertThat(model).as(c.misconceptionId()).isNotNull();
                        Trace buggy = model.run(input);
                        assertThat(buggy.steps()).contains(c.step());
                        assertThat(buggy.step(p)).isEqualTo(c.step());
                    }
                }
            }
            assertThat(decoys).isGreaterThanOrEqualTo(2);
            if (seed % 1000 == 0) {
                Task again = gen.generate(seed, d, Set.of());
                assertThat(again.input()).isEqualTo(t.input());
                assertThat(again.reference().steps()).isEqualTo(t.reference().steps());
                assertThat(again.decisions()).isEqualTo(t.decisions());
            }
        }
    }

    @Test
    void everyCaseCanBeForcedAndOccursNaturally() {
        Map<AsymptoticGenerator.Case, Integer> natural = new EnumMap<>(AsymptoticGenerator.Case.class);
        for (AsymptoticGenerator.Case c : AsymptoticGenerator.Case.values()) {
            for (long seed = 0; seed < 50; seed++) {
                Task t = gen.generate(seed, new Difficulty(6, 99, 3, true), Set.of(c.id()));
                assertThat(t.covered()).contains(c.id());
                assertThat(t.b()).isEqualTo(AdaptiveModel.difficulty(Stage.ENDLESS_PRACTICE,
                        DecisionType.CASE_IDENTIFICATION, 2, 2, true));
            }
            natural.put(c, 0);
        }
        for (long seed = 0; seed < 1000; seed++) {
            for (CaseId id : gen.generate(seed, new Difficulty(6, 99, 3, false), Set.of()).covered()) {
                natural.merge(AsymptoticGenerator.Case.valueOf(id.name()), 1, Integer::sum);
            }
        }
        natural.forEach((c, n) -> assertThat(n).as(c.name()).isGreaterThanOrEqualTo(30));
    }

    @Test
    void modelRules() {
        Map<String, AsymptoticModel> models = new HashMap<>();
        for (AsymptoticModel m : gen.models()) {
            models.put(m.misconceptionId(), m);
            assertThat(m.topic()).isEqualTo("T02");
            assertThat(m.explanationKey()).isEqualTo("buggy." + m.misconceptionId() + ".explain");
        }
        assertThat(models.keySet()).containsExactlyInAnyOrder("ASY_LOGBASE", "ASY_CONSTFACTOR",
                "ASY_NEAREXP", "ASY_LOWERTERM");
        GrowthFunction lg = GrowthFunction.lg();
        GrowthFunction log10 = GrowthFunction.log(10);
        GrowthFunction n = GrowthFunction.n();
        GrowthFunction square = GrowthFunction.power(2);
        GrowthFunction nlogn = GrowthFunction.product(GrowthFunction.n(), GrowthFunction.lg());
        GrowthFunction near = GrowthFunction.power(101, 100);
        GrowthFunction quad = GrowthFunction.sum(
                GrowthFunction.product(GrowthFunction.constant(3), GrowthFunction.power(2)),
                GrowthFunction.product(GrowthFunction.constant(5), GrowthFunction.n()));
        AsymptoticModel logBase = models.get("ASY_LOGBASE");
        assertThat(logBase.compare(lg, log10)).isEqualTo(AsymptoticOrder.LESS);
        assertThat(logBase.compare(log10, lg)).isEqualTo(AsymptoticOrder.GREATER);
        assertThat(logBase.compare(lg, lg)).isEqualTo(AsymptoticOrder.THETA);
        assertThat(logBase.compare(n, square)).isEqualTo(AsymptoticOrder.LESS);
        AsymptoticModel constFactor = models.get("ASY_CONSTFACTOR");
        assertThat(constFactor.compare(GrowthFunction.product(GrowthFunction.constant(2), n), n))
                .isEqualTo(AsymptoticOrder.GREATER);
        assertThat(constFactor.compare(n, GrowthFunction.product(GrowthFunction.constant(2), n)))
                .isEqualTo(AsymptoticOrder.LESS);
        assertThat(constFactor.compare(quad, square)).isEqualTo(AsymptoticOrder.GREATER);
        assertThat(constFactor.compare(
                GrowthFunction.product(GrowthFunction.constant(2), n),
                GrowthFunction.product(GrowthFunction.constant(2), n)))
                .isEqualTo(AsymptoticOrder.THETA);
        assertThat(constFactor.compare(n, square)).isEqualTo(AsymptoticOrder.LESS);
        AsymptoticModel nearExp = models.get("ASY_NEAREXP");
        assertThat(nearExp.compare(nlogn, near)).isEqualTo(AsymptoticOrder.GREATER);
        assertThat(nearExp.compare(near, nlogn)).isEqualTo(AsymptoticOrder.LESS);
        assertThat(nearExp.compare(nlogn, square)).isEqualTo(AsymptoticOrder.LESS);
        assertThat(nearExp.compare(n, square)).isEqualTo(AsymptoticOrder.LESS);
        AsymptoticModel lowerTerm = models.get("ASY_LOWERTERM");
        assertThat(lowerTerm.compare(quad, square)).isEqualTo(AsymptoticOrder.LESS);
        assertThat(lowerTerm.compare(square, quad)).isEqualTo(AsymptoticOrder.GREATER);
        assertThat(lowerTerm.compare(n, square)).isEqualTo(AsymptoticOrder.LESS);
        assertThat(lowerTerm.judge(new Claim(quad, Claim.Kind.THETA, square))).isFalse();
        assertThat(new Claim(quad, Claim.Kind.THETA, square).holds()).isTrue();
        assertThat(lowerTerm.judge(new Claim(lg, Claim.Kind.THETA, log10))).isTrue();
        assertThat(logBase.judge(new Claim(n, Claim.Kind.O, square))).isTrue();
    }

    @Test
    void shapeHelpers() {
        GrowthFunction lg = GrowthFunction.lg();
        assertThat(AsymptoticModels.logBase(lg)).isEqualTo(2);
        assertThat(AsymptoticModels.logBase(
                GrowthFunction.product(GrowthFunction.constant(2), GrowthFunction.log(3)))).isEqualTo(3);
        assertThat(AsymptoticModels.logBase(GrowthFunction.n())).isNull();
        assertThat(AsymptoticModels.logBase(
                GrowthFunction.product(GrowthFunction.n(), GrowthFunction.lg()))).isNull();
        assertThat(AsymptoticModels.logBase(
                GrowthFunction.sum(GrowthFunction.lg(), GrowthFunction.n()))).isNull();
        assertThat(AsymptoticModels.leadingConstant(
                GrowthFunction.product(GrowthFunction.constant(2), GrowthFunction.n())))
                .isEqualTo(Ratio.of(2));
        assertThat(AsymptoticModels.leadingConstant(GrowthFunction.sum(
                GrowthFunction.product(GrowthFunction.constant(3), GrowthFunction.power(2)),
                GrowthFunction.product(GrowthFunction.constant(5), GrowthFunction.n()))))
                .isEqualTo(Ratio.of(3));
        assertThat(AsymptoticModels.leadingConstant(GrowthFunction.n())).isEqualTo(Ratio.ONE);
        assertThat(AsymptoticModels.leadingConstant(GrowthFunction.constant(5))).isEqualTo(Ratio.of(5));
        assertThat(AsymptoticModels.isNLogN(
                GrowthFunction.product(GrowthFunction.n(), GrowthFunction.lg()))).isTrue();
        assertThat(AsymptoticModels.isNLogN(GrowthFunction.power(101, 100))).isFalse();
        assertThat(AsymptoticModels.isNearPower(GrowthFunction.power(101, 100))).isTrue();
        assertThat(AsymptoticModels.isNearPower(GrowthFunction.power(2))).isFalse();
        assertThat(AsymptoticModels.isNearPower(GrowthFunction.n())).isFalse();
        assertThat(AsymptoticModels.minRank(GrowthFunction.n()).polyExp()).isEqualTo(Ratio.ONE);
        AsymptoticModel logBase = null;
        for (AsymptoticModel m : gen.models()) {
            if (m.misconceptionId().equals("ASY_LOGBASE")) {
                logBase = m;
            }
        }
        assertThat(logBase).isNotNull();
        AsymptoticModel found = logBase;
        assertThatThrownBy(() -> found.compare(null, GrowthFunction.n()))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> found.compare(GrowthFunction.n(), null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> found.judge(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void modelTracesCarryVerdictNotes() {
        AsymptoticInput input = new AsymptoticInput(GrowthFunction.lg(), GrowthFunction.log(10),
                List.of(Claim.Kind.THETA, Claim.Kind.O));
        for (AsymptoticModel m : gen.models()) {
            Trace buggy = m.run(input);
            assertThat(buggy.steps()).hasSize(3);
            assertThat(buggy.decisions()).isEmpty();
            Step.Note order = (Step.Note) buggy.step(0);
            assertThat(order.messageKey()).isEqualTo("t02.order");
            assertThat(order.args()).containsExactly(m.compare(input.first(), input.second()).ordinal());
            for (int i = 0; i < input.claims().size(); i++) {
                Claim claim = new Claim(input.first(), input.claims().get(i), input.second());
                Step.Note note = (Step.Note) buggy.step(i + 1);
                assertThat(note.messageKey()).isEqualTo("t02.claim");
                assertThat(note.args()).containsExactly(m.judge(claim) ? 1 : 0);
            }
        }
        Trace ref = AsymptoticGenerator.referenceTrace(9, input.first(), input.second(), input.claims());
        assertThat(ref.seed()).isEqualTo(9);
        assertThat(ref.initial()).isEmpty();
        assertThat(ref.steps()).hasSize(3);
        Step.Note order = (Step.Note) ref.step(0);
        assertThat(order.args()).containsExactly(AsymptoticOrder.THETA.ordinal());
    }

    @Test
    void casesOfLabelsShapes() {
        GrowthFunction nlogn = GrowthFunction.product(GrowthFunction.n(), GrowthFunction.lg());
        GrowthFunction near = GrowthFunction.power(101, 100);
        assertThat(AsymptoticGenerator.casesOf(GrowthFunction.lg(), GrowthFunction.log(10)))
                .containsExactly(AsymptoticGenerator.Case.LOG_BASE);
        assertThat(AsymptoticGenerator.casesOf(nlogn, near))
                .containsExactly(AsymptoticGenerator.Case.NLOGN_VS_N1_01);
        assertThat(AsymptoticGenerator.casesOf(near, nlogn))
                .containsExactly(AsymptoticGenerator.Case.NLOGN_VS_N1_01);
        assertThat(AsymptoticGenerator.casesOf(
                GrowthFunction.sum(GrowthFunction.product(GrowthFunction.constant(3), GrowthFunction.power(2)),
                    GrowthFunction.product(GrowthFunction.constant(5), GrowthFunction.n())),
                GrowthFunction.power(2))).containsExactly(
                        AsymptoticGenerator.Case.SAME_CLASS_OTHER_FORM);
        assertThat(AsymptoticGenerator.casesOf(GrowthFunction.n(), GrowthFunction.power(2))).isEmpty();
        GrowthFunction witness = GrowthFunction.sum(
                GrowthFunction.product(GrowthFunction.constant(1, 2), GrowthFunction.power(2)),
                GrowthFunction.product(GrowthFunction.constant(-3), GrowthFunction.n()));
        assertThat(AsymptoticGenerator.isTextbook(witness, GrowthFunction.power(2))).isTrue();
        assertThat(AsymptoticGenerator.isTextbook(GrowthFunction.power(2), witness)).isTrue();
        assertThat(AsymptoticGenerator.isTextbook(GrowthFunction.n(), GrowthFunction.power(2))).isFalse();
        assertThat(gen.tryBuild(witness, GrowthFunction.power(2), List.of(Claim.Kind.THETA), 1, Set.of()))
                .isNull();
        assertThat(gen.tryBuild(GrowthFunction.n(), GrowthFunction.power(2), List.of(Claim.Kind.O), 1,
                Set.of())).isNull();
    }

    @Test
    void fallbackPairsCoverEveryCase() {
        GrowthFunction nlogn = GrowthFunction.product(GrowthFunction.n(), GrowthFunction.lg());
        GrowthFunction near = GrowthFunction.power(101, 100);
        GrowthFunction quad = GrowthFunction.sum(
                GrowthFunction.product(GrowthFunction.constant(3), GrowthFunction.power(2)),
                GrowthFunction.product(GrowthFunction.constant(5), GrowthFunction.n()));
        for (Difficulty d : List.of(new Difficulty(6, 99, 1, false), new Difficulty(6, 99, 2, false),
                new Difficulty(6, 99, 3, false), new Difficulty(6, 99, 5, false))) {
            int claims = AsymptoticGenerator.claimCount(d);
            assertThat(gen.tryBuild(GrowthFunction.lg(), GrowthFunction.log(10),
                    List.of(Claim.Kind.THETA, Claim.Kind.OMEGA).subList(0, claims), 7, Set.of()))
                    .isNotNull();
            assertThat(gen.tryBuild(nlogn, near,
                    List.of(Claim.Kind.O, Claim.Kind.OMEGA).subList(0, claims), 7, Set.of())).isNotNull();
            assertThat(gen.tryBuild(quad, GrowthFunction.power(2),
                    List.of(Claim.Kind.THETA, Claim.Kind.O).subList(0, claims), 7, Set.of())).isNotNull();
        }
    }

    @Test
    void kindsAndCounts() {
        assertThat(AsymptoticGenerator.claimCount(new Difficulty(6, 99, 0, false))).isEqualTo(1);
        assertThat(AsymptoticGenerator.claimCount(new Difficulty(6, 99, 1, false))).isEqualTo(1);
        assertThat(AsymptoticGenerator.claimCount(new Difficulty(6, 99, 2, false))).isEqualTo(1);
        assertThat(AsymptoticGenerator.claimCount(new Difficulty(6, 99, 3, false))).isEqualTo(2);
        assertThat(AsymptoticGenerator.claimCount(new Difficulty(6, 99, 9, false))).isEqualTo(2);
        java.util.SplittableRandom scratch = new SplittableRandom(42);
        for (int i = 0; i < 20; i++) {
            List<Claim.Kind> kinds = AsymptoticGenerator.pickKinds(scratch, new Difficulty(6, 99, 3, false));
            assertThat(kinds).hasSize(2).doesNotHaveDuplicates();
            assertThat(AsymptoticGenerator.pickKinds(scratch, new Difficulty(6, 99, 1, false))).hasSize(1);
        }
        assertThatThrownBy(() -> new AsymptoticInput(GrowthFunction.n(), GrowthFunction.n(), List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void impossibleCombinationsFail() {
        Set<CaseId> both = Set.of(AsymptoticGenerator.Case.LOG_BASE.id(),
                AsymptoticGenerator.Case.NLOGN_VS_N1_01.id());
        assertThatThrownBy(() -> gen.generate(1, new Difficulty(6, 99, 3, false), both))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(
                () -> gen.generate(1, new Difficulty(6, 99, 3, false), Set.of(new CaseId("T03", "X"))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(gen.topic()).isEqualTo("T02");
        assertThat(gen.version()).isEqualTo(1);
    }
}
