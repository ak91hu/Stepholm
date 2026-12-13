package codeworld.learn;

import codeworld.algo.stack.ArrayQueue;
import codeworld.algo.stack.ArrayStack;
import codeworld.algo.stack.QueueOperation;
import codeworld.algo.stack.StackOperation;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.util.SeededRandom;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * T14 task generator: an empty vessel of capacity 5–12 plus an operation sequence of 6–14
 * PUSH/POP/STACK-EMPTY or ENQUEUE/DEQUEUE operations (spec 12, T14). Every question asks for
 * the next step at an operation boundary; each carries only its correct step for now, so no
 * option is ever hand-written — the decoys come with the misconception models of S4-09.
 *
 * <p>Mandatory cases (spec 12, T14): {@link Case#WRAPAROUND} (a head or tail index wraps past
 * the end of the array; only a queue run can cover it), {@link Case#OVERFLOW} (a PUSH or
 * ENQUEUE on the full vessel) and {@link Case#UNDERFLOW} (a POP or DEQUEUE on the empty
 * vessel). One draw in six drains or surges the vessel, so the taught states also occur
 * naturally.
 */
public final class StackQueueGenerator implements TaskGenerator {

    /** Cases that can be forced via {@code mustCover}. */
    public enum Case {
        /** A head or tail index wrapped past the end of the array. */
        WRAPAROUND,
        /** A PUSH or ENQUEUE ran on the full vessel. */
        OVERFLOW,
        /** A POP or DEQUEUE ran on the empty vessel. */
        UNDERFLOW;

        public CaseId id() {
            return new CaseId("T14", name());
        }
    }

    /** Textbook capacity n0 (middle of the 5–12 envelope). */
    public static final int N0 = 8;
    static final int MIN_CAP = 5;
    static final int MAX_CAP = 12;
    static final int MIN_OPS = 6;
    static final int MAX_OPS = 14;
    private static final int MAX_ATTEMPTS = 50;
    /** The golden textbook stack demo; never appears in the generated stream. */
    static final int TEXTBOOK_STACK_CAP = 6;
    static final List<StackOperation> TEXTBOOK_STACK_OPS = List.of(new StackOperation.Push(4),
            new StackOperation.Push(1), new StackOperation.Push(7), new StackOperation.Pop(),
            new StackOperation.Push(3), new StackOperation.Pop(), new StackOperation.Pop(),
            new StackOperation.StackEmpty());
    /** The golden textbook queue demo; never appears in the generated stream. */
    static final int TEXTBOOK_QUEUE_CAP = 6;
    static final List<QueueOperation> TEXTBOOK_QUEUE_OPS = List.of(new QueueOperation.Enqueue(4),
            new QueueOperation.Enqueue(1), new QueueOperation.Dequeue(), new QueueOperation.Enqueue(7),
            new QueueOperation.Enqueue(2), new QueueOperation.Dequeue());
    /** Hand-checked fallback bank: every scenario covers its documented case. */
    static final List<StackFallback> STACK_FALLBACK = List.of(
            new StackFallback(5, List.of(new StackOperation.Push(1), new StackOperation.Push(2),
                    new StackOperation.Push(3), new StackOperation.Push(4), new StackOperation.Push(5),
                    new StackOperation.Push(6), new StackOperation.Pop())),
            new StackFallback(6, List.of(new StackOperation.Pop(), new StackOperation.Push(4),
                    new StackOperation.Push(9), new StackOperation.Pop(), new StackOperation.Pop(),
                    new StackOperation.StackEmpty())),
            new StackFallback(5, List.of(new StackOperation.Pop(), new StackOperation.Push(1),
                    new StackOperation.Push(2), new StackOperation.Push(3), new StackOperation.Push(4),
                    new StackOperation.Push(5), new StackOperation.Push(6), new StackOperation.Pop(),
                    new StackOperation.Pop(), new StackOperation.Pop(), new StackOperation.Pop(),
                    new StackOperation.Pop(), new StackOperation.Pop())),
            new StackFallback(8, List.of(new StackOperation.Push(3), new StackOperation.Push(1),
                    new StackOperation.Push(4), new StackOperation.StackEmpty(), new StackOperation.Push(1),
                    new StackOperation.Push(5), new StackOperation.Pop(), new StackOperation.Pop())));
    static final List<QueueFallback> QUEUE_FALLBACK = List.of(
            new QueueFallback(5, List.of(new QueueOperation.Enqueue(1), new QueueOperation.Dequeue(),
                    new QueueOperation.Enqueue(2), new QueueOperation.Enqueue(3),
                    new QueueOperation.Enqueue(4), new QueueOperation.Enqueue(5),
                    new QueueOperation.Enqueue(6))),
            new QueueFallback(5, List.of(new QueueOperation.Enqueue(1), new QueueOperation.Enqueue(2),
                    new QueueOperation.Enqueue(3), new QueueOperation.Enqueue(4),
                    new QueueOperation.Enqueue(5), new QueueOperation.Enqueue(6),
                    new QueueOperation.Dequeue())),
            new QueueFallback(6, List.of(new QueueOperation.Dequeue(), new QueueOperation.Enqueue(4),
                    new QueueOperation.Enqueue(9), new QueueOperation.Dequeue(),
                    new QueueOperation.Enqueue(1), new QueueOperation.Enqueue(2))),
            new QueueFallback(5, List.of(new QueueOperation.Dequeue(), new QueueOperation.Enqueue(7),
                    new QueueOperation.Dequeue(), new QueueOperation.Enqueue(1),
                    new QueueOperation.Enqueue(2), new QueueOperation.Enqueue(3),
                    new QueueOperation.Enqueue(4), new QueueOperation.Enqueue(5),
                    new QueueOperation.Enqueue(9))),
            new QueueFallback(5, List.of(new QueueOperation.Dequeue(), new QueueOperation.Enqueue(7),
                    new QueueOperation.Dequeue(), new QueueOperation.Enqueue(1),
                    new QueueOperation.Enqueue(2), new QueueOperation.Enqueue(3),
                    new QueueOperation.Enqueue(4), new QueueOperation.Enqueue(5))));

