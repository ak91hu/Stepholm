package codeworld.curriculum;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CurriculumTest {

    @Test
    void fortySevenTopicsWithUniqueIdsAndTitles() {
        assertThat(Topic.values()).hasSize(47);
        Set<String> titles = new HashSet<>();
        for (int i = 0; i < 47; i++) {
            Topic t = Topic.values()[i];
            assertThat(t.name()).isEqualTo(String.format("T%02d", i + 1));
            assertThat(t.huTitle()).isNotBlank();
            assertThat(titles.add(t.huTitle())).isTrue();
            assertThat(t.plannedSprint()).isBetween(1, SprintPlan.LAST_SPRINT);
        }
        assertThat(Topic.T03.huTitle()).isEqualTo("Beszúró rendezés");
        assertThat(Topic.T21.huTitle()).isEqualTo("Nyílt címzés: lineáris és négyzetes kipróbálás");
    }

    @Test
    void everySectorHasTopics() {
        Set<Sector> used = EnumSet.noneOf(Sector.class);
        for (Topic t : Topic.values()) {
            used.add(t.sector());
        }
        assertThat(used).containsExactlyInAnyOrder(Sector.values());
        assertThat(Sector.values()).hasSize(9);
        for (Sector s : Sector.values()) {
            assertThat(s.number()).isEqualTo(s.ordinal() + 1);
            assertThat(s.key()).matches("[a-z]+");
            assertThat(s.huName()).isNotBlank();
        }
    }

    @Test
    void sprintPlanIsCumulativeAndMonotone() {
        for (int s = 1; s < SprintPlan.LAST_SPRINT; s++) {
            Map<Topic, CoverageLevel> now = SprintPlan.requirements(s);
            Map<Topic, CoverageLevel> next = SprintPlan.requirements(s + 1);
            for (Map.Entry<Topic, CoverageLevel> e : now.entrySet()) {
                assertThat(next.get(e.getKey())).isNotNull();
                assertThat(next.get(e.getKey()).atLeast(e.getValue())).isTrue();
            }
        }
        assertThat(SprintPlan.requirements(1)).containsExactly(Map.entry(Topic.T03, CoverageLevel.PLAYABLE));
        assertThat(SprintPlan.requirements(2)).hasSize(9).containsEntry(Topic.T03, CoverageLevel.COMPLETE);
        assertThat(SprintPlan.requirements(8)).hasSize(47).allSatisfy((t, l) -> assertThat(l).isEqualTo(CoverageLevel.COMPLETE));
    }

    @Test
    void probes() {
        assertThat(SprintPlan.requiredProbes(1)).containsExactly("menu", "sector-map", "level-watch", "level-predict");
        assertThat(SprintPlan.probesUpTo(2)).hasSize(8);
        assertThatThrownBy(() -> SprintPlan.requiredProbes(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SprintPlan.requirements(9)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void registryDeclaresT01ToT30Coverage() {
        CoverageRegistry r = CoverageRegistry.current();
        assertThat(r.level(Topic.T03)).isEqualTo(CoverageLevel.COMPLETE);
        assertThat(r.entry(Topic.T03).evidence().levelIds()).containsExactly("T03-L1", "T03-L2", "T03-L3");
        assertThat(r.entry(Topic.T03).evidence().executeLevelIds())
                .containsExactly("T03-L1", "T03-L2", "T03-L3");
        assertThat(r.level(Topic.T01)).isEqualTo(CoverageLevel.COMPLETE);
        assertThat(r.entry(Topic.T01).evidence().algorithmClass()).isEqualTo("codeworld.growth.GrowthRace");
        assertThat(r.entry(Topic.T01).evidence().testClasses())
                .contains("codeworld.growth.GrowthRaceTest", "codeworld.growth.GrowthQuestionsTest");
        assertThat(r.entry(Topic.T01).evidence().levelIds()).containsExactly("T01-L1", "T01-L2", "T01-L3");
        assertThat(r.entry(Topic.T01).evidence().executeLevelIds()).isEmpty();
        assertThat(r.level(Topic.T02)).isEqualTo(CoverageLevel.COMPLETE);
        assertThat(r.entry(Topic.T02).evidence().algorithmClass()).isEqualTo("codeworld.growth.AsymptoticOrder");
        assertThat(r.entry(Topic.T02).evidence().testClasses())
                .contains("codeworld.growth.GrowthOrderTest", "codeworld.growth.RatioTest");
        assertThat(r.entry(Topic.T02).evidence().levelIds()).containsExactly("T02-L1", "T02-L2", "T02-L3");
        Map<Topic, String> engines = Map.of(Topic.T04, "MergeSort", Topic.T05, "HeapSort", Topic.T06, "QuickSort",
                Topic.T07, "CountingSort", Topic.T08, "RadixSort", Topic.T09, "BucketSort");
        for (Map.Entry<Topic, String> e : engines.entrySet()) {
            Evidence ev = r.entry(e.getKey()).evidence();
            assertThat(r.level(e.getKey())).isEqualTo(CoverageLevel.COMPLETE);
            assertThat(ev.algorithmClass()).isEqualTo("codeworld.algo.sort." + e.getValue());
            assertThat(ev.testClasses()).contains("codeworld.algo.sort." + e.getValue() + "Test",
                    "codeworld.learn.SortingBuggyModelsTest", "codeworld.content.LevelCatalogTest");
            assertThat(ev.levelIds()).containsExactly(e.getKey().name() + "-L1", e.getKey().name() + "-L2",
                    e.getKey().name() + "-L3");
            assertThat(ev.executeLevelIds()).containsExactly(e.getKey().name() + "-L1", e.getKey().name() + "-L2",
                    e.getKey().name() + "-L3");
            assertThat(ev.generatorClass()).isEqualTo("codeworld.learn." + e.getValue() + "Generator");
        }
        Evidence t10 = r.entry(Topic.T10).evidence();
        assertThat(r.level(Topic.T10)).isEqualTo(CoverageLevel.COMPLETE);
        assertThat(t10.algorithmClass()).isEqualTo("codeworld.algo.heap.PriorityQueue");
        assertThat(t10.testClasses()).contains("codeworld.algo.heap.PriorityQueueTest",
                "codeworld.learn.PrioritySelectBuggyModelsTest", "codeworld.content.LevelCatalogTest",
                "codeworld.content.PrioritySelectLevelsTest", "codeworld.learn.PriorityQueueGeneratorTest");
        assertThat(t10.levelIds()).containsExactly("T10-L1", "T10-L2", "T10-L3");
        assertThat(t10.generatorClass()).isEqualTo("codeworld.learn.PriorityQueueGenerator");
        assertThat(t10.generatorTestClass()).isEqualTo("codeworld.learn.PriorityQueueGeneratorTest");
        assertThat(t10.executeLevelIds()).containsExactly("T10-L1", "T10-L2", "T10-L3");
        Evidence t11 = r.entry(Topic.T11).evidence();
        assertThat(r.level(Topic.T11)).isEqualTo(CoverageLevel.COMPLETE);
        assertThat(t11.algorithmClass()).isEqualTo("codeworld.algo.select.MinMax");
        assertThat(t11.testClasses()).contains("codeworld.algo.select.MinMaxTest",
                "codeworld.learn.PrioritySelectBuggyModelsTest", "codeworld.content.LevelCatalogTest",
                "codeworld.content.PrioritySelectLevelsTest", "codeworld.learn.MinMaxGeneratorTest");
        assertThat(t11.levelIds()).containsExactly("T11-L1", "T11-L2", "T11-L3");
        assertThat(t11.generatorClass()).isEqualTo("codeworld.learn.MinMaxGenerator");
        assertThat(t11.generatorTestClass()).isEqualTo("codeworld.learn.MinMaxGeneratorTest");
        assertThat(t11.executeLevelIds()).containsExactly("T11-L1", "T11-L2", "T11-L3");
        Evidence t12 = r.entry(Topic.T12).evidence();
        assertThat(r.level(Topic.T12)).isEqualTo(CoverageLevel.COMPLETE);
        assertThat(t12.algorithmClass()).isEqualTo("codeworld.algo.select.RandomizedSelect");
        assertThat(t12.testClasses()).contains("codeworld.algo.select.RandomizedSelectTest",
                "codeworld.learn.PrioritySelectBuggyModelsTest", "codeworld.content.LevelCatalogTest",
                "codeworld.content.PrioritySelectLevelsTest", "codeworld.learn.SelectGeneratorTest");
        assertThat(t12.levelIds()).containsExactly("T12-L1", "T12-L2", "T12-L3");
        assertThat(t12.generatorClass()).isEqualTo("codeworld.learn.SelectGenerator");
        assertThat(t12.generatorTestClass()).isEqualTo("codeworld.learn.SelectGeneratorTest");
        assertThat(t12.executeLevelIds()).containsExactly("T12-L1", "T12-L2", "T12-L3");
        Evidence t13 = r.entry(Topic.T13).evidence();
        assertThat(r.level(Topic.T13)).isEqualTo(CoverageLevel.COMPLETE);
        assertThat(t13.algorithmClass()).isEqualTo("codeworld.algo.set.SortedArraySet");
        assertThat(t13.testClasses()).containsExactlyInAnyOrder("codeworld.algo.set.DynamicSetTest",
                "codeworld.learn.StructuresBuggyModelsTest", "codeworld.content.LevelCatalogTest",
                "codeworld.content.StructuresLevelsTest",
                "codeworld.learn.DynamicSetGeneratorTest");
        assertThat(t13.levelIds()).containsExactly("T13-L1", "T13-L2", "T13-L3");
        assertThat(t13.generatorClass()).isEqualTo("codeworld.learn.DynamicSetGenerator");
        assertThat(t13.generatorTestClass()).isEqualTo("codeworld.learn.DynamicSetGeneratorTest");
        assertThat(t13.executeLevelIds()).containsExactly("T13-L1", "T13-L2", "T13-L3");
        Evidence t14 = r.entry(Topic.T14).evidence();
        assertThat(r.level(Topic.T14)).isEqualTo(CoverageLevel.COMPLETE);
        assertThat(t14.algorithmClass()).isEqualTo("codeworld.algo.stack.ArrayStack");
        assertThat(t14.testClasses()).containsExactlyInAnyOrder(
                "codeworld.algo.stack.ArrayStackQueueTest", "codeworld.learn.StructuresBuggyModelsTest",
                "codeworld.content.LevelCatalogTest", "codeworld.content.StructuresLevelsTest",
                "codeworld.learn.StackQueueGeneratorTest");
        assertThat(t14.levelIds()).containsExactly("T14-L1", "T14-L2", "T14-L3");
        assertThat(t14.generatorClass()).isEqualTo("codeworld.learn.StackQueueGenerator");
        assertThat(t14.generatorTestClass()).isEqualTo(
                "codeworld.learn.StackQueueGeneratorTest");
        assertThat(t14.executeLevelIds()).containsExactly("T14-L1", "T14-L2", "T14-L3");
        Evidence t15 = r.entry(Topic.T15).evidence();
        assertThat(r.level(Topic.T15)).isEqualTo(CoverageLevel.COMPLETE);
        assertThat(t15.algorithmClass()).isEqualTo("codeworld.algo.list.SentinelList");
        assertThat(t15.testClasses()).containsExactlyInAnyOrder(
                "codeworld.algo.list.SentinelListTest",
                "codeworld.learn.StructuresBuggyModelsTest", "codeworld.content.LevelCatalogTest",
                "codeworld.content.StructuresLevelsTest", "codeworld.learn.ListGeneratorTest");
        assertThat(t15.levelIds()).containsExactly("T15-L1", "T15-L2", "T15-L3");
        assertThat(t15.generatorClass()).isEqualTo("codeworld.learn.ListGenerator");
        assertThat(t15.generatorTestClass()).isEqualTo("codeworld.learn.ListGeneratorTest");
        assertThat(t15.executeLevelIds()).containsExactly("T15-L1", "T15-L2", "T15-L3");
        Evidence t16 = r.entry(Topic.T16).evidence();
        assertThat(r.level(Topic.T16)).isEqualTo(CoverageLevel.COMPLETE);
        assertThat(t16.algorithmClass()).isEqualTo("codeworld.algo.objects.ArrayObjects");
        assertThat(t16.testClasses()).containsExactlyInAnyOrder(
                "codeworld.algo.objects.ArrayObjectsTest",
                "codeworld.learn.StructuresBuggyModelsTest", "codeworld.content.LevelCatalogTest",
                "codeworld.content.StructuresLevelsTest", "codeworld.learn.ObjectGeneratorTest");
        assertThat(t16.levelIds()).containsExactly("T16-L1", "T16-L2", "T16-L3");
        assertThat(t16.generatorClass()).isEqualTo("codeworld.learn.ObjectGenerator");
        assertThat(t16.generatorTestClass()).isEqualTo("codeworld.learn.ObjectGeneratorTest");
        assertThat(t16.executeLevelIds()).containsExactly("T16-L1", "T16-L2", "T16-L3");
        Evidence t17 = r.entry(Topic.T17).evidence();
        assertThat(r.level(Topic.T17)).isEqualTo(CoverageLevel.COMPLETE);
        assertThat(t17.algorithmClass()).isEqualTo("codeworld.algo.tree.LeftChildRightSibling");
        assertThat(t17.testClasses()).containsExactlyInAnyOrder(
                "codeworld.algo.tree.LeftChildRightSiblingTest",
                "codeworld.learn.StructuresBuggyModelsTest", "codeworld.content.LevelCatalogTest",
                "codeworld.content.StructuresLevelsTest", "codeworld.learn.TreeGeneratorTest");
        assertThat(t17.levelIds()).containsExactly("T17-L1", "T17-L2", "T17-L3");
        assertThat(t17.generatorClass()).isEqualTo("codeworld.learn.TreeGenerator");
        assertThat(t17.generatorTestClass()).isEqualTo("codeworld.learn.TreeGeneratorTest");
        assertThat(t17.executeLevelIds()).containsExactly("T17-L1", "T17-L2", "T17-L3");
        Evidence t18 = r.entry(Topic.T18).evidence();
        assertThat(r.level(Topic.T18)).isEqualTo(CoverageLevel.COMPLETE);
        assertThat(t18.algorithmClass()).isEqualTo("codeworld.algo.hash.DirectTable");
        assertThat(t18.testClasses()).containsExactlyInAnyOrder("codeworld.algo.hash.DirectTableTest",
                "codeworld.learn.StructuresBuggyModelsTest", "codeworld.content.LevelCatalogTest",
                "codeworld.content.StructuresLevelsTest", "codeworld.learn.HashGeneratorTest");
        assertThat(t18.levelIds()).containsExactly("T18-L1", "T18-L2", "T18-L3");
        assertThat(t18.generatorClass()).isEqualTo("codeworld.learn.HashGenerator");
        assertThat(t18.generatorTestClass()).isEqualTo("codeworld.learn.HashGeneratorTest");
        assertThat(t18.executeLevelIds()).isEmpty();
        Evidence t19 = r.entry(Topic.T19).evidence();
        assertThat(r.level(Topic.T19)).isEqualTo(CoverageLevel.COMPLETE);
        assertThat(t19.algorithmClass()).isEqualTo("codeworld.algo.hash.ChainedTable");
        assertThat(t19.testClasses()).containsExactlyInAnyOrder(
                "codeworld.algo.hash.ChainedTableTest",
                "codeworld.learn.StructuresBuggyModelsTest", "codeworld.content.LevelCatalogTest",
                "codeworld.content.StructuresLevelsTest", "codeworld.learn.HashGeneratorTest");
        assertThat(t19.levelIds()).containsExactly("T19-L1", "T19-L2", "T19-L3");
        assertThat(t19.generatorClass()).isEqualTo("codeworld.learn.HashGenerator");
        assertThat(t19.generatorTestClass()).isEqualTo("codeworld.learn.HashGeneratorTest");
        assertThat(t19.executeLevelIds()).containsExactly("T19-L1", "T19-L2", "T19-L3");
        Evidence t20 = r.entry(Topic.T20).evidence();
        assertThat(r.level(Topic.T20)).isEqualTo(CoverageLevel.COMPLETE);
        assertThat(t20.algorithmClass()).isEqualTo("codeworld.algo.hash.DivisionHash");
        assertThat(t20.testClasses()).containsExactlyInAnyOrder(
                "codeworld.algo.hash.HashFunctionTest",
                "codeworld.learn.StructuresBuggyModelsTest", "codeworld.content.LevelCatalogTest",
                "codeworld.content.StructuresLevelsTest", "codeworld.learn.HashGeneratorTest");
        assertThat(t20.levelIds()).containsExactly("T20-L1", "T20-L2", "T20-L3");
        assertThat(t20.generatorClass()).isEqualTo("codeworld.learn.HashGenerator");
        assertThat(t20.generatorTestClass()).isEqualTo("codeworld.learn.HashGeneratorTest");
        assertThat(t20.executeLevelIds()).isEmpty();
        Evidence t21 = r.entry(Topic.T21).evidence();
        assertThat(r.level(Topic.T21)).isEqualTo(CoverageLevel.COMPLETE);
        assertThat(t21.algorithmClass()).isEqualTo("codeworld.algo.hash.LinearProbing");
        assertThat(t21.testClasses()).containsExactlyInAnyOrder(
                "codeworld.algo.hash.OpenAddressingTest",
                "codeworld.learn.StructuresBuggyModelsTest", "codeworld.content.LevelCatalogTest",
                "codeworld.content.StructuresLevelsTest", "codeworld.learn.HashGeneratorTest");
        assertThat(t21.levelIds()).containsExactly("T21-L1", "T21-L2", "T21-L3");
        assertThat(t21.generatorClass()).isEqualTo("codeworld.learn.HashGenerator");
        assertThat(t21.generatorTestClass()).isEqualTo("codeworld.learn.HashGeneratorTest");
        assertThat(t21.executeLevelIds()).containsExactly("T21-L1", "T21-L2", "T21-L3");
        Evidence t22 = r.entry(Topic.T22).evidence();
        assertThat(r.level(Topic.T22)).isEqualTo(CoverageLevel.COMPLETE);
        assertThat(t22.algorithmClass()).isEqualTo("codeworld.algo.hash.DoubleHashing");
        assertThat(t22.testClasses()).containsExactlyInAnyOrder(
                "codeworld.algo.hash.OpenAddressingTest",
                "codeworld.learn.StructuresBuggyModelsTest", "codeworld.content.LevelCatalogTest",
                "codeworld.content.StructuresLevelsTest", "codeworld.learn.HashGeneratorTest");
        assertThat(t22.levelIds()).containsExactly("T22-L1", "T22-L2", "T22-L3");
        assertThat(t22.generatorClass()).isEqualTo("codeworld.learn.HashGenerator");
        assertThat(t22.generatorTestClass()).isEqualTo("codeworld.learn.HashGeneratorTest");
        assertThat(t22.executeLevelIds()).containsExactly("T22-L1", "T22-L2", "T22-L3");
        Evidence t23 = r.entry(Topic.T23).evidence();
        assertThat(r.level(Topic.T23)).isEqualTo(CoverageLevel.COMPLETE);
        assertThat(t23.algorithmClass()).isEqualTo("codeworld.algo.tree.BinarySearchTree");
        assertThat(t23.testClasses()).containsExactlyInAnyOrder(
                "codeworld.algo.tree.BinarySearchTreeTest",
                "codeworld.learn.ForestBuggyModelsTest", "codeworld.content.LevelCatalogTest",
                "codeworld.content.TreeLevelsTest", "codeworld.learn.BstTraversalGeneratorTest");
        assertThat(t23.levelIds()).containsExactly("T23-L1", "T23-L2", "T23-L3");
        assertThat(t23.generatorClass()).isEqualTo("codeworld.learn.BstTraversalGenerator");
        assertThat(t23.generatorTestClass()).isEqualTo("codeworld.learn.BstTraversalGeneratorTest");
        assertThat(t23.executeLevelIds()).containsExactly("T23-L1", "T23-L2", "T23-L3");
        Evidence t24 = r.entry(Topic.T24).evidence();
        assertThat(r.level(Topic.T24)).isEqualTo(CoverageLevel.COMPLETE);
        assertThat(t24.algorithmClass()).isEqualTo("codeworld.algo.tree.BinarySearchTree");
        assertThat(t24.testClasses()).containsExactlyInAnyOrder(
                "codeworld.algo.tree.BinarySearchTreeTest",
                "codeworld.learn.ForestBuggyModelsTest", "codeworld.content.LevelCatalogTest",
                "codeworld.content.TreeLevelsTest", "codeworld.learn.BstSearchGeneratorTest");
        assertThat(t24.levelIds()).containsExactly("T24-L1", "T24-L2", "T24-L3");
        assertThat(t24.generatorClass()).isEqualTo("codeworld.learn.BstSearchGenerator");
        assertThat(t24.generatorTestClass()).isEqualTo("codeworld.learn.BstSearchGeneratorTest");
        assertThat(t24.executeLevelIds()).containsExactly("T24-L1", "T24-L2", "T24-L3");
        Evidence t25 = r.entry(Topic.T25).evidence();
        assertThat(r.level(Topic.T25)).isEqualTo(CoverageLevel.COMPLETE);
        assertThat(t25.algorithmClass()).isEqualTo("codeworld.algo.tree.BinarySearchTree");
        assertThat(t25.testClasses()).containsExactlyInAnyOrder(
                "codeworld.algo.tree.BinarySearchTreeTest",
                "codeworld.learn.ForestBuggyModelsTest", "codeworld.content.LevelCatalogTest",
                "codeworld.content.TreeLevelsTest", "codeworld.learn.BstSuccessorGeneratorTest");
        assertThat(t25.levelIds()).containsExactly("T25-L1", "T25-L2", "T25-L3");
        assertThat(t25.generatorClass()).isEqualTo("codeworld.learn.BstSuccessorGenerator");
        assertThat(t25.generatorTestClass()).isEqualTo("codeworld.learn.BstSuccessorGeneratorTest");
        assertThat(t25.executeLevelIds()).containsExactly("T25-L1", "T25-L2", "T25-L3");
        Evidence t26 = r.entry(Topic.T26).evidence();
        assertThat(r.level(Topic.T26)).isEqualTo(CoverageLevel.COMPLETE);
        assertThat(t26.algorithmClass()).isEqualTo("codeworld.algo.tree.BstInsertDelete");
        assertThat(t26.testClasses()).containsExactlyInAnyOrder(
                "codeworld.algo.tree.BstInsertDeleteTest",
                "codeworld.learn.ForestBuggyModelsTest", "codeworld.content.LevelCatalogTest",
                "codeworld.content.TreeLevelsTest", "codeworld.learn.BstInsertDeleteGeneratorTest");
        assertThat(t26.levelIds()).containsExactly("T26-L1", "T26-L2", "T26-L3");
        assertThat(t26.generatorClass()).isEqualTo("codeworld.learn.BstInsertDeleteGenerator");
        assertThat(t26.generatorTestClass()).isEqualTo("codeworld.learn.BstInsertDeleteGeneratorTest");
        assertThat(t26.executeLevelIds()).containsExactly("T26-L1", "T26-L2", "T26-L3");
        Evidence t27 = r.entry(Topic.T27).evidence();
        assertThat(r.level(Topic.T27)).isEqualTo(CoverageLevel.COMPLETE);
        assertThat(t27.algorithmClass()).isEqualTo("codeworld.algo.tree.RedBlackTree");
        assertThat(t27.testClasses()).containsExactlyInAnyOrder(
                "codeworld.algo.tree.RedBlackTreeTest",
                "codeworld.learn.ForestBuggyModelsTest", "codeworld.content.LevelCatalogTest",
                "codeworld.content.TreeLevelsTest", "codeworld.learn.RedBlackRotateGeneratorTest");
        assertThat(t27.levelIds()).containsExactly("T27-L1", "T27-L2", "T27-L3");
        assertThat(t27.generatorClass()).isEqualTo("codeworld.learn.RedBlackRotateGenerator");
        assertThat(t27.generatorTestClass()).isEqualTo("codeworld.learn.RedBlackRotateGeneratorTest");
        assertThat(t27.executeLevelIds()).containsExactly("T27-L1", "T27-L2", "T27-L3");
        Evidence t28 = r.entry(Topic.T28).evidence();
        assertThat(r.level(Topic.T28)).isEqualTo(CoverageLevel.COMPLETE);
        assertThat(t28.algorithmClass()).isEqualTo("codeworld.algo.tree.RedBlackTree");
        assertThat(t28.testClasses()).containsExactlyInAnyOrder(
                "codeworld.algo.tree.RedBlackTreeTest",
                "codeworld.learn.ForestBuggyModelsTest", "codeworld.content.LevelCatalogTest",
                "codeworld.content.TreeLevelsTest", "codeworld.learn.RedBlackInsertGeneratorTest");
        assertThat(t28.levelIds()).containsExactly("T28-L1", "T28-L2", "T28-L3");
        assertThat(t28.generatorClass()).isEqualTo("codeworld.learn.RedBlackInsertGenerator");
        assertThat(t28.generatorTestClass()).isEqualTo("codeworld.learn.RedBlackInsertGeneratorTest");
        assertThat(t28.executeLevelIds()).containsExactly("T28-L1", "T28-L2", "T28-L3");
        Evidence t29 = r.entry(Topic.T29).evidence();
        assertThat(r.level(Topic.T29)).isEqualTo(CoverageLevel.COMPLETE);
        assertThat(t29.algorithmClass()).isEqualTo("codeworld.algo.tree.OrderStatisticTree");
        assertThat(t29.testClasses()).containsExactlyInAnyOrder(
                "codeworld.algo.tree.OrderStatisticTreeTest",
                "codeworld.learn.ForestBuggyModelsTest", "codeworld.content.LevelCatalogTest",
                "codeworld.content.TreeLevelsTest", "codeworld.learn.OrderStatisticGeneratorTest");
        assertThat(t29.levelIds()).containsExactly("T29-L1", "T29-L2", "T29-L3");
        assertThat(t29.generatorClass()).isEqualTo("codeworld.learn.OrderStatisticGenerator");
        assertThat(t29.generatorTestClass()).isEqualTo("codeworld.learn.OrderStatisticGeneratorTest");
        assertThat(t29.executeLevelIds()).containsExactly("T29-L1", "T29-L2", "T29-L3");
        Evidence t30 = r.entry(Topic.T30).evidence();
        assertThat(r.level(Topic.T30)).isEqualTo(CoverageLevel.COMPLETE);
        assertThat(t30.algorithmClass()).isEqualTo("codeworld.algo.tree.IntervalTree");
        assertThat(t30.testClasses()).containsExactlyInAnyOrder(
                "codeworld.algo.tree.IntervalTreeTest",
                "codeworld.learn.ForestBuggyModelsTest", "codeworld.content.LevelCatalogTest",
                "codeworld.content.TreeLevelsTest", "codeworld.learn.IntervalSearchGeneratorTest");
        assertThat(t30.levelIds()).containsExactly("T30-L1", "T30-L2", "T30-L3");
        assertThat(t30.generatorClass()).isEqualTo("codeworld.learn.IntervalSearchGenerator");
        assertThat(t30.generatorTestClass()).isEqualTo("codeworld.learn.IntervalSearchGeneratorTest");
        assertThat(t30.executeLevelIds()).containsExactly("T30-L1", "T30-L2", "T30-L3");
        for (Topic t : Topic.values()) {
            if (t != Topic.T03 && t != Topic.T01 && t != Topic.T02 && t != Topic.T10 && t != Topic.T11
                    && t != Topic.T12 && t != Topic.T13 && t != Topic.T14 && t != Topic.T15
                    && t != Topic.T16 && t != Topic.T17 && t != Topic.T18 && t != Topic.T19 && t != Topic.T20 && t != Topic.T21
                    && t != Topic.T22 && t != Topic.T23 && t != Topic.T24 && t != Topic.T25
                    && t != Topic.T26 && t != Topic.T27 && t != Topic.T28
                    && t != Topic.T29 && t != Topic.T30 && !engines.containsKey(t)) {
                assertThat(r.level(t)).isEqualTo(CoverageLevel.NONE);
            }
        }
        CoverageRegistry custom = CoverageRegistry.of(Map.of(Topic.T01,
                new CoverageRegistry.Entry(CoverageLevel.ENGINE, new Evidence(null, List.of("X"), List.of(),
                        null, null, List.of()))));
        assertThat(custom.level(Topic.T01)).isEqualTo(CoverageLevel.ENGINE);
        assertThat(custom.entry(Topic.T01).evidence().algorithmClass()).isEmpty();
        assertThat(custom.entries()).hasSize(47);
    }

    @Test
    void levelOrdering() {
        assertThat(CoverageLevel.COMPLETE.atLeast(CoverageLevel.PLAYABLE)).isTrue();
        assertThat(CoverageLevel.NONE.atLeast(CoverageLevel.ENGINE)).isFalse();
    }

    @Test
    void reportListsEveryTopic(@TempDir Path dir) throws Exception {
        String md = new CoverageReport(CoverageRegistry.current()).markdown();
        assertThat(md).contains("| T03 | Beszúró rendezés | Rendezőpályaudvar | COMPLETE |");
        assertThat(md).contains("`InsertionSort`").contains("szintek: T03-L1, T03-L2, T03-L3");
        assertThat(md).contains("| T01 | Algoritmusok hatékonysága | Rendezőpályaudvar | COMPLETE |");
        assertThat(md).contains("| T02 | Aszimptotikus függvényosztályok | Rendezőpályaudvar | COMPLETE |");
        assertThat(md).contains("`GrowthRace`").contains("szintek: T01-L1, T01-L2, T01-L3");
        assertThat(md).contains("`AsymptoticOrder`").contains("szintek: T02-L1, T02-L2, T02-L3");
        assertThat(md).contains("| T04 | Összefésülő rendezés | Rendezőpályaudvar | COMPLETE |");
        assertThat(md).contains("szintek: T04-L1, T04-L2, T04-L3");
        assertThat(md).contains("szintek: T09-L1, T09-L2, T09-L3");
        assertThat(md).contains("| T10 |").contains("COMPLETE");
        assertThat(md).contains("| T47 |").contains("- NONE: 17").contains("- ENGINE: 0")
                .contains("- COMPLETE: 30");
        Path out = dir.resolve("sub/coverage.md");
        WriteCoverageReport.main(new String[] {out.toString()});
        assertThat(Files.readString(out, StandardCharsets.UTF_8)).isEqualTo(md);
    }
}
