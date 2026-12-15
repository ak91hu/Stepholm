package codeworld.learn;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AdaptiveEngineTest {

    private static final Instant T0 = Instant.parse("2026-12-12T08:00:00Z");

    private static Map<String, TopicMastery> mastery(String topic, int level, Set<CaseId> covered) {
        Map<String, TopicMastery> m = new HashMap<>();
        m.put("T01", new TopicMastery("T01", 3, Set.of()));
        m.put("T02", new TopicMastery("T02", 3, Set.of()));
        m.put("T03", new TopicMastery("T03", 3, Set.of()));
        m.put(topic, new TopicMastery(topic, level, covered));
        return m;
    }

    @Test
    void spec35NumbersUnchanged() {
        double b = AdaptiveModel.difficulty(Stage.EXECUTE, DecisionType.COMPARE_SHIFT_SWAP, 6, 6, false);
        assertThat(b).isEqualTo(-0.7);
        SkillState s = new SkillState("T03/shift", 0.4, 10);
        assertThat(s.p(b)).isCloseTo(0.75, within(0.001));
        assertThat(s.update(true, b).theta()).isCloseTo(0.437, within(0.0006));
        assertThat(s.update(false, b).theta()).isCloseTo(0.287, within(0.0006));
    }

    @Test
    void picksClosestToTargetInBand() {
        GeneratorRegistry registry = GeneratorRegistry.sortingYard();
        AdaptiveEngine engine = new AdaptiveEngine(registry, 7);
        String t03 = GeneratorRegistry.skillKey("T03");
        Map<String, SkillState> skills = Map.of(t03, new SkillState(t03, 0.5, 20));
        AdaptiveEngine.Selection sel =
                engine.next(skills, mastery("T03", 0, allCovered("T03")), List.of("T03"), T0);
        assertThat(sel.topic()).isEqualTo("T03");
        Task task = registry.forTopic("T03").generate(sel.taskSeed(), sel.difficulty(), sel.mustCover());
        double p = AdaptiveModel.probability(0.5, task.b());
        assertThat(AdaptiveModel.inBand(p)).isTrue();
        assertThat(Math.abs(p - AdaptiveModel.TARGET_P)).isLessThan(0.06);
    }

    @Test
    void uncoveredCaseHasPriorityOverCloserP() {
        GeneratorRegistry registry = GeneratorRegistry.sortingYard();
        AdaptiveEngine engine = new AdaptiveEngine(registry, 11);
        String t01 = GeneratorRegistry.skillKey("T01");
        String t03 = GeneratorRegistry.skillKey("T03");
        // T01 sits exactly on target with everything covered; T03 is slightly off but must
        // cover KEY_TO_FRONT first.
        Map<String, SkillState> skills =
                Map.of(t01, new SkillState(t01, 0.9, 20), t03, new SkillState(t03, 0.5, 20));
        Set<CaseId> covered = new HashSet<>(allCovered("T03"));
        covered.remove(new CaseId("T03", "KEY_TO_FRONT"));
        Map<String, TopicMastery> m = mastery("T03", 0, covered);
        m.put("T01", new TopicMastery("T01", 3, allCovered("T01")));
        AdaptiveEngine.Selection sel = engine.next(skills, m, List.of("T01", "T03"), T0);
        assertThat(sel.topic()).isEqualTo("T03");
        assertThat(sel.mustCover()).containsExactly(new CaseId("T03", "KEY_TO_FRONT"));
    }

    @Test
    void singleTopicForcesFirstUncoveredCase() {
        GeneratorRegistry registry = GeneratorRegistry.sortingYard();
        AdaptiveEngine engine = new AdaptiveEngine(registry, 3);
        String t03 = GeneratorRegistry.skillKey("T03");
        Map<String, SkillState> skills = Map.of(t03, new SkillState(t03, 0.0, 0));
        Set<CaseId> covered = Set.of(new CaseId("T03", "ELEMENT_STAYS"),
                new CaseId("T03", "EQUAL_KEYS"));
        AdaptiveEngine.Selection sel =
                engine.next(skills, mastery("T03", 0, covered), List.of("T03"), T0);
        assertThat(sel.mustCover()).containsExactly(new CaseId("T03", "KEY_TO_FRONT"));
        Task task = registry.forTopic("T03").generate(sel.taskSeed(), sel.difficulty(), sel.mustCover());
        assertThat(task.covered()).contains(new CaseId("T03", "KEY_TO_FRONT"));
    }

    @Test
    void sameEngineIsDeterministic() {
        GeneratorRegistry registry = GeneratorRegistry.sortingYard();
        String t03 = GeneratorRegistry.skillKey("T03");
        Map<String, SkillState> skills = Map.of(t03, new SkillState(t03, 0.0, 0));
        AdaptiveEngine first = new AdaptiveEngine(registry, 42);
        AdaptiveEngine second = new AdaptiveEngine(registry, 42);
        assertThat(first.next(skills, mastery("T03", 0, Set.of()), List.of("T03"), T0))
                .isEqualTo(second.next(skills, mastery("T03", 0, Set.of()), List.of("T03"), T0));
    }

    @Test
    void noRepeatWithin24Hours() {
        GeneratorRegistry registry = GeneratorRegistry.sortingYard();
        AdaptiveEngine engine = new AdaptiveEngine(registry, 99);
        String t03 = GeneratorRegistry.skillKey("T03");
        Map<String, SkillState> skills = Map.of(t03, new SkillState(t03, 0.0, 0));
        Map<String, TopicMastery> m = mastery("T03", 0, Set.of());
        Set<Long> hashes = new HashSet<>();
        Instant now = T0;
        for (int i = 0; i < 12; i++) {
            AdaptiveEngine.Selection sel = engine.next(skills, m, List.of("T03"), now);
            Task task = registry.forTopic("T03").generate(sel.taskSeed(), sel.difficulty(),
                    sel.mustCover());
            assertThat(hashes.add(AdaptiveEngine.inputHash(task))).isTrue();
            now = now.plusSeconds(3600);
        }
    }

    @Test
    void mixedModeAlternatesAfterTwo() {
        GeneratorRegistry registry = GeneratorRegistry.sortingYard();
        AdaptiveEngine engine = new AdaptiveEngine(registry, 5);
        String t03 = GeneratorRegistry.skillKey("T03");
        String t04 = GeneratorRegistry.skillKey("T04");
        Map<String, SkillState> skills =
                Map.of(t03, new SkillState(t03, 0.0, 0), t04, new SkillState(t04, 10.0, 50));
        Map<String, TopicMastery> m = mastery("T04", 0, Set.of());
        m.put("T03", new TopicMastery("T03", 3, allCovered("T03")));
        List<String> picks = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            picks.add(engine.next(skills, m, List.of("T03", "T04"), T0).topic());
        }
        for (int i = 2; i < picks.size(); i++) {
            assertThat(picks.get(i).equals(picks.get(i - 1)) && picks.get(i).equals(picks.get(i - 2)))
                    .as("three in a row at " + i + ": " + picks).isFalse();
        }
        assertThat(picks).contains("T04");
    }

    @Test
    void lockedTopicsAreSkipped() {
        GeneratorRegistry registry = GeneratorRegistry.sortingYard();
        AdaptiveEngine engine = new AdaptiveEngine(registry, 5);
        String t09 = GeneratorRegistry.skillKey("T09");
        Map<String, SkillState> skills = Map.of(t09, new SkillState(t09, 0.0, 0));
        // T01 at level 0 locks everything that builds on it (T04 needs T02 and T03 too).
        Map<String, TopicMastery> locked = Map.of("T01", new TopicMastery("T01", 0, Set.of()));
        assertThatThrownBy(() -> engine.next(skills, locked, List.of("T04", "T09"), T0))
                .isInstanceOf(IllegalStateException.class);
        // Spec 12: T09 builds on insertion sort and on linked lists.
        assertThat(AdaptiveEngine.unlocked("T09", Map.of("T03", new TopicMastery("T03", 3, Set.of())))).isFalse();
        Map<String, TopicMastery> open = Map.of("T03", new TopicMastery("T03", 3, Set.of()),
                "T15", new TopicMastery("T15", 3, Set.of()));
        assertThat(AdaptiveEngine.unlocked("T09", open)).isTrue();
        AdaptiveEngine.Selection sel = engine.next(skills, open, List.of("T09"), T0);
        assertThat(sel.topic()).isEqualTo("T09");
    }

    @Test
    void everyMandatoryCaseCanBeForced() {
        GeneratorRegistry registry = GeneratorRegistry.sortingYard();
        for (String topic : registry.topics()) {
            for (CaseId id : AdaptiveEngine.uncoveredCases(topic, Set.of())) {
                boolean forced = false;
                for (long seed = 0; seed < 50 && !forced; seed++) {
                    Task task = registry.forTopic(topic).generate(seed, difficultyFor(topic),
                            Set.of(id));
                    forced = task.covered().contains(id);
                }
                assertThat(forced).as("forcing " + id).isTrue();
            }
        }
    }

    private static Set<CaseId> allCovered(String topic) {
        return new HashSet<>(AdaptiveEngine.uncoveredCases(topic, Set.of()));
    }

    private static Difficulty difficultyFor(String topic) {
        switch (topic) {
            case "T02":
                return new Difficulty(2, 2, 3, false);
            case "T07":
                return new Difficulty(8, 6, 3, false);
            case "T08":
                return new Difficulty(7, 3, 3, false);
            case "T09":
                return new Difficulty(10, 0, 3, false);
            case "T10":
                return new Difficulty(7, 9, 3, false);
            case "T13":
                return new Difficulty(8, 99, 3, false);
            case "T14":
                return new Difficulty(8, 99, 3, false);
            case "T15":
                return new Difficulty(6, 99, 3, false);
            case "T16":
                return new Difficulty(10, 99, 3, false);
            case "T17":
                return new Difficulty(9, 99, 3, false);
            case "T18":
                return new Difficulty(8, 99, 3, false);
            case "T19":
                return new Difficulty(10, 99, 3, false);
            case "T20":
                return new Difficulty(8, 99, 3, false);
            case "T21":
                return new Difficulty(10, 99, 3, false);
            case "T22":
                return new Difficulty(8, 99, 3, false);
            case "T23":
                return new Difficulty(11, 99, 3, false);
            case "T24":
                return new Difficulty(10, 99, 3, false);
            case "T25":
                return new Difficulty(10, 99, 3, false);
            case "T26":
                return new Difficulty(10, 99, 3, false);
            case "T27":
                return new Difficulty(9, 99, 3, false);
            case "T28":
                return new Difficulty(9, 99, 3, false);
            case "T29":
                return new Difficulty(10, 99, 3, false);
            case "T30":
                return new Difficulty(9, 99, 3, false);
            case "T11":
                return new Difficulty(9, 99, 3, false);
            case "T12":
                return new Difficulty(10, 99, 3, false);
            case "T01":
                return new Difficulty(8, 99, 3, false);
            case "T03":
                return new Difficulty(8, 99, 3, false);
            case "T04":
                return new Difficulty(8, 99, 3, false);
            case "T05":
                return new Difficulty(10, 9, 3, false);
            case "T06":
                return new Difficulty(8, 99, 3, false);
            default:
                throw new IllegalArgumentException(topic);
        }
    }

    @Test
    void mandatoryCasesAreCanonicalAndCoveredByUncovered() {
        for (String topic : GeneratorRegistry.sortingYard().topics()) {
            var mandatory = AdaptiveEngine.mandatoryCases(topic);
            assertThat(mandatory).isNotEmpty();
            var names = mandatory.stream().map(CaseId::name).toList();
            assertThat(names).doesNotHaveDuplicates();
            assertThat(names).isSorted();
            assertThat(AdaptiveEngine.uncoveredCases(topic, java.util.Set.of()))
                    .containsExactlyElementsOf(mandatory);
            var covered = new java.util.HashSet<>(mandatory);
            assertThat(AdaptiveEngine.uncoveredCases(topic, covered)).isEmpty();
        }
    }

    /** Every topic with a generator can be practised: the engine finds tasks for it, again and again. */
    @Test
    void everyRegisteredTopicCanBePractised() {
        GeneratorRegistry registry = GeneratorRegistry.sortingYard();
        Map<String, TopicMastery> mastered = new java.util.LinkedHashMap<>();
        for (String topic : registry.topics()) {
            mastered.put(topic, new TopicMastery(topic, 3, Set.of()));
        }
        for (String topic : registry.topics()) {
            codeworld.game.PracticeSession session = new codeworld.game.PracticeSession(topic, registry,
                    new SaveGame(mastered, Map.of(), Map.of(), 0, Map.of()), 7L);
            for (int i = 0; i < 20; i++) {
                Task task = session.nextTask(java.time.Instant.EPOCH.plusSeconds(60L * i));
                assertThat(task.topic()).isEqualTo(topic);
                assertThat(task.decisions()).isNotEmpty();
            }
        }
    }

    /** Spec 12: the dispatch topics build on heaps, on efficiency and on quicksort. */
    @Test
    void dispatchTopicsHaveTheirPrerequisites() {
        assertThat(AdaptiveEngine.prerequisites("T10")).containsExactly("T05");
        assertThat(AdaptiveEngine.prerequisites("T11")).containsExactly("T01");
        assertThat(AdaptiveEngine.prerequisites("T12")).containsExactly("T06");
    }
}
