package codeworld.content.quiz;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.heap.PriorityQueue;
import codeworld.algo.heap.PriorityQueue.Op;
import codeworld.algo.hash.ChainedTable;
import codeworld.algo.hash.DirectTable;
import codeworld.algo.hash.DivisionHash;
import codeworld.algo.hash.DoubleHashing;
import codeworld.algo.hash.LinearProbing;
import codeworld.algo.hash.MultiplicationHash;
import codeworld.algo.hash.OpenAddressTable;
import codeworld.algo.list.SentinelList;
import codeworld.algo.objects.ArrayObjects;
import codeworld.algo.select.MinMax;
import codeworld.algo.select.RandomizedSelect;
import codeworld.algo.set.Operation;
import codeworld.algo.set.OperationCard;
import codeworld.algo.set.SortedArraySet;
import codeworld.algo.sort.CountingSort;
import codeworld.algo.sort.HeapSort;
import codeworld.algo.sort.InsertionSort;
import codeworld.algo.sort.MergeSort;
import codeworld.algo.sort.QuickSort;
import codeworld.algo.sort.RadixSort;
import codeworld.algo.stack.ArrayQueue;
import codeworld.algo.stack.ArrayStack;
import codeworld.algo.stack.QueueCard;
import codeworld.algo.stack.QueueOperation;
import codeworld.algo.stack.StackCard;
import codeworld.algo.stack.StackOperation;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Hundredths;
import codeworld.algo.trace.SeededInputs;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import codeworld.algo.trace.TracedIntArray;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.tree.BinarySearchTree;
import codeworld.algo.tree.BstInsertDelete;
import codeworld.algo.tree.IntervalTree;
import codeworld.algo.tree.LeftChildRightSibling;
import codeworld.algo.tree.OrderStatisticTree;
import codeworld.algo.tree.RedBlackTree;
import codeworld.content.Level;
import codeworld.content.LevelCatalog;
import codeworld.content.LevelInput;
import codeworld.content.Narration;
import codeworld.curriculum.Topic;
import codeworld.growth.AsymptoticOrder;
import codeworld.growth.GrowthFunction;
import codeworld.growth.GrowthRace;
import codeworld.i18n.Lang;
import codeworld.i18n.Numerals;
import codeworld.learn.BstInsertDeleteGenerator;
import codeworld.learn.BstSearchGenerator;
import codeworld.learn.BstSuccessorGenerator;
import codeworld.learn.BstTraversalGenerator;
import codeworld.learn.HashGenerator;
import codeworld.learn.IntervalSearchGenerator;
import codeworld.learn.OrderStatisticGenerator;
import codeworld.learn.RedBlackInsertGenerator;
import codeworld.learn.RedBlackRotateGenerator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Spec 2 (COMPLETE needs at least 3 quiz questions per topic), 3.11 (texts, numbers only
 * from computed values, author/reviewer) and 9.6 S12 (seeded 5-question quizzes, no
 * repetition within a day) for the theory-quiz bank of T01–T09.
 */
class QuizBankTest {

    private static final QuizBank HU = QuizBank.load(Lang.HU);
    private static final QuizBank EN = QuizBank.load(Lang.EN);

    private static final Pattern ID = Pattern.compile("T(\\d\\d)-Q([1-9])");
    private static final Pattern ARRAY = Pattern.compile("⟨([^⟩]*)⟩");
    private static final Pattern HAND_WRITTEN_HU = Pattern.compile("\\d+(\\.|-[a-záéíóöőúüű]+)(\\s|$)");
    private static final Pattern ARTICLE_BEFORE_NUMBER_EN = Pattern.compile("\\b[Aa]n? \\d");

    // Loading, schema and parity -------------------------------------------------

    @Test
    void threeQuestionsPerTopicInBothLanguages() {
        assertThat(HU.questions()).hasSize(90);
        assertThat(EN.questions()).hasSize(90);
        for (int t = 1; t <= 30; t++) {
            Topic topic = Topic.valueOf(String.format("T%02d", t));
            assertThat(HU.count(topic)).as("hu " + topic).isGreaterThanOrEqualTo(3);
            assertThat(EN.count(topic)).as("en " + topic).isGreaterThanOrEqualTo(3);
        }
    }

    @Test
    void parityIsClean() {
        assertThat(QuizBank.parity(HU, EN)).isEmpty();
        assertThat(QuizBank.parity(HU, HU)).isEmpty();
        for (QuizQuestion hu : HU.questions()) {
            QuizQuestion en = EN.byId(hu.id());
            assertThat(en.options()).hasSize(4);
            assertThat(hu.options()).hasSize(4);
            assertThat(en.correct()).isEqualTo(hu.correct());
            assertThat(en.topic()).isEqualTo(hu.topic());
        }
    }

    @Test
    void schemaIsValid() {
        for (QuizBank bank : List.of(HU, EN)) {
            for (QuizQuestion q : bank.questions()) {
                Matcher id = ID.matcher(q.id());
                assertThat(id.matches()).as(q.id()).isTrue();
                assertThat(Integer.parseInt(id.group(1))).isBetween(1, 30);
                assertThat(q.topic()).isEqualTo(Topic.valueOf("T" + id.group(1)));
                assertThat(q.options()).hasSize(4);
                assertThat(q.answer().misconception()).isBlank();
                for (int i = 0; i < 4; i++) {
                    if (i != q.correct()) {
                        assertThat(q.options().get(i).misconception()).as(q.id() + " option " + i).isNotBlank();
                    }
                }
                assertThat(optionTexts(q)).doesNotHaveDuplicates();
                assertThat(q.chapter()).isNotBlank();
                assertThat(q.stem()).isNotBlank();
                assertThat(q.hint()).isNotBlank();
                assertThat(q.author()).isNotBlank();
                assertThat(q.reviewer()).isNotBlank();
                assertThat(q.explanation()).hasSizeLessThanOrEqualTo(220);
                assertThat(q.explanation()).endsWith(".");
                assertThat(sentences(q.explanation())).as(q.id()).isLessThanOrEqualTo(2);
            }
        }
    }

