package codeworld.game;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
import codeworld.learn.Choice;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import codeworld.util.SeededRandom;

/** The 2–4 options shown at one decision point: the correct one plus misconception-based wrong ones. */
public final class PredictionSet {

    /** One option; {@code misconception} is null for the correct option. */
    public record Option(int answer, Misconception misconception) {
        public boolean correct() {
            return misconception == null;
        }
    }

    private final DecisionPoint decision;
    private final List<Option> options;
    private final List<Choice> steps;

    private PredictionSet(DecisionPoint decision, List<Option> options) {
        this(decision, options, List.of());
    }

    private PredictionSet(DecisionPoint decision, List<Option> options, List<Choice> steps) {
        this.decision = decision;
        this.options = List.copyOf(options);
        this.steps = List.copyOf(steps);
    }

    /** The step option {@code o} of a NEXT_STEP question plays, or null for every other kind. */
    public Step stepOf(Option o) {
        return steps.isEmpty() ? null : steps.get(o.answer()).step();
    }

    /** Options of a NEXT_STEP question: answer i is {@code steps.get(i)}, the first one is correct. */
    public static PredictionSet ofSteps(DecisionPoint d, long seed, List<Choice> steps) {
        List<Option> list = new ArrayList<>();
        for (int i = 0; i < Math.min(4, steps.size()); i++) {
            String id = steps.get(i).misconceptionId();
            list.add(new Option(i, id == null ? null : Misconception.valueOf(id)));
        }
        shuffle(list, d, seed);
        return new PredictionSet(d, list, steps);
    }

    public DecisionPoint decision() {
        return decision;
    }

    public List<Option> options() {
        return options;
    }

    /** Index of the correct option in {@link #options()}. */
    public int correctIndex() {
        for (int i = 0; i < options.size(); i++) {
            if (options.get(i).correct()) {
                return i;
            }
        }
        throw new IllegalStateException("no correct option");
    }

    /**
     * Builds the options for a decision. {@code before} is the state when the question is asked
     * (the key has been loaded into register 0); {@code examined} is the cell the next comparison
     * looks at (−1 if none). Order is shuffled deterministically from {@code seed}.
     */
    public static PredictionSet of(DecisionPoint d, ArrayState before, int examined, long seed) {
        Map<Integer, Option> byAnswer = new LinkedHashMap<>();
        byAnswer.put(d.correctAnswer(), new Option(d.correctAnswer(), null));
        if (d.kind() == DecisionKind.INSERT_POSITION) {
            int p = d.correctAnswer();
            int key = before.register(0);
            int firstEqual = p;
            for (int i = p - 1; i >= 0 && before.value(i) == key; i--) {
                firstEqual = i;
            }
            addWrong(byAnswer, d, firstEqual, Misconception.STOP_ON_EQUAL_SWAPPED);
            addWrong(byAnswer, d, 0, Misconception.KEY_TO_FRONT);
            addWrong(byAnswer, d, p - 1, Misconception.OFF_BY_ONE_LEFT);
            addWrong(byAnswer, d, p + 1, Misconception.OFF_BY_ONE_RIGHT);
        } else if (d.kind() == DecisionKind.SHIFT_OR_STOP) {
            int wrong = 1 - d.correctAnswer();
            Misconception m;
            if (d.correctAnswer() == 1) {
                m = Misconception.OFF_BY_ONE_RIGHT;
            } else {
                m = examined >= 0 && before.value(examined) == before.register(0)
                        ? Misconception.STOP_ON_EQUAL_SWAPPED : Misconception.OFF_BY_ONE_LEFT;
            }
            byAnswer.put(wrong, new Option(wrong, m));
        } else if (d.kind() == DecisionKind.STEP_COUNT) {
            addWrong(byAnswer, d, d.correctAnswer() - 1, Misconception.OFF_BY_ONE_LEFT);
            addWrong(byAnswer, d, d.correctAnswer() + 1, Misconception.OFF_BY_ONE_RIGHT);
            addWrong(byAnswer, d, d.correctAnswer() - 2, Misconception.OFF_BY_ONE_LEFT);
            addWrong(byAnswer, d, d.correctAnswer() + 2, Misconception.OFF_BY_ONE_RIGHT);
        } else if (d.kind() == DecisionKind.GROWTH_ORDER) {
            for (int candidate : d.candidates()) {
                if (candidate != d.correctAnswer()) {
                    addWrong(byAnswer, d, candidate,
                            candidate < d.correctAnswer() ? Misconception.OFF_BY_ONE_LEFT
                                    : Misconception.OFF_BY_ONE_RIGHT);
                }
            }
        } else {
            throw new IllegalArgumentException("Unsupported decision kind: " + d.kind());
        }
        List<Option> list = new ArrayList<>(byAnswer.values());
        while (list.size() > 4) {
            list.remove(list.size() - 1);
        }
        shuffle(list, d, seed);
        return new PredictionSet(d, list);
    }

    /**
     * Builds the options for a T04–T09 decision from the decoys of the topic's buggy models
     * (spec 3.6, story S2-11): the correct answer plus every decoy answer a model really takes,
     * each carrying that model's misconception. Only candidate answers are kept, at most four
     * options; the order is shuffled deterministically from {@code seed}.
     */
    public static PredictionSet of(DecisionPoint d, long seed, Map<Integer, Misconception> decoys) {
        Map<Integer, Option> byAnswer = new LinkedHashMap<>();
        byAnswer.put(d.correctAnswer(), new Option(d.correctAnswer(), null));
        List<Integer> wrong = new ArrayList<>(decoys.keySet());
        Collections.sort(wrong);
        for (int answer : wrong) {
            Misconception m = decoys.get(answer);
            if (answer != d.correctAnswer() && m != null && d.candidates().contains(answer)
                    && !byAnswer.containsKey(answer)) {
                byAnswer.put(answer, new Option(answer, m));
            }
        }
        List<Option> list = new ArrayList<>(byAnswer.values());
        while (list.size() > 4) {
            list.remove(list.size() - 1);
        }
        shuffle(list, d, seed);
        return new PredictionSet(d, list);
    }

    private static void shuffle(List<Option> list, DecisionPoint d, long seed) {
        SeededRandom r = new SeededRandom(seed * 31 + d.stepIndex() * 7L + d.kind().ordinal());
        for (int i = list.size() - 1; i > 0; i--) {
            int k = r.nextInt(i + 1);
            Option t = list.get(i);
            list.set(i, list.get(k));
            list.set(k, t);
        }
    }

    private static void addWrong(Map<Integer, Option> map, DecisionPoint d, int answer, Misconception m) {
        if (d.candidates().contains(answer) && !map.containsKey(answer)) {
            map.put(answer, new Option(answer, m));
        }
    }

}
