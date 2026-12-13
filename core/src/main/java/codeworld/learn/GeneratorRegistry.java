package codeworld.learn;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Task generators of T01–T09 by topic id (spec 4.7). The registry is immutable; the topic
 * string selects the generator, so the adaptive engine and the practice session never
 * branch on topic names themselves.
 */
public final class GeneratorRegistry {

    private final Map<String, TaskGenerator> generators;

    public GeneratorRegistry(List<TaskGenerator> generators) {
        Map<String, TaskGenerator> m = new TreeMap<>();
        for (TaskGenerator g : generators) {
            if (m.containsKey(g.topic())) {
                throw new IllegalArgumentException("Duplicate generator for " + g.topic());
            }
            m.put(g.topic(), g);
        }
        this.generators = Map.copyOf(m);
    }

    /** Registry with the generators of the sorting yard, the dispatcher and the warehouse (T01–T13). */
    public static GeneratorRegistry sortingYard() {
        return new GeneratorRegistry(List.of(new EfficiencyGenerator(), new AsymptoticGenerator(),
                new InsertionSortGenerator(), new MergeSortGenerator(), new HeapSortGenerator(),
                new QuickSortGenerator(), new CountingSortGenerator(), new RadixSortGenerator(),
                new BucketSortGenerator(), new PriorityQueueGenerator(), new MinMaxGenerator(),
                new SelectGenerator(), new DynamicSetGenerator(), new StackQueueGenerator(),
                new ListGenerator(), new HashGenerator("T18"), new HashGenerator("T19"),
                new HashGenerator("T20"), new HashGenerator("T21"), new HashGenerator("T22"),
                new ObjectGenerator(), new TreeGenerator(), new BstTraversalGenerator(),
                new BstSearchGenerator(), new BstSuccessorGenerator(),
                new BstInsertDeleteGenerator(), new RedBlackRotateGenerator(),
                new RedBlackInsertGenerator(), new OrderStatisticGenerator(),
                new IntervalSearchGenerator()));
    }

    /** Generator of the topic; throws for unknown topics. */
    public TaskGenerator forTopic(String topic) {
        TaskGenerator g = generators.get(topic);
        if (g == null) {
            throw new IllegalArgumentException("No generator for topic " + topic);
        }
        return g;
    }

    public boolean hasTopic(String topic) {
        return generators.containsKey(topic);
    }

    /** Topics in canonical order. */
    public List<String> topics() {
        return new ArrayList<>(generators.keySet());
    }

    /**
     * Decision type behind the b estimate of the topic's generator (spec 3.5): the same type
     * the generator passes to {@link AdaptiveModel#difficulty}.
     */
    public static DecisionType decisionType(String topic) {
        switch (topic) {
            case "T01":
            case "T03":
            case "T04":
            case "T05":
            case "T06":
            case "T10":
            case "T11":
            case "T13":
            case "T24":
            case "T25":
            case "T26":
            case "T30":
                return DecisionType.COMPARE_SHIFT_SWAP;
            case "T02":
            case "T28":
                return DecisionType.CASE_IDENTIFICATION;
            case "T07":
            case "T08":
            case "T09":
            case "T12":
            case "T14":
            case "T15":
            case "T16":
            case "T17":
            case "T18":
            case "T23":
            case "T27":
            case "T29":
                return DecisionType.INDEX_ADDRESS;
            case "T19":
                return DecisionType.TABLE_CELL;
            case "T20":
            case "T21":
            case "T22":
                return DecisionType.MODULAR_STEP;
            default:
                throw new IllegalArgumentException("No decision type for topic " + topic);
        }
    }

    /** Skill key of the topic: topic × decision type (spec 3.5). */
    public static String skillKey(String topic) {
        return topic + "/" + decisionType(topic).name();
    }
}