    /** One hand-checked stack scenario with its vessel capacity. */
    record StackFallback(int capacity, List<StackOperation> ops) {
    }

    /** One hand-checked queue scenario with its vessel capacity. */
    record QueueFallback(int capacity, List<QueueOperation> ops) {
    }

    private int fallbackUses;

    @Override
    public String topic() {
        return "T14";
    }

    @Override
    public int version() {
        return 1;
    }

    /** Number of {@link #generate} calls that fell back to the hand-checked scenario bank. */
    public int fallbackUses() {
        return fallbackUses;
    }

    @Override
    public Task generate(long seed, Difficulty d, Set<CaseId> mustCover) {
        Set<Case> must = EnumSet.noneOf(Case.class);
        for (CaseId c : mustCover) {
            must.add(Case.valueOf(c.name()));
        }
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            SeededRandom r = new SeededRandom(seed * 0x9E3779B97F4A7C15L + attempt * 1_000_003L + version());
            boolean queue = must.contains(Case.WRAPAROUND) || r.nextBoolean();
            int cap = must.size() >= 2 ? MIN_CAP : MIN_CAP + r.nextInt(MAX_CAP - MIN_CAP + 1);
            Task t = queue ? tryQueue(cap, r, seed, d, must) : tryStack(cap, r, seed, d, must);
            if (t != null) {
                return t;
            }
        }
        fallbackUses++;
        for (StackFallback fb : STACK_FALLBACK) {
            Task t = tryBuildStack(fb.capacity(), new ArrayList<>(fb.ops()), seed, d, must);
            if (t != null) {
                return t;
            }
        }
        for (QueueFallback fb : QUEUE_FALLBACK) {
            Task t = tryBuildQueue(fb.capacity(), new ArrayList<>(fb.ops()), seed, d, must);
            if (t != null) {
                return t;
            }
        }
        throw new IllegalStateException("No T14 task for " + must);
    }

    Task tryStack(int cap, SeededRandom r, long seed, Difficulty d, Set<Case> must) {
        List<StackOperation> ops = drawStackOps(cap, r, d, must);
        if (ops == null) {
            return null;
        }
        return tryBuildStack(cap, ops, seed, d, must);
    }

    Task tryQueue(int cap, SeededRandom r, long seed, Difficulty d, Set<Case> must) {
        List<QueueOperation> ops = drawQueueOps(cap, r, d, must);
        if (ops == null) {
            return null;
        }
        return tryBuildQueue(cap, ops, seed, d, must);
    }

    Task tryBuildStack(int cap, List<StackOperation> ops, long seed, Difficulty d, Set<Case> must) {
        if (isTextbookStack(cap, ops)) {
            return null;
        }
        ArrayStack.Scenario scenario = new ArrayStack.Scenario(ops);
        Trace ref = ArrayStack.run(cap, scenario, seed);
        return finish(ref, scenario, ops.size(), cap, seed, d, must);
    }

    Task tryBuildQueue(int cap, List<QueueOperation> ops, long seed, Difficulty d, Set<Case> must) {
        if (isTextbookQueue(cap, ops)) {
            return null;
        }
        ArrayQueue.Scenario scenario = new ArrayQueue.Scenario(ops);
        Trace ref = ArrayQueue.run(cap, scenario, seed);
        return finish(ref, scenario, ops.size(), cap, seed, d, must);
    }

    private Task finish(Trace ref, Object input, int opCount, int cap, long seed, Difficulty d,
            Set<Case> must) {
        Set<Case> covered = cases(ref);
        if (!covered.containsAll(must)) {
            return null;
        }
        List<Integer> callSites = topLevelOpCalls(ref);
        if (callSites.size() != opCount) {
            return null;
        }
        int allowed = Math.max(1, d.decisions());
        List<DecisionPoint> decisions = new ArrayList<>();
        List<List<Choice>> choices = new ArrayList<>();
        for (int k = 0; k < callSites.size() && decisions.size() < allowed; k++) {
            int stepIndex = callSites.get(k);
            decisions.add(new DecisionPoint(stepIndex, DecisionKind.NEXT_STEP, 0, List.of(0)));
            choices.add(List.of(new Choice(ref.step(stepIndex), null)));
        }
        if (decisions.isEmpty()) {
            return null;
        }
        Set<CaseId> coveredIds = new HashSet<>();
        for (Case c : covered) {
            coveredIds.add(c.id());
        }
        double b = AdaptiveModel.difficulty(Stage.ENDLESS_PRACTICE, DecisionType.INDEX_ADDRESS, cap,
                N0, !must.isEmpty());
        return new Task(topic(), seed, version(), input, ref, decisions, coveredIds, b, choices);
    }

    /**
     * Stack operations on the empty vessel: a leading POP covers UNDERFLOW, a fill plus one
     * covers OVERFLOW, then random legal operations up to a target in 6–14; null when the
     * forced prefix already exceeds the budget (the attempt loop then retries).
     */
    static List<StackOperation> drawStackOps(int cap, SeededRandom r, Difficulty d, Set<Case> must) {
        List<StackOperation> ops = new ArrayList<>();
        int size = 0;
        if (must.contains(Case.UNDERFLOW)) {
            ops.add(new StackOperation.Pop());
        }
        if (must.contains(Case.OVERFLOW)) {
            for (int k = 0; k < cap; k++) {
                ops.add(new StackOperation.Push(value(r, d, cap)));
                size++;
            }
            ops.add(new StackOperation.Push(value(r, d, cap)));
        }
        int low = Math.max(ops.size(), MIN_OPS);
        if (low > MAX_OPS) {
            return null;
        }
        int target = low + r.nextInt(MAX_OPS - low + 1);
        while (ops.size() < target) {
            double u = r.nextDouble();
            if (size == 0) {
                if (u < 0.8) {
                    ops.add(new StackOperation.Push(value(r, d, cap)));
                    size++;
                } else if (u < 0.9) {
                    ops.add(new StackOperation.Pop());
                } else {
                    ops.add(new StackOperation.StackEmpty());
                }
            } else if (size == cap) {
                if (u < 0.5) {
                    ops.add(new StackOperation.Pop());
                    size--;
                } else if (u < 0.9) {
                    ops.add(new StackOperation.Push(value(r, d, cap)));
                } else {
                    ops.add(new StackOperation.StackEmpty());
                }
            } else {
                if (u < 0.5) {
                    ops.add(new StackOperation.Push(value(r, d, cap)));
                    size++;
                } else if (u < 0.9) {
                    ops.add(new StackOperation.Pop());
                    size--;
                } else {
                    ops.add(new StackOperation.StackEmpty());
                }
            }
        }
        return ops;
    }

    /**
     * Queue operations on the empty vessel: a leading DEQUEUE covers UNDERFLOW, a partial fill
     * plus a drain plus a full fill wraps the tail (WRAPAROUND), filling plus one covers
     * OVERFLOW, then random legal operations up to a target in 6–14; null when the forced
     * prefix already exceeds the budget (the attempt loop then retries).
     */
    static List<QueueOperation> drawQueueOps(int cap, SeededRandom r, Difficulty d, Set<Case> must) {
        List<QueueOperation> ops = new ArrayList<>();
        int head = 0;
        int tail = 0;
        int size = 0;
        if (must.contains(Case.UNDERFLOW)) {
            ops.add(new QueueOperation.Dequeue());
        }
        if (must.contains(Case.WRAPAROUND)) {
            ops.add(new QueueOperation.Enqueue(value(r, d, cap)));
            tail = (tail + 1) % cap;
            size++;
            ops.add(new QueueOperation.Dequeue());
            head = (head + 1) % cap;
            size--;
            for (int k = 0; k < cap; k++) {
                ops.add(new QueueOperation.Enqueue(value(r, d, cap)));
                tail = (tail + 1) % cap;
                size++;
            }
        }
        if (must.contains(Case.OVERFLOW)) {
            while (size < cap) {
                ops.add(new QueueOperation.Enqueue(value(r, d, cap)));
                tail = (tail + 1) % cap;
                size++;
            }
            ops.add(new QueueOperation.Enqueue(value(r, d, cap)));
        }
        int low = Math.max(ops.size(), MIN_OPS);
        if (low > MAX_OPS) {
            return null;
        }
        int target = low + r.nextInt(MAX_OPS - low + 1);
        while (ops.size() < target) {
            double u = r.nextDouble();
            if (size == 0) {
                if (u < 0.85) {
                    ops.add(new QueueOperation.Enqueue(value(r, d, cap)));
                    tail = (tail + 1) % cap;
                    size++;
                } else {
                    ops.add(new QueueOperation.Dequeue());
                }
            } else if (size == cap) {
                if (u < 0.5) {
                    ops.add(new QueueOperation.Dequeue());
                    head = (head + 1) % cap;
                    size--;
                } else {
                    ops.add(new QueueOperation.Enqueue(value(r, d, cap)));
                }
            } else {
                if (u < 0.6) {
                    ops.add(new QueueOperation.Enqueue(value(r, d, cap)));
                    tail = (tail + 1) % cap;
                    size++;
                } else {
                    ops.add(new QueueOperation.Dequeue());
                    head = (head + 1) % cap;
                    size--;
                }
            }
        }
        return ops;
    }

    static int value(SeededRandom r, Difficulty d, int cap) {
        int range = Math.max(cap, Math.min(99, d.valueRange()));
        return 1 + r.nextInt(range);
    }

    /** Step indices of the top-level operation frames (every operation opens exactly one). */
    static List<Integer> topLevelOpCalls(Trace ref) {
        List<Integer> out = new ArrayList<>();
        int depth = 0;
        for (int k = 0; k < ref.size(); k++) {
            Step s = ref.step(k);
            if (s instanceof Step.Call c) {
                if (depth == 1 && isOpProc(c.proc())) {
                    out.add(k);
                }
                depth++;
            } else if (s instanceof Step.Return) {
                depth--;
            }
        }
        return out;
    }

    static boolean isOpProc(String proc) {
        return ArrayStack.PUSH.equals(proc) || ArrayStack.POP.equals(proc)
                || ArrayStack.STACK_EMPTY.equals(proc) || ArrayQueue.ENQUEUE.equals(proc)
                || ArrayQueue.DEQUEUE.equals(proc);
    }

    /**
     * Cases the reference run exercises, read off its trace: OVERFLOW and UNDERFLOW are the
     * taught state notes; WRAPAROUND is a HEAD or TAIL register stepping back (only a queue
     * run carries those registers).
     */
    public static Set<Case> cases(Trace ref) {
        Set<Case> out = EnumSet.noneOf(Case.class);
        boolean queue = ArrayQueue.ID.equals(ref.algorithmId());
        for (Step s : ref.steps()) {
            if (s instanceof Step.Note n) {
                String key = n.messageKey();
                if (ArrayStack.OVERFLOW_NOTE.equals(key) || ArrayQueue.OVERFLOW_NOTE.equals(key)) {
                    out.add(Case.OVERFLOW);
                } else if (ArrayStack.UNDERFLOW_NOTE.equals(key)
                        || ArrayQueue.UNDERFLOW_NOTE.equals(key)) {
                    out.add(Case.UNDERFLOW);
                }
            } else if (queue && s instanceof Step.SetRegister reg
                    && (reg.register() == ArrayQueue.HEAD || reg.register() == ArrayQueue.TAIL)
                    && reg.newValue() < reg.oldValue()) {
                out.add(Case.WRAPAROUND);
            }
        }
        return out;
    }

    /** The golden textbook stack demo never appears in the generated stream. */
    static boolean isTextbookStack(int cap, List<StackOperation> ops) {
        return cap == TEXTBOOK_STACK_CAP && TEXTBOOK_STACK_OPS.equals(ops);
    }

    /** The golden textbook queue demo never appears in the generated stream. */
    static boolean isTextbookQueue(int cap, List<QueueOperation> ops) {
        return cap == TEXTBOOK_QUEUE_CAP && TEXTBOOK_QUEUE_OPS.equals(ops);
    }
}