    @Test
    void unknownIdThrows() {
        assertThatThrownBy(() -> HU.byId("T01-Q9")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> QuizBank.parse(Lang.HU, "{\"lang\":\"en\",\"items\":[]}"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> QuizBank.parse(Lang.HU, "{\"lang\":\"hu\",\"items\":[{\"id\":\"T01-Q1\"}]}"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void loaderAndModelRejectBadData() {
        String item = "{\"id\":\"T01-Q1\",\"topic\":\"T01\",\"chapter\":\"c\",\"stem\":\"s\","
                + "\"options\":[{\"text\":\"a\",\"why\":\"\"},{\"text\":\"b\",\"why\":\"w\"}],"
                + "\"correct\":0,\"explanation\":\"e.\",\"hint\":\"h\",\"author\":\"a\",\"reviewer\":\"r\"}";
        QuizBank one = QuizBank.parse(Lang.HU, "{\"lang\":\"hu\",\"items\":[" + item + "]}");
        assertThat(one.questions()).hasSize(1);
        assertThatThrownBy(
                () -> QuizBank.parse(Lang.HU, "{\"lang\":\"hu\",\"items\":[" + item + "," + item + "]}"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("duplicate");
        assertThatThrownBy(() -> QuizBank.parse(Lang.HU,
                "{\"lang\":\"hu\",\"items\":[" + item.replace("\"topic\":\"T01\"", "\"topic\":\"T99\"") + "]}"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> QuizBank.parse(Lang.HU,
                "{\"lang\":\"hu\",\"items\":[" + item.replace("\"correct\":0", "\"correct\":5") + "]}"))
                .isInstanceOf(IllegalArgumentException.class);
        QuizQuestion.Option wrong = new QuizQuestion.Option("b", "w");
        QuizQuestion.Option right = new QuizQuestion.Option("a", "");
        assertThatThrownBy(() -> new QuizQuestion.Option("", "w")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new QuizQuestion("T01-Q1", Topic.T01, "c", "s",
                List.of(new QuizQuestion.Option("a", "w"), new QuizQuestion.Option("b", "x")), 0, "e.",
                "h", "a", "r")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("correct option with a misconception");
        assertThatThrownBy(() -> new QuizQuestion("T01-Q1", Topic.T01, "c", "s", List.of(right, right), 0, "e.",
                "h", "a", "r")).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("without a misconception");
        assertThatThrownBy(() -> new QuizQuestion("T01-Q1", Topic.T01, "", "s", List.of(right, wrong), 0, "e.",
                "h", "a", "r")).isInstanceOf(IllegalArgumentException.class);
    }

    // Seeded quizzes -------------------------------------------------------------

    @Test
    void quizIsSeededAndStaysInUnlockedTopics() {
        Set<Topic> unlocked = EnumSet.range(Topic.T01, Topic.T09);
        List<QuizQuestion> a = HU.quiz(7, unlocked, Set.of(), QuizBank.QUIZ_SIZE);
        List<QuizQuestion> b = HU.quiz(7, unlocked, Set.of(), QuizBank.QUIZ_SIZE);
        assertThat(a).hasSize(QuizBank.QUIZ_SIZE);
        assertThat(ids(a)).containsExactlyElementsOf(ids(b));
        assertThat(ids(a)).doesNotHaveDuplicates();
        for (QuizQuestion q : a) {
            assertThat(unlocked).contains(q.topic());
        }
        Set<Topic> two = EnumSet.of(Topic.T01, Topic.T02);
        assertThat(HU.quiz(7, two, Set.of(), QuizBank.QUIZ_SIZE)).hasSize(QuizBank.QUIZ_SIZE);
        for (QuizQuestion q : HU.quiz(7, two, Set.of(), QuizBank.QUIZ_SIZE)) {
            assertThat(two).contains(q.topic());
        }
        assertThat(HU.quiz(7, EnumSet.noneOf(Topic.class), Set.of(), QuizBank.QUIZ_SIZE)).isEmpty();
    }

    @Test
    void quizSkipsQuestionsAskedToday() {
        Set<Topic> unlocked = EnumSet.range(Topic.T01, Topic.T09);
        Set<String> asked = Set.of("T01-Q1", "T01-Q2", "T01-Q3");
        List<QuizQuestion> quiz = HU.quiz(7, unlocked, asked, QuizBank.QUIZ_SIZE);
        assertThat(quiz).hasSize(QuizBank.QUIZ_SIZE);
        assertThat(ids(quiz)).doesNotContainAnyElementsOf(asked);
        Set<String> almostAll = new HashSet<>(ids(HU.questions()));
        almostAll.remove("T01-Q1");
        almostAll.remove("T01-Q2");
        List<QuizQuestion> rest = HU.quiz(7, unlocked, almostAll, QuizBank.QUIZ_SIZE);
        assertThat(ids(rest)).containsExactlyInAnyOrder("T01-Q1", "T01-Q2");
    }

    // Numbers come from the core functions ---------------------------------------

    @Test
    void insertionWorstCaseIsTriangular() {
        int n = 32;
        long expected = GrowthRace.worstCaseComparisons(n);
        assertThat(new InsertionSort().run(SeededInputs.reversed(n), 11).metrics().compares())
                .isEqualTo((int) expected);
        checkNumber("T01-Q1", String.valueOf(expected), String.valueOf(expected));
    }

    @Test
    void mergeBoundIsNLogN() {
        int n = 32;
        int bound = GrowthRace.mergeComparisonBound(n);
        assertThat(new MergeSort().run(SeededInputs.reversed(n), 11).metrics().compares()).isEqualTo(bound);
        checkNumber("T01-Q2", String.valueOf(bound), String.valueOf(bound));
    }

    @Test
    void insertionBestCaseIsLinear() {
        int n = 8;
        int compares = new InsertionSort().run(SeededInputs.nearlySorted(n, 0, 5), 5).metrics().compares();
        assertThat(compares).isEqualTo(n - 1);
        checkNumber("T01-Q3", String.valueOf(compares), String.valueOf(compares));
    }

    @Test
    void growthOrderOfFourFunctions() {
        List<GrowthFunction> slowToFast = List.of(GrowthFunction.lg(), GrowthFunction.n(),
                GrowthFunction.product(GrowthFunction.n(), GrowthFunction.lg()), GrowthFunction.power(2));
        for (int i = 0; i + 1 < slowToFast.size(); i++) {
            assertThat(AsymptoticOrder.compare(slowToFast.get(i), slowToFast.get(i + 1)))
                    .isEqualTo(AsymptoticOrder.LESS);
        }
        QuizQuestion hu = HU.byId("T02-Q1");
        assertThat(hu.options().get(hu.correct()).text()).isEqualTo("lg n, n, n lg n, n²");
        for (int i = 0; i < 4; i++) {
            if (i != hu.correct()) {
                assertThat(isSortedFormulas(hu.options().get(i).text())).isFalse();
            }
        }
        assertThat(isSortedFormulas(hu.options().get(hu.correct()).text())).isTrue();
    }

    @Test
    void thetaClaimsAreChecked() {
        GrowthFunction f = GrowthFunction.sum(
                GrowthFunction.product(GrowthFunction.constant(2), GrowthFunction.power(2)),
                GrowthFunction.product(GrowthFunction.constant(5), GrowthFunction.n()));
        assertThat(AsymptoticOrder.compare(f, GrowthFunction.power(2))).isEqualTo(AsymptoticOrder.THETA);
        assertThat(AsymptoticOrder.compare(f, GrowthFunction.power(3))).isEqualTo(AsymptoticOrder.LESS);
        assertThat(AsymptoticOrder.compare(f, GrowthFunction.n())).isEqualTo(AsymptoticOrder.GREATER);
        assertThat(AsymptoticOrder.compare(GrowthFunction.power(3), GrowthFunction.power(2)))
                .isEqualTo(AsymptoticOrder.GREATER);
        for (String id : List.of("T02-Q2", "T02-Q3")) {
            for (Lang lang : Lang.values()) {
                QuizBank bank = lang == Lang.HU ? HU : EN;
                QuizQuestion q = bank.byId(id);
                for (int i = 0; i < q.options().size(); i++) {
                    assertThat(claimTrue(q.options().get(i).text()))
                            .as(lang + " " + id + " option " + i).isEqualTo(i == q.correct());
                }
            }
        }
    }

    /** Truth value of an “f = O|Θ|Ω(g)” option, computed with the core functions. */
    private static boolean claimTrue(String option) {
        String[] sides = option.split(" = ");
        GrowthFunction lhs = formula(sides[0].trim());
        String rhs = sides[1].trim();
        String kind = rhs.substring(0, 1);
        GrowthFunction g = formula(rhs.substring(2, rhs.length() - 1));
        AsymptoticOrder order = AsymptoticOrder.compare(lhs, g);
        switch (kind) {
            case "Θ":
                return order == AsymptoticOrder.THETA;
            case "O":
                return order == AsymptoticOrder.LESS || order == AsymptoticOrder.THETA;
            case "Ω":
                return order == AsymptoticOrder.GREATER || order == AsymptoticOrder.THETA;
            default:
                throw new IllegalArgumentException("bad claim: " + option);
        }
    }

    @Test
    void textbookInsertionSortCountsAreMeasured() {
        int[] input = intsIn(HU.byId("T03-Q1").stem());
        Trace t = new InsertionSort().run(input, 0);
        assertThat(t.finalValues()).isSorted();
        assertThat(t.metrics().compares()).isEqualTo(12);
        assertThat(Narration.shifts(t, t.size())).isEqualTo(9);
        checkNumber("T03-Q1", String.valueOf(t.metrics().compares()), String.valueOf(t.metrics().compares()));
        checkNumber("T03-Q2", String.valueOf(Narration.shifts(t, t.size())), String.valueOf(Narration.shifts(t, t.size())));
    }

    @Test
    void mergeSortCountsAreMeasured() {
        Trace t = new MergeSort().run(SeededInputs.reversed(8), 11);
        assertThat(t.metrics().compares()).isEqualTo(GrowthRace.mergeComparisonBound(8));
        checkNumber("T04-Q1", String.valueOf(t.metrics().compares()), String.valueOf(t.metrics().compares()));
    }

    @Test
    void heapifySwapsWithTheLargerChild() {
        int[] input = intsIn(HU.byId("T05-Q1").stem());
        Trace t = new HeapSort().maxHeapify(input, 0);
        assertThat(t.steps()).contains(new Step.Swap(0, 1));
    }

    @Test
    void buildHeapStartsInTheMiddle() {
        int n = 10;
        Trace t = new HeapSort().buildMaxHeap(SeededInputs.reversed(n));
        Step.Call first = null;
        for (Step s : t.steps()) {
            if (s instanceof Step.Call && ((Step.Call) s).proc().equals(HeapSort.HEAPIFY)) {
                first = (Step.Call) s;
                break;
            }
        }
        assertThat(first).isNotNull();
        assertThat(first.p()).isEqualTo(n / 2 - 1);
    }

    @Test
    void partitionResultIsMeasured() {
        int[] input = intsIn(HU.byId("T06-Q1").stem());
        Trace t = new QuickSort().partition(input, 0, input.length - 1);
        assertThat(t.metrics().compares()).isEqualTo(input.length - 1);
        int[] result = intsIn(HU.byId("T06-Q1").answer().text());
        assertThat(t.finalValues()).containsExactly(result);
    }

    @Test
    void quicksortWorstCaseOnSortedInput() {
        int n = 8;
        int compares = new QuickSort().run(SeededInputs.nearlySorted(n, 0, 5), 5).metrics().compares();
        assertThat(compares).isEqualTo(n * (n - 1) / 2);
        checkNumber("T06-Q2", String.valueOf(compares), String.valueOf(compares));
    }

    @Test
    void equalElementsStayLeftOfThePivot() {
        Trace t = new QuickSort().partition(new int[] {2, 3, 3}, 0, 2);
        assertThat(t.finalValues()).containsExactly(2, 3, 3);
        for (DecisionPoint d : t.decisions()) {
            if (d.kind() == DecisionKind.PIVOT_SIDE) {
                assertThat(d.correctAnswer()).isEqualTo(QuickSort.LOW_SIDE);
            }
        }
    }

    @Test
    void countingSortCIsMeasured() {
        int[] input = intsIn(HU.byId("T07-Q1").stem());
        Trace t = new CountingSort().run(input, 0);
        int[] c = stateBeforeFirstCopy(t).array(CountingSort.C);
        assertThat(c).hasSize(6);
        assertThat(c[3]).isEqualTo(7);
        int threes = 0;
        for (int v : input) {
            if (v == 3) {
                threes++;
            }
        }
        assertThat(threes).isEqualTo(3);
        checkNumber("T07-Q1", "C[3] = " + c[3], "C[3] = " + c[3]);
        checkNumber("T07-Q2", threes + " darab", threes + " items");
        checkNumber("T07-Q3", c.length + " elemű", c.length + " slots");
    }

    @Test
    void radixPassesAreMeasured() {
        int[] input = intsIn(HU.byId("T08-Q1").stem());
        Trace t = new RadixSort(3).run(input, 0);
        List<int[]> passes = afterEachPass(t);
        assertThat(passes).hasSize(3);
        checkNumber("T08-Q1", passes.size() + " menet", passes.size() + " passes");
        int[] first = intsIn(HU.byId("T08-Q2").answer().text());
        assertThat(passes.get(0)).containsExactly(first);
    }

    @Test
    void bucketIndicesAreMeasured() {
        assertThat(Hundredths.bucket(10, 78)).isEqualTo(7);
        checkNumber("T09-Q1", "B[7]", "B[7]");
        int[] input = intsIn(HU.byId("T09-Q2").stem());
        Set<Integer> used = new HashSet<>();
        for (int v : input) {
            used.add(Hundredths.bucket(input.length, v));
        }
        assertThat(used).doesNotContain(0);
        assertThat(used).contains(1, 2, 7);
        checkNumber("T09-Q2", "B[0]", "B[0]");
    }

    @Test
    void priorityQueueMaximumIsMeasured() {
        int[] heap = intsIn(HU.byId("T10-Q1").stem());
        Trace t = new PriorityQueue().run(new PriorityQueue.Scenario(heap, List.of(new Op.Maximum())), 0);
        assertThat(t.steps()).contains(new Step.Note(PriorityQueue.MAXIMUM_NOTE, 16));
        checkNumber("T10-Q1", "16", "16");
    }

    @Test
    void priorityQueueExtractRootIsMeasured() {
        int[] heap = intsIn(HU.byId("T10-Q1").stem());
        Trace t =
                new PriorityQueue().run(new PriorityQueue.Scenario(heap, List.of(new Op.ExtractMax())), 0);
        assertThat(t.finalState().register(PriorityQueue.HEAP_SIZE)).isEqualTo(heap.length - 1);
        assertThat(t.finalState().value(0)).isEqualTo(14);
        checkNumber("T10-Q2", "14", "14");
    }

    @Test
    void priorityQueueRiseReachesTheRoot() {
        int[] heap = intsIn(HU.byId("T10-Q3").stem());
        Trace t = new PriorityQueue().run(
                new PriorityQueue.Scenario(heap, List.of(new Op.IncreaseKey(heap.length - 1, 20))), 0);
        assertThat(t.finalState().value(0)).isEqualTo(20);
        checkNumber("T10-Q3", "első", "first position");
    }

    @Test
    void minmaxComparisonsAreMeasured() {
        int[] even = intsIn(HU.byId("T11-Q1").stem());
        assertThat(new MinMax().run(even, 0).metrics().compares())
                .isEqualTo(MinMax.expectedComparisons(even.length));
        assertThat(MinMax.expectedComparisons(10)).isEqualTo(13);
        checkNumber("T11-Q1", "13", "13");
        int[] odd = LevelCatalog.byId("T11-L2").input();
        assertThat(new MinMax().run(odd, 0).metrics().compares())
                .isEqualTo(MinMax.expectedComparisons(odd.length));
        assertThat(MinMax.expectedComparisons(9)).isEqualTo(12);
        checkNumber("T11-Q2", "12", "12");
    }

    @Test
    void minmaxRegistersHoldTheExtremes() {
        int[] input = LevelCatalog.byId("T11-L1").input();
        Trace t = new MinMax().run(input, 0);
        int[] sorted = input.clone();
        Arrays.sort(sorted);
        assertThat(t.finalState().register(MinMax.MIN)).isEqualTo(sorted[0]);
        assertThat(t.finalState().register(MinMax.MAX)).isEqualTo(sorted[sorted.length - 1]);
        checkNumber("T11-Q3", "maximummal", "maximum");
    }

    @Test
    void selectAnswerIsMeasured() {
        int[] input = intsIn(HU.byId("T12-Q1").stem());
        Trace t = new RandomizedSelect().select(input, 7, 0);
        assertThat(RandomizedSelect.answer(t)).isEqualTo(7);
        checkNumber("T12-Q1", "7", "7");
    }

    @Test
    void setInsertScanIsMeasured() {
        int[] input = intsIn(HU.byId("T13-Q1").stem());
        Trace t = SortedArraySet.run(
                new SortedArraySet.Scenario(input, List.of(new Operation.Insert(13))), 0);
        assertThat(t.metrics().compares()).isEqualTo(4);
        checkNumber("T13-Q1", "4", "4");
    }

    @Test
    void setPredecessorIsMeasured() {
        int[] input = intsIn(HU.byId("T13-Q1").stem());
        Trace t = SortedArraySet.run(
                new SortedArraySet.Scenario(input, List.of(new Operation.Predecessor(20))), 0);
        assertThat(OperationCard.cardsOf(t)).hasSize(1);
        assertThat(OperationCard.cardsOf(t).get(0).result()).isEqualTo(18);
        checkNumber("T13-Q2", "18", "18");
    }

    @Test
    void setShiftsAreMeasured() {
        int[] input = intsIn(HU.byId("T13-Q1").stem());
        Trace t = SortedArraySet.run(
                new SortedArraySet.Scenario(input, List.of(new Operation.Insert(13))), 0);
        int copies = 0;
        for (Step step : t.steps()) {
            if (step instanceof Step.Copy) {
                copies++;
            }
        }
        assertThat(copies).isEqualTo(5);
        checkNumber("T13-Q3", "5", "5");
    }

    @Test
    void stackPopIsMeasured() {
        Trace t = ArrayStack.run(6,
                new ArrayStack.Scenario(List.of(new StackOperation.Push(4), new StackOperation.Push(1),
                        new StackOperation.Push(7), new StackOperation.Pop(), new StackOperation.Push(3),
                        new StackOperation.Pop(), new StackOperation.Pop(),
                        new StackOperation.StackEmpty())),
                0);
        List<Integer> pops = new ArrayList<>();
        for (StackCard card : StackCard.cardsOf(t)) {
            if (ArrayStack.POP.equals(card.op())) {
                pops.add(card.result());
            }
        }
        assertThat(pops).containsExactly(7, 3, 1);
        checkNumber("T14-Q1", "7", "7");
    }

    @Test
    void queueOrderIsMeasured() {
        Trace t = ArrayQueue.run(6,
                new ArrayQueue.Scenario(List.of(new QueueOperation.Enqueue(4),
                        new QueueOperation.Enqueue(1), new QueueOperation.Dequeue(),
                        new QueueOperation.Enqueue(7), new QueueOperation.Enqueue(2),
                        new QueueOperation.Dequeue())),
                0);
        List<Integer> outs = new ArrayList<>();
        for (QueueCard card : QueueCard.cardsOf(t)) {
            if (ArrayQueue.DEQUEUE.equals(card.op())) {
                outs.add(card.result());
            }
        }
        assertThat(outs).containsExactly(4, 1);
        checkNumber("T14-Q2", "1", "1");
    }

    @Test
    void queueTailWrapsAround() {
        Trace t = ArrayQueue.run(5,
                new ArrayQueue.Scenario(List.of(new QueueOperation.Enqueue(3),
                        new QueueOperation.Enqueue(1), new QueueOperation.Enqueue(7),
                        new QueueOperation.Enqueue(2), new QueueOperation.Enqueue(9))),
                0);
        assertThat(t.finalState().register(ArrayQueue.TAIL)).isZero();
        checkNumber("T14-Q3", "1", "1"); // index 0 is place 1 on the screen
    }

    @Test
    void listDeleteRewiresTwoLinks() {
        int[] input = intsIn(HU.byId("T15-Q1").stem());
        Trace t = SentinelList.run(
                new SentinelList.Scenario(input, List.of(new Operation.Delete(2))), 0);
        assertThat(writeAtsInDelete(t)).isEqualTo(2);
        checkNumber("T15-Q1", "2", "2");
    }

    @Test
    void listInsertLandsAtHead() {
        int[] input = intsIn(HU.byId("T15-Q1").stem());
        Trace t = SentinelList.run(
                new SentinelList.Scenario(input, List.of(new Operation.Insert(9))), 0);
        assertThat(SentinelList.orderOf(t.finalState())).startsWith(9);
        checkNumber("T15-Q2", "9", "9");
    }

    @Test
    void listMissingSearchIsNil() {
        int[] input = intsIn(HU.byId("T15-Q1").stem());
        Trace t = SentinelList.run(
                new SentinelList.Scenario(input, List.of(new Operation.Search(100))), 0);
        assertThat(OperationCard.cardsOf(t)).hasSize(1);
        assertThat(OperationCard.cardsOf(t).get(0).isNil()).isTrue();
        checkToken(HU, "T15-Q3", "NIL");
        checkToken(EN, "T15-Q3", "NIL");
    }

    @Test
    void objectsReallocReusesCell() {
        Trace t = ArrayObjects.run(new ArrayObjects.Scenario(8, ArrayObjects.Layout.MULTI,
                new int[] {5, 2, 8}, new int[] {1, 7},
                List.of(new ArrayObjects.Op.Free(2), new ArrayObjects.Op.Alloc(1, 4))), 0);
        assertThat(t.finalState().register(ArrayObjects.L1)).isEqualTo(2);
        checkNumber("T16-Q1", "2", "2");
    }

    @Test
    void objectsFreeHeadIsMeasured() {
        Trace t = ArrayObjects.run(new ArrayObjects.Scenario(8, ArrayObjects.Layout.MULTI,
                new int[] {5, 2, 8}, new int[] {1, 7},
                List.of(new ArrayObjects.Op.Search(5), new ArrayObjects.Op.Free(2),
                        new ArrayObjects.Op.Alloc(1, 4), new ArrayObjects.Op.Search(4),
                        new ArrayObjects.Op.Free(8), new ArrayObjects.Op.Alloc(2, 6))),
                0);
        assertThat(t.finalState().register(ArrayObjects.FREE)).isEqualTo(6);
        checkNumber("T16-Q2", "6", "6");
    }

    @Test
    void objectsSingleCellIsMeasured() {
        Trace t = ArrayObjects.run(new ArrayObjects.Scenario(9, ArrayObjects.Layout.SINGLE,
                new int[] {1, 2, 3}, new int[] {4, 5}, List.of(new ArrayObjects.Op.Search(3))), 0);
        assertThat(t.finalState().value(ArrayObjects.WORDS * 3)).isEqualTo(3);
        checkNumber("T16-Q3", "9", "9");
    }

    @Test
    void treeFirstChildIsMeasured() {
        Level level = LevelCatalog.byId("T17-L1");
        LevelInput.TreeOps ops = (LevelInput.TreeOps) level.levelInput();
        Trace t = level.trace();
        assertThat(LeftChildRightSibling.encodingOk(t.finalState(), ops.scenario())).isTrue();
        assertThat(t.finalState().array(LeftChildRightSibling.LEFT)[2]).isEqualTo(4);
        checkToken(HU, "T17-Q1", "negyedik");
        checkToken(EN, "T17-Q1", "fourth");
    }

    @Test
    void treeRootHasNoSibling() {
        Trace t = LevelCatalog.byId("T17-L1").trace();
        assertThat(t.finalState().array(LeftChildRightSibling.RIGHT)[1])
                .isEqualTo(LeftChildRightSibling.NIL);
        checkToken(HU, "T17-Q2", "NIL");
        checkToken(EN, "T17-Q2", "NIL");
    }

    @Test
    void treeLeafHasNoChild() {
        Trace t = LevelCatalog.byId("T17-L1").trace();
        assertThat(t.finalState().array(LeftChildRightSibling.LEFT)[4])
                .isEqualTo(LeftChildRightSibling.NIL);
        checkToken(HU, "T17-Q3", "NIL");
        checkToken(EN, "T17-Q3", "NIL");
    }

    @Test
    void directWasteIsFlagged() {
        assertThat(DirectTable.isWasteful(3, 64)).isTrue();
        Level level = LevelCatalog.byId("T18-L1");
        assertThat(level.trace().steps())
                .contains(new Step.Note(DirectTable.WASTE_NOTE, 3, 64));
        checkToken(HU, "T18-Q1", "kevés kulcs");
        checkToken(EN, "T18-Q1", "few keys");
    }

    @Test
    void directSearchMissIsNil() {
        Trace t = DirectTable.run(new DirectTable.Scenario(8, new int[] {0, 1, 2, 3, 4, 5, 6},
                List.of(new Operation.Search(7))), 0);
        List<OperationCard> cards = OperationCard.cardsOf(t);
        assertThat(cards.get(0).isNil()).isTrue();
        checkToken(HU, "T18-Q2", "NIL");
        checkToken(EN, "T18-Q2", "NIL");
    }

    @Test
    void directSlotIsMeasured() {
        Trace t = DirectTable.run(new DirectTable.Scenario(8, new int[] {0, 1, 2, 3, 4, 5, 6},
                List.of(new Operation.Insert(7))), 0);
        assertThat(insertDecision(t)).isEqualTo(7);
        checkNumber("T18-Q3", "7", "7");
    }

    @Test
    void chainLengthIsMeasured() {
        Level level = LevelCatalog.byId("T19-L1");
        LevelInput.ChainedOps ops = (LevelInput.ChainedOps) level.levelInput();
        Trace t = level.trace();
        assertThat(HashGenerator.cases(ops.scenario(), t)).contains(HashGenerator.Case.LONG_CHAIN);
        assertThat(chainLength(t.finalState(), 1)).isEqualTo(4);
        checkNumber("T19-Q1", "1", "1");
    }

    @Test
    void chainInsertBucketIsMeasured() {
        Trace t = ChainedTable.run(new ChainedTable.Scenario(7, new int[] {0, 1, 2},
                List.of(new Operation.Insert(7))), 0);
        assertThat(insertDecision(t)).isZero();
        checkNumber("T19-Q2", "0", "0");
    }

    @Test
    void chainDeleteThenMiss() {
        Trace t = ChainedTable.run(new ChainedTable.Scenario(7, new int[] {1, 8, 15, 22, 3, 9},
                List.of(new Operation.Delete(8), new Operation.Search(8))), 0);
        List<OperationCard> cards = OperationCard.cardsOf(t);
        assertThat(cards.get(cards.size() - 1).isNil()).isTrue();
        checkToken(HU, "T19-Q3", "NIL");
        checkToken(EN, "T19-Q3", "NIL");
    }

    @Test
    void divisionIsMeasured() {
        assertThat(DivisionHash.hash(10, 8)).isEqualTo(2);
        assertThat(DivisionHash.demo(10, 8, 0).steps())
                .contains(new Step.Note(DivisionHash.NOTE, 10, 8, 2));
        checkNumber("T20-Q1", "2", "2");
    }

    @Test
    void divisionTrapIsFlagged() {
        assertThat(DivisionHash.isTrap(8)).isTrue();
        assertThat(LevelCatalog.byId("T20-L1").trace().steps())
                .contains(new Step.Note(DivisionHash.TRAP_NOTE, 10, 8));
        checkToken(HU, "T20-Q2", "csapda");
        checkToken(EN, "T20-Q2", "trap");
    }

    @Test
    void multiplicationIsMeasured() {
        assertThat(MultiplicationHash.hash(123, 159, 8, 3)).isEqualTo(3);
        assertThat(MultiplicationHash.demo(123, 159, 8, 3, 0).steps()).contains(
                new Step.Note(MultiplicationHash.NOTE, 123, 159, 8, 3, 101, 3));
        checkNumber("T20-Q3", "3", "3");
    }

    @Test
    void linearLandingIsMeasured() {
        assertThat(insertDecision(LevelCatalog.byId("T21-L1").trace())).isEqualTo(1);
        checkNumber("T21-Q1", "1", "1");
    }

    @Test
    void linearSearchStopsAtEmpty() {
        Trace t = LinearProbing.run(new LinearProbing.Scenario(11, new int[] {10, 21, 5, 6, 7},
                List.of(new Operation.Search(4))), 0);
        assertThat(probeNotesInSearch(t)).isEqualTo(1);
        checkNumber("T21-Q2", "1", "1");
    }

    @Test
    void linearFirstProbeIsMeasured() {
        int[] empty = new int[11];
        Arrays.fill(empty, OpenAddressTable.EMPTY);
        LinearProbing table = new LinearProbing(new TracedIntArray(empty, new TraceRecorder()),
                new TraceRecorder());
        assertThat(table.probeSequence(21).get(0)).isEqualTo(10);
        checkNumber("T21-Q3", "10", "10");
    }

    @Test
    void doubleLandingIsMeasured() {
        assertThat(insertDecision(LevelCatalog.byId("T22-L1").trace())).isEqualTo(5);
        checkNumber("T22-Q1", "5", "5");
    }

    @Test
    void doubleSecondHashIsMeasured() {
        int[] empty = new int[7];
        Arrays.fill(empty, OpenAddressTable.EMPTY);
        DoubleHashing table =
                new DoubleHashing(new TracedIntArray(empty, new TraceRecorder()), new TraceRecorder());
        assertThat(table.secondHash(20)).isEqualTo(3);
        checkNumber("T22-Q2", "3", "3");
    }

    @Test
    void doubleRunCoversTable() {
        int[] empty = new int[13];
        Arrays.fill(empty, OpenAddressTable.EMPTY);
        DoubleHashing table =
                new DoubleHashing(new TracedIntArray(empty, new TraceRecorder()), new TraceRecorder());
        java.util.Set<Integer> seen = new java.util.HashSet<>(table.probeSequence(38));
        assertThat(seen).hasSize(13);
        assertThat(table.coprime(table.secondHash(38))).isTrue();
        checkNumber("T22-Q3", "7", "7");
    }

    @Test
    void treeWalkOrdersAreMeasured() {
        int[] keys = intsIn(HU.byId("T23-Q1").stem());
        assertThat(BinarySearchTree.inorderNodes(keys)).containsExactly(4, 2, 7, 5, 8, 1, 3, 9, 6);
        assertThat(BinarySearchTree.preorderNodes(keys)).containsExactly(1, 2, 4, 5, 7, 8, 3, 6, 9);
        assertThat(BinarySearchTree.postorderNodes(keys)).containsExactly(4, 7, 8, 5, 2, 9, 6, 3, 1);
        Trace t = LevelCatalog.byId("T23-L1").trace();
        List<Integer> visits = BinarySearchTree.visitOrder(t);
        assertThat(visits.subList(0, 9)).containsExactly(4, 2, 7, 5, 8, 1, 3, 9, 6);
        assertThat(visits).hasSize(27);
        checkNumber("T23-Q1", "1, 3, 4, 6, 7, 8, 10, 13, 14",
                "1, 3, 4, 6, 7, 8, 10, 13, 14");
        checkNumber("T23-Q2", "8", "8");
        checkNumber("T23-Q3", "8", "8");
    }

    @Test
    void searchPathAndExtremesAreMeasured() {
        int[] keys = {4, 2, 6, 1, 3, 5, 7};
        assertThat(BinarySearchTree.searchPath(keys, 5)).containsExactly(1, 3, 6);
        assertThat(keys[BinarySearchTree.minimumNode(keys) - 1]).isEqualTo(1);
        Trace t = BinarySearchTree.run(
                new BinarySearchTree.Scenario(keys, List.of(new BinarySearchTree.Op.Search(100))),
                0);
        assertThat(BinarySearchTree.opFrames(t).get(0).result()).isEqualTo(BinarySearchTree.NIL);
        assertThat(BstSearchGenerator.cases(LevelCatalog.byId("T24-L1").trace()))
                .contains(BstSearchGenerator.Case.UNSUCCESSFUL);
        assertThat(BstSearchGenerator.cases(LevelCatalog.byId("T24-L3").trace())).contains(
                BstSearchGenerator.Case.UNSUCCESSFUL, BstSearchGenerator.Case.MINIMUM_AT_ROOT);
        checkNumber("T24-Q1", "3", "3");
        checkToken(HU, "T24-Q2", "NIL");
        checkToken(EN, "T24-Q2", "NIL");
        checkNumber("T24-Q3", "1", "1");
    }

    @Test
    void successorQueriesAreMeasured() {
        int[] keys = {4, 2, 6, 1, 3, 5, 7};
        assertThat(BinarySearchTree.successorNode(keys, 4)).isEqualTo(2);
        assertThat(keys[1]).isEqualTo(2);
        assertThat(BinarySearchTree.successorUpSteps(keys, 7)).isEqualTo(2);
        Trace t = BinarySearchTree.run(
                new BinarySearchTree.Scenario(keys, List.of(new BinarySearchTree.Op.Successor(7))),
                0);
        assertThat(BinarySearchTree.opFrames(t).get(0).result()).isEqualTo(BinarySearchTree.NIL);
        assertThat(BstSuccessorGenerator.cases(LevelCatalog.byId("T25-L1").trace()))
                .contains(BstSuccessorGenerator.Case.SUCCESSOR_OF_MAX_NIL);
        assertThat(BstSuccessorGenerator.cases(LevelCatalog.byId("T25-L3").trace())).contains(
                BstSuccessorGenerator.Case.SUCCESSOR_OF_MAX_NIL,
                BstSuccessorGenerator.Case.MULTI_LEVEL_UP);
        checkToken(HU, "T25-Q1", "NIL");
        checkToken(EN, "T25-Q1", "NIL");
        checkNumber("T25-Q2", "2", "2");
        checkNumber("T25-Q3", "2", "2");
    }

    @Test
    void deleteCasesAreMeasured() {
        LevelInput.BstEditOps ops =
                (LevelInput.BstEditOps) LevelCatalog.byId("T26-L1").levelInput();
        Trace t = LevelCatalog.byId("T26-L1").trace();
        assertThat(BstInsertDeleteGenerator.cases(t))
                .contains(BstInsertDeleteGenerator.Case.DELETE_TWO_CHILDREN);
        BstInsertDelete.LiveTree live =
                BstInsertDelete.simulate(ops.keys(), new ArrayList<>(ops.ops()));
        assertThat(live.key()[live.root()]).isEqualTo(6);
        assertThat(BstInsertDelete.liveKeysOf(t.finalState())).containsExactly(4, 6, 7, 8, 10);
        BstInsertDelete.LiveTree beforeInsert = BstInsertDelete.simulate(
                new int[] {5, 3, 7, 2, 4, 6, 8},
                List.of(new BstInsertDelete.Op.Delete(2), new BstInsertDelete.Op.Delete(3),
                        new BstInsertDelete.Op.Insert(10)));
        assertThat(beforeInsert.key()[beforeInsert.parent()[beforeInsert.maxId()]]).isEqualTo(8);
        checkToken(HU, "T26-Q1", "kétgyerekes");
        checkToken(EN, "T26-Q1", "two children");
        checkNumber("T26-Q2", "6", "6");
        checkNumber("T26-Q3", "8", "8");
    }

    @Test
    void rotationResultsAreMeasured() {
        Trace t = LevelCatalog.byId("T27-L1").trace();
        assertThat(t.finalState().register(RedBlackTree.ROOT)).isEqualTo(3);
        assertThat(t.finalState().value(3)).isEqualTo(6);
        assertThat(t.finalState().array(RedBlackTree.RIGHT)[1]).isEqualTo(6);
        assertThat(t.finalState().value(6)).isEqualTo(5);
        assertThat(RedBlackRotateGenerator.cases(LevelCatalog.byId("T27-L3").trace())).contains(
                RedBlackRotateGenerator.Case.LEFT_ROTATE,
                RedBlackRotateGenerator.Case.RIGHT_ROTATE,
                RedBlackRotateGenerator.Case.ROTATE_ROOT);
        checkToken(HU, "T27-Q1", "inorder");
        checkToken(EN, "T27-Q1", "inorder");
        checkNumber("T27-Q2", "6", "6");
        checkNumber("T27-Q3", "5", "5");
    }

    @Test
    void fixupCasesAreMeasured() {
        Trace t = LevelCatalog.byId("T28-L1").trace();
        assertThat(RedBlackTree.rbOk(t.finalState())).isTrue();
        assertThat(t.finalState().array(RedBlackTree.COLOR)[t.finalState()
                .register(RedBlackTree.ROOT)]).isEqualTo(RedBlackTree.BLACK);
        List<RedBlackTree.OpFrame> frames = RedBlackTree.opFrames(t);
        assertThat(frames).hasSize(9);
        assertThat(frames.get(3).fixups().get(0).kase()).isEqualTo(RedBlackTree.FixupCase.CASE1);
        assertThat(frames.get(3).fixups().get(0).mirror()).isFalse();
        assertThat(RedBlackInsertGenerator.cases(LevelCatalog.byId("T28-L3").trace())).contains(
                RedBlackInsertGenerator.Case.CASE1_LEFT,
                RedBlackInsertGenerator.Case.CASE1_RIGHT,
                RedBlackInsertGenerator.Case.CASE2_LEFT,
                RedBlackInsertGenerator.Case.CASE2_RIGHT,
                RedBlackInsertGenerator.Case.CASE3_LEFT,
                RedBlackInsertGenerator.Case.CASE3_RIGHT,
                RedBlackInsertGenerator.Case.ROOT_RECOLOR);
        checkNumber("T28-Q1", "fekete", "black");
        checkToken(HU, "T28-Q2", "az első eset bal oldalon");
        checkToken(EN, "T28-Q2", "the first case on the left");
        checkNumber("T28-Q3", "9", "9");
    }

    @Test
    void orderStatisticsAreMeasured() {
        Trace t = LevelCatalog.byId("T29-L1").trace();
        List<OrderStatisticTree.QueryFrame> queries = OrderStatisticTree.queryFrames(t);
        assertThat(queries).hasSize(3);
        int[] keys = {11, 2, 14, 1, 7, 15, 5, 8, 4};
        assertThat(queries.get(0).answer()).isEqualTo(4);
        assertThat(keys[queries.get(0).answer() - 1]).isEqualTo(1);
        assertThat(queries.get(1).answer()).isEqualTo(6);
        assertThat(keys[queries.get(1).answer() - 1]).isEqualTo(15);
        assertThat(queries.get(2).answer()).isEqualTo(7);
        assertThat(OrderStatisticGenerator.cases(LevelCatalog.byId("T29-L3").trace())).contains(
                OrderStatisticGenerator.Case.SELECT_FIRST,
                OrderStatisticGenerator.Case.SELECT_LAST,
                OrderStatisticGenerator.Case.RANK_QUERY,
                OrderStatisticGenerator.Case.SIZE_AFTER_ROTATE);
        checkNumber("T29-Q1", "1", "1");
        checkNumber("T29-Q2", "15", "15");
        checkNumber("T29-Q3", "7", "7");
    }

    @Test
    void intervalSearchesAreMeasured() {
        LevelInput.IntervalOps in =
                (LevelInput.IntervalOps) LevelCatalog.byId("T30-L1").levelInput();
        Trace t = LevelCatalog.byId("T30-L1").trace();
        List<IntervalTree.OpFrame> searches = new ArrayList<>();
        for (IntervalTree.OpFrame f : IntervalTree.opFrames(t)) {
            if (IntervalTree.SEARCH.equals(f.proc())) {
                searches.add(f);
            }
        }
        assertThat(searches).hasSize(3);
        int overlaps = 0;
        for (IntervalTree.Interval iv : in.intervals()) {
            if (iv.low() <= 38 && 25 <= iv.high()) {
                overlaps++;
            }
        }
        assertThat(overlaps).isEqualTo(3);
        assertThat(searches.get(0).node()).isNotEqualTo(IntervalTree.NIL);
        assertThat(in.intervals().get(searches.get(1).node() - 1))
                .isEqualTo(new IntervalTree.Interval(60, 65));
        assertThat(searches.get(2).node()).isEqualTo(IntervalTree.NIL);
        assertThat(IntervalSearchGenerator.cases(t)).contains(
                IntervalSearchGenerator.Case.HIT, IntervalSearchGenerator.Case.MISS,
                IntervalSearchGenerator.Case.MULTIPLE);
        checkNumber("T30-Q1", "3", "3");
        checkToken(HU, "T30-Q2", "(60, 65)");
        checkToken(EN, "T30-Q2", "(60, 65)");
        checkToken(HU, "T30-Q3", "NIL");
        checkToken(EN, "T30-Q3", "NIL");
    }

    // Language gates -------------------------------------------------------------

    @Test
    void noHandWrittenNumberSuffixes() {
        for (QuizBank bank : List.of(HU, EN)) {
            for (QuizQuestion q : bank.questions()) {
                for (String text : List.of(q.stem(), q.explanation(), q.hint())) {
                    assertThat(HAND_WRITTEN_HU.matcher(text).find())
                            .as(bank.lang() + " " + q.id() + ": " + text).isFalse();
                }
                for (QuizQuestion.Option o : q.options()) {
                    for (String text : List.of(o.text(), o.misconception())) {
                        assertThat(HAND_WRITTEN_HU.matcher(text).find())
                                .as(bank.lang() + " " + q.id() + ": " + text).isFalse();
                    }
                }
            }
        }
        for (QuizQuestion q : EN.questions()) {
            List<String> texts = new ArrayList<>();
            texts.add(q.stem());
            texts.add(q.explanation());
            texts.add(q.hint());
            for (QuizQuestion.Option o : q.options()) {
                texts.add(o.text());
                texts.add(o.misconception());
            }
            for (String text : texts) {
                assertThat(ARTICLE_BEFORE_NUMBER_EN.matcher(text).find())
                        .as(q.id() + ": " + text).isFalse();
            }
        }
    }

    @Test
    void noForbiddenTerms() {
        for (Lang lang : Lang.values()) {
            QuizBank bank = lang == Lang.HU ? HU : EN;
            String[] forbidden = bank == HU
                    ? codeworld.i18n.Msg.load(Lang.HU).pattern("term.forbidden").split("\\|")
                    : codeworld.i18n.Msg.load(Lang.EN).pattern("term.forbidden").split("\\|");
            for (QuizQuestion q : bank.questions()) {
                List<String> texts = new ArrayList<>();
                texts.add(q.stem());
                texts.add(q.explanation());
                texts.add(q.hint());
                for (QuizQuestion.Option o : q.options()) {
                    texts.add(o.text());
                    texts.add(o.misconception());
                }
                for (String text : texts) {
                    String lower = text.toLowerCase(java.util.Locale.ROOT);
                    for (String f : forbidden) {
                        assertThat(lower).as(lang + " " + q.id()).doesNotContain(f);
                    }
                }
            }
        }
    }

    @Test
    void numeralsRenderAsInTheBank() {
        assertThat(Numerals.formatHu(496)).isEqualTo("496");
        assertThat(Numerals.formatEn(160)).isEqualTo("160");
    }

    @Test
    void raceLinesFormatInBothLanguages() {
        codeworld.content.Narration.Line start = codeworld.content.Narration.raceStart(8);
        codeworld.content.Narration.Line end = codeworld.content.Narration.raceEnd(8, 28, 24);
        for (Lang lang : Lang.values()) {
            codeworld.i18n.Msg msg = codeworld.i18n.Msg.load(lang);
            assertThat(msg.format(start.key(), start.args())).doesNotContain("[" + start.key() + "]");
            assertThat(msg.format(end.key(), end.args())).doesNotContain("[" + end.key() + "]");
        }
        assertThat(codeworld.i18n.Msg.placeholders(codeworld.i18n.Msg.load(Lang.HU).pattern("narr.race.end")))
                .isEqualTo(codeworld.i18n.Msg.placeholders(codeworld.i18n.Msg.load(Lang.EN).pattern("narr.race.end")));
    }

    // Helpers --------------------------------------------------------------------

    private static List<String> ids(List<QuizQuestion> questions) {
        List<String> ids = new ArrayList<>();
        for (QuizQuestion q : questions) {
            ids.add(q.id());
        }
        return ids;
    }

    private static List<String> optionTexts(QuizQuestion q) {
        List<String> texts = new ArrayList<>();
        for (QuizQuestion.Option o : q.options()) {
            texts.add(o.text());
        }
        return texts;
    }

    private static int sentences(String text) {
        int n = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if ((c == '.' || c == '!' || c == '?') && (i + 1 == text.length() || text.charAt(i + 1) == ' ')) {
                n++;
            }
        }
        return Math.max(n, 1);
    }

    /** Correct option of both languages contains its token; no wrong option does. */
    private static void checkNumber(String id, String huToken, String enToken) {
        checkToken(HU, id, huToken);
        checkToken(EN, id, enToken);
    }

    private static void checkToken(QuizBank bank, String id, String token) {
        QuizQuestion q = bank.byId(id);
        assertThat(q.answer().text()).as(bank.lang() + " " + id).contains(token);
        for (int i = 0; i < q.options().size(); i++) {
            if (i != q.correct()) {
                assertThat(q.options().get(i).text()).as(bank.lang() + " " + id).doesNotContain(token);
                assertThat(q.options().get(i).misconception()).as(bank.lang() + " " + id)
                        .doesNotContain(token);
            }
        }
    }

    /** Integers of the first ⟨…⟩ group. */
    private static int[] intsIn(String text) {
        Matcher m = ARRAY.matcher(text);
        assertThat(m.find()).as(text).isTrue();
        String[] parts = m.group(1).split(",");
        int[] values = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            values[i] = Integer.parseInt(parts[i].trim());
        }
        return values;
    }

    /** Landing slot of the single framed insert of a hash-table trace. */
    private static int insertDecision(Trace t) {
        List<Integer> answers = new ArrayList<>();
        for (DecisionPoint d : t.decisions()) {
            if (d.kind() == DecisionKind.INSERT_POSITION) {
                answers.add(d.correctAnswer());
            }
        }
        assertThat(answers).hasSize(1);
        return answers.get(0);
    }

    /** Length of one bucket chain in a replayed chained-table state. */
    private static int chainLength(ArrayState state, int bucket) {
        int len = 0;
        int node = state.value(bucket);
        int[] keys = state.array(ChainedTable.KEYS);
        int[] next = state.array(ChainedTable.NEXT);
        java.util.Set<Integer> visited = new java.util.HashSet<>();
        while (node != ChainedTable.NIL) {
            if (!visited.add(node)) {
                throw new IllegalStateException("cycle in chain " + bucket);
            }
            len++;
            node = next[node];
            if (len > keys.length + 1) {
                throw new IllegalStateException("chain overruns node room");
            }
        }
        return len;
    }

    /** WriteAt steps inside the DELETE frame of a sentinel-list trace. */
    private static int writeAtsInDelete(Trace t) {
        int depth = 0;
        int writes = 0;
        for (Step step : t.steps()) {
            if (step instanceof Step.Call c && codeworld.algo.set.DynamicSet.DELETE.equals(c.proc())) {
                depth++;
            } else if (step instanceof Step.Return r
                    && codeworld.algo.set.DynamicSet.DELETE.equals(r.proc())) {
                depth--;
            } else if (depth > 0 && step instanceof Step.WriteAt) {
                writes++;
            }
        }
        return writes;
    }

    /** Probe notes inside the SEARCH frame of an open-addressing trace. */
    private static int probeNotesInSearch(Trace t) {
        int depth = 0;
        int probes = 0;
        for (Step step : t.steps()) {
            if (step instanceof Step.Call c && codeworld.algo.set.DynamicSet.SEARCH.equals(c.proc())) {
                depth++;
            } else if (step instanceof Step.Return r
                    && codeworld.algo.set.DynamicSet.SEARCH.equals(r.proc())) {
                depth--;
            } else if (depth > 0 && step instanceof Step.Note n
                    && codeworld.algo.hash.OpenAddressTable.PROBE_NOTE.equals(n.messageKey())) {
                probes++;
            }
        }
        return probes;
    }

    private static ArrayState stateBeforeFirstCopy(Trace t) {
        for (int i = 0; i < t.size(); i++) {
            if (t.step(i) instanceof Step.Copy) {
                return new TraceReplayer(t).stateAt(i);
            }
        }
        return t.finalState();
    }

    /** A at the end of every pass (at the {@code Return} of COUNTING-SORT). */
    private static List<int[]> afterEachPass(Trace t) {
        List<int[]> passes = new ArrayList<>();
        ArrayState s = new ArrayState(t.initial());
        for (Step step : t.steps()) {
            step.apply(s);
            if (step instanceof Step.Return && ((Step.Return) step).proc().equals(CountingSort.ID)) {
                passes.add(s.values());
            }
        }
        return passes;
    }

    private static boolean isSortedFormulas(String text) {
        String[] parts = text.split(",");
        List<GrowthFunction> fs = new ArrayList<>();
        for (String p : parts) {
            fs.add(formula(p.trim()));
        }
        for (int i = 0; i + 1 < fs.size(); i++) {
            if (AsymptoticOrder.compare(fs.get(i), fs.get(i + 1)) != AsymptoticOrder.LESS) {
                return false;
            }
        }
        return true;
    }

    private static GrowthFunction formula(String text) {
        switch (text) {
            case "lg n":
                return GrowthFunction.lg();
            case "n":
                return GrowthFunction.n();
            case "n lg n":
                return GrowthFunction.product(GrowthFunction.n(), GrowthFunction.lg());
            case "n²":
                return GrowthFunction.power(2);
            case "n³":
                return GrowthFunction.power(3);
            case "2n² + 5n":
                return GrowthFunction.sum(
                        GrowthFunction.product(GrowthFunction.constant(2), GrowthFunction.power(2)),
                        GrowthFunction.product(GrowthFunction.constant(5), GrowthFunction.n()));
            default:
                throw new IllegalArgumentException("unknown growth formula: " + text);
        }
    }
}
