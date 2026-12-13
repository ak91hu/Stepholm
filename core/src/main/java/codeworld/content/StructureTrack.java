package codeworld.content;

import codeworld.algo.hash.ChainedTable;
import codeworld.algo.hash.DirectTable;
import codeworld.algo.hash.DivisionHash;
import codeworld.algo.hash.MultiplicationHash;
import codeworld.algo.hash.OpenAddressTable;
import codeworld.algo.list.SentinelList;
import codeworld.algo.objects.ArrayObjects;
import codeworld.algo.set.DynamicSet;
import codeworld.algo.set.OperationCard;
import codeworld.algo.set.SortedArraySet;
import codeworld.algo.stack.ArrayQueue;
import codeworld.algo.stack.ArrayStack;
import codeworld.algo.stack.QueueCard;
import codeworld.algo.stack.StackCard;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.tree.LeftChildRightSibling;
import codeworld.content.CodeTrack.Position;
import codeworld.content.CodeTrack.Var;
import codeworld.learn.StepQuestions;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Pseudocode positions of the data-structure runs (T13–T22): one textbook procedure per operation. */
final class StructureTrack {

    /** Number of pseudocode lines of every structure procedure. */
    static final Map<String, Integer> LINES = Map.ofEntries(
            Map.entry("SET-SEARCH", 6), Map.entry("SET-INSERT", 6), Map.entry("SET-DELETE", 5),
            Map.entry("SET-MINIMUM", 2), Map.entry("SET-MAXIMUM", 2), Map.entry("SET-PREDECESSOR", 3),
            Map.entry("SET-SUCCESSOR", 4), Map.entry(ArrayStack.PUSH, 4), Map.entry(ArrayStack.POP, 5),
            Map.entry(ArrayStack.STACK_EMPTY, 3), Map.entry(ArrayQueue.ENQUEUE, 6),
            Map.entry(ArrayQueue.DEQUEUE, 7), Map.entry("LIST-SEARCH", 4), Map.entry("LIST-INSERT", 7),
            Map.entry("LIST-DELETE", 5), Map.entry("LIST-MINIMUM", 5), Map.entry("LIST-MAXIMUM", 5),
            Map.entry("OBJECT-SEARCH", 4), Map.entry("OBJECT-INSERT", 7), Map.entry("OBJECT-DELETE", 6),
            Map.entry(ArrayObjects.ALLOCATE, 5), Map.entry(ArrayObjects.FREE_OBJECT, 2),
            Map.entry(LeftChildRightSibling.ENCODE, 2), Map.entry("DIRECT-ADDRESS-SEARCH", 1),
            Map.entry("DIRECT-ADDRESS-INSERT", 3), Map.entry("DIRECT-ADDRESS-DELETE", 3),
            Map.entry("DIRECT-ADDRESS-MINIMUM", 4), Map.entry("DIRECT-ADDRESS-MAXIMUM", 4),
            Map.entry("CHAINED-HASH-SEARCH", 4), Map.entry("CHAINED-HASH-INSERT", 5),
            Map.entry("CHAINED-HASH-DELETE", 5), Map.entry("CHAINED-HASH-MINIMUM", 4),
            Map.entry("CHAINED-HASH-MAXIMUM", 4), Map.entry("HASH-SEARCH", 6), Map.entry("HASH-INSERT", 7),
            Map.entry("HASH-MINIMUM", 4), Map.entry("HASH-MAXIMUM", 4), Map.entry(DivisionHash.ID, 2),
            Map.entry(MultiplicationHash.ID, 3));

    /** One running operation: its line and how far it got. */
    private static final class Op {
        private final String proc;
        private int line = 1;
        private int reads;
        private int writes;
        private boolean found;
        private boolean allocated;
        private Integer key;
        private Integer i;
        private Integer x;

        private Op(String proc) {
            this.proc = proc;
        }
    }

    private final Trace trace;
    private final String id;
    private final boolean packed;
    private final List<Position> positions = new ArrayList<>();

    private StructureTrack(Trace trace) {
        this.trace = trace;
        this.id = trace.algorithmId();
        this.packed = StructureText.packed(id, trace.finalState());
    }

    /** Textbook name of procedure {@code proc} of structure {@code id}, or null if it has no pseudocode. */
    static String procedure(String id, String proc) {
        String name;
        switch (id) {
            case SortedArraySet.ID:
                name = "SET-" + proc;
                break;
            case SentinelList.ID:
                name = "LIST-" + proc;
                break;
            case ArrayObjects.ID:
                name = ArrayObjects.ALLOCATE.equals(proc) || ArrayObjects.FREE_OBJECT.equals(proc) ? proc
                        : "OBJECT-" + proc;
                break;
            case DirectTable.ID:
                name = "DIRECT-ADDRESS-" + proc;
                break;
            case ChainedTable.ID:
                name = "CHAINED-HASH-" + proc;
                break;
            case ArrayStack.ID:
            case ArrayQueue.ID:
            case LeftChildRightSibling.ID:
            case DivisionHash.ID:
            case MultiplicationHash.ID:
                name = proc;
                break;
            default:
                name = "HASH-" + proc;
                break;
        }
        return LINES.containsKey(name) ? name : null;
    }

    /** The position of every state of {@code trace}. */
    static List<Position> of(Trace trace) {
        return new StructureTrack(trace).track();
    }

    private List<Position> track() {
        ArrayState state = new ArrayState(trace.initial());
        Op shown = new Op(firstProcedure());
        List<Op> stack = new ArrayList<>();
        positions.add(position(shown, state));
        for (int k = 0; k < trace.size(); k++) {
            Step step = trace.step(k);
            if (step instanceof Step.Call call) {
                String proc = procedure(id, call.proc());
                Op op = proc == null ? stack.isEmpty() ? shown : new Op(shown.proc) : new Op(proc);
                if (!stack.isEmpty()) {
                    Op caller = stack.get(stack.size() - 1);
                    caller.line = callLine(caller);
                    boolean nested = stack.size() > 1;
                    op.key = nested ? caller.key : argument(k + 1);
                    op.x = nested && ArrayObjects.FREE_OBJECT.equals(proc) ? caller.x
                            : LeftChildRightSibling.ENCODE.equals(proc) ? (Integer) call.p() : null;
                }
                stack.add(op);
            } else if (step instanceof Step.Return) {
                Op done = stack.remove(stack.size() - 1);
                if (ArrayObjects.ALLOCATE.equals(done.proc) && !stack.isEmpty()) {
                    stack.get(stack.size() - 1).x = done.x;
                }
            } else {
                Op top = stack.get(stack.size() - 1);
                boolean setup = stack.size() == 1;
                if (setup && top.writes > 0 && startsNext(step)) {
                    top = new Op(top.proc);
                    stack.set(0, top);
                }
                advance(top, step);
            }
            step.apply(state);
            if (stack.size() > 1 || stack.size() == 1 && !(step instanceof Step.Return)) {
                shown = stack.get(stack.size() - 1);
            }
            positions.add(position(shown, state));
        }
        return positions;
    }

    /** Initial keys of a hash table are inserted without a frame; every one is an insertion of its own. */
    private static boolean startsNext(Step step) {
        return step instanceof Step.Read || step instanceof Step.Note n && DivisionHash.NOTE.equals(n.messageKey())
                || step instanceof Step.SetRegister r && r.register() == 0;
    }

    private String firstProcedure() {
        if (id.equals(DivisionHash.ID) || id.equals(MultiplicationHash.ID)) {
            return id;
        }
        String insert = procedure(id, DynamicSet.INSERT);
        if (insert != null && (insert.startsWith("HASH-") || insert.startsWith("CHAINED-")
                || insert.startsWith("DIRECT-"))) {
            return insert;
        }
        for (int k = 1; k < trace.size(); k++) {
            if (trace.step(k) instanceof Step.Call call && procedure(id, call.proc()) != null) {
                return procedure(id, call.proc());
            }
        }
        throw new IllegalArgumentException("No operation in " + id);
    }

    /** The key argument of the operation that starts before step {@code from}, or null when it has none. */
    private Integer argument(int from) {
        for (int k = from; k < trace.size() && !(trace.step(k) instanceof Step.Return); k++) {
            if (trace.step(k) instanceof Step.SetRegister r && r.register() == keyRegister()) {
                return r.newValue();
            }
        }
        return null;
    }

    private static int callLine(Op caller) {
        if ("OBJECT-INSERT".equals(caller.proc)) {
            caller.allocated = true;
            return 2;
        }
        return "OBJECT-DELETE".equals(caller.proc) ? 6 : caller.line;
    }

    private void advance(Op op, Step step) {
        if (step instanceof Step.SetRegister r && r.register() == keyRegister()) {
            op.key = r.newValue();
        }
        if (step instanceof Step.CompareValue s) {
            op.i = s.i();
            op.x = packed ? s.i() / ArrayObjects.WORDS : s.i();
            op.found = s.result() == 0;
        } else if (step instanceof Step.CompareValueAt s) {
            op.x = s.i();
            op.found = s.result() == 0;
        } else if (step instanceof Step.Compare s) {
            op.x = s.i();
        } else if (step instanceof Step.Note n) {
            note(op, n);
        }
        op.line = line(op, step);
        if (step instanceof Step.Read || step instanceof Step.ReadAt) {
            op.reads++;
        } else if (step instanceof Step.Write s) {
            op.writes++;
            if (op.writes == 1 && "LIST-INSERT".equals(op.proc)) {
                op.x = s.index();
            }
        } else if (step instanceof Step.WriteAt s) {
            op.writes++;
            if (op.writes == 1 && "CHAINED-HASH-INSERT".equals(op.proc)
                    || LeftChildRightSibling.ENCODE.equals(op.proc)) {
                op.x = s.index();
            }
        }
    }

    private static void note(Op op, Step.Note n) {
        Object[] args = n.args();
        if (OpenAddressTable.PROBE_NOTE.equals(n.messageKey())) {
            op.key = (Integer) args[0];
            op.i = (Integer) args[1];
            op.x = (Integer) args[2];
        } else if (StepQuestions.hashValue(n) != null) {
            op.key = (Integer) args[0];
            op.i = StepQuestions.hashValue(n);
        } else if (ArrayObjects.ALLOC_NOTE.equals(n.messageKey())) {
            op.x = (Integer) args[0];
        }
    }

    private int keyRegister() {
        return ArrayObjects.ID.equals(id) ? ArrayObjects.KEY : 0;
    }

    /** Whether the finished operation answered NIL or changed nothing. */
    private static boolean without(Step.Note n) {
        Integer result;
        if (n.args().length == 0) {
            return false;
        }
        if (n.args()[0] instanceof OperationCard card) {
            result = card.result();
        } else if (n.args()[0] instanceof StackCard card) {
            result = card.result();
        } else if (n.args()[0] instanceof QueueCard card) {
            result = card.result();
        } else {
            return false;
        }
        return result == null || result == 0;
    }

    private static boolean card(Step.Note n) {
        return OperationCard.NOTE.equals(n.messageKey()) || StackCard.NOTE.equals(n.messageKey())
                || QueueCard.NOTE.equals(n.messageKey());
    }

    /** The line of {@code op} that performs {@code step}. */
    private int line(Op op, Step step) {
        boolean card = step instanceof Step.Note n && card(n);
        boolean nothing = card && without((Step.Note) step);
        switch (op.proc) {
            case "SET-SEARCH":
                return card ? op.found ? 5 : 6 : step instanceof Step.CompareValue ? 2 : 1;
            case "SET-INSERT":
                return card ? nothing ? 2 : 6 : step instanceof Step.Copy ? 4 : step instanceof Step.Write ? 5
                        : sizeStep(step) ? 6 : 1;
            case "SET-DELETE":
                return card ? nothing ? 2 : 5 : step instanceof Step.Copy ? 4 : sizeStep(step) ? 5 : 1;
            case "SET-MINIMUM":
            case "SET-MAXIMUM":
                return card && op.reads == 0 ? 1 : 2;
            case "SET-PREDECESSOR":
                return card ? nilCard(step) ? 2 : 3 : 1;
            case "SET-SUCCESSOR":
                return card ? nilCard(step) ? 3 : 4 : 1;
            case ArrayStack.PUSH:
                return card ? nothing ? 2 : 4 : step instanceof Step.Note ? 2 : step instanceof Step.Write ? 3
                        : sizeStep(step) ? 4 : 1;
            case ArrayStack.POP:
                return card ? nilCard(step) ? 2 : 5 : step instanceof Step.Note ? 2
                        : step instanceof Step.Read ? 3 : 4;
            case ArrayStack.STACK_EMPTY:
                return nothing ? 3 : 2;
            case ArrayQueue.ENQUEUE:
                return card ? nothing ? 2 : 6 : step instanceof Step.Note ? 2 : step instanceof Step.Write ? 3
                        : queueIndexLine(step, ArrayQueue.TAIL);
            case ArrayQueue.DEQUEUE:
                return card ? nilCard(step) ? 2 : 7 : step instanceof Step.Note ? 2
                        : step instanceof Step.Read ? 3 : queueIndexLine(step, ArrayQueue.HEAD);
            case "LIST-SEARCH":
            case "OBJECT-SEARCH":
                return card ? 4 : compare(step) ? 2 : reading(step) && (op.x != null || op.reads > 0) ? 3 : 1;
            case "LIST-INSERT":
                return card ? nothing ? 1 : 7 : step instanceof Step.Write ? 2
                        : step instanceof Step.WriteAt ? Math.min(6, 2 + op.writes)
                        : sizeStep(step) ? 7 : op.writes > 0 ? 3 : 1;
            case "LIST-DELETE":
                return card ? nothing ? 2 : 5 : step instanceof Step.WriteAt ? Math.min(4, 3 + op.writes)
                        : sizeStep(step) ? 5 : op.found && !compare(step) ? 3 : 1;
            case "LIST-MINIMUM":
            case "LIST-MAXIMUM":
                return card ? 5 : step instanceof Step.Compare ? 3 : op.reads == 0 ? 1 : 4;
            case "OBJECT-INSERT":
                return card ? nothing ? op.allocated ? 2 : 1 : 7 : writing(step) ? Math.min(6, 3 + op.writes)
                        : step instanceof Step.SetRegister && op.writes > 0 ? 7 : 1;
            case "OBJECT-DELETE":
                return objectDeleteLine(op, step, card, nothing);
            case ArrayObjects.ALLOCATE:
                return step instanceof Step.Note n ? ArrayObjects.OUT_OF_STORAGE.equals(n.messageKey()) ? 2 : 5 : 4;
            case ArrayObjects.FREE_OBJECT:
                return writing(step) ? 1 : 2;
            case LeftChildRightSibling.ENCODE:
                return step instanceof Step.WriteAt s && LeftChildRightSibling.RIGHT.equals(s.array()) ? 2 : 1;
            case "DIRECT-ADDRESS-INSERT":
            case "DIRECT-ADDRESS-DELETE":
                return card ? nothing ? 1 : 3 : step instanceof Step.Write ? 2 : sizeStep(step) ? 3 : 1;
            case "DIRECT-ADDRESS-MINIMUM":
            case "DIRECT-ADDRESS-MAXIMUM":
                return card ? 4 : 2;
            case "CHAINED-HASH-SEARCH":
                return card ? 4 : compare(step) ? 2 : step instanceof Step.ReadAt s
                        && ChainedTable.NEXT.equals(s.array()) ? 3 : op.found ? 4 : 1;
            case "CHAINED-HASH-INSERT":
                return chainedInsertLine(op, step, card, nothing);
            case "CHAINED-HASH-DELETE":
                return card ? nothing ? 2 : 5 : step instanceof Step.Write ? 3 : step instanceof Step.WriteAt ? 4
                        : sizeStep(step) ? 5 : 1;
            case "CHAINED-HASH-MINIMUM":
            case "CHAINED-HASH-MAXIMUM":
                return card ? 4 : step instanceof Step.Read ? 1 : step instanceof Step.ReadAt s
                        && ChainedTable.NEXT.equals(s.array()) ? 2 : 3;
            case "HASH-SEARCH":
                return card ? nilCard(step) ? 6 : 3 : step instanceof Step.Read ? 3
                        : step instanceof Step.Note ? 2 : 1;
            case "HASH-INSERT":
                return card ? nothing ? 3 : 4 : step instanceof Step.Read ? 3 : step instanceof Step.Note ? 2
                        : step instanceof Step.Write || op.writes > 0 ? 4 : 1;
            case "HASH-MINIMUM":
            case "HASH-MAXIMUM":
                return card ? 4 : 3;
            case MultiplicationHash.ID:
                return step instanceof Step.Note ? 2 : 1;
            default:
                return 1;
        }
    }

    private static int objectDeleteLine(Op op, Step step, boolean card, boolean nothing) {
        if (card) {
            return nothing ? 2 : 6;
        }
        if (writing(step)) {
            boolean prev = step instanceof Step.WriteAt s ? ArrayObjects.PREV.equals(s.array())
                    : ((Step.Write) step).index() % ArrayObjects.WORDS == 2;
            return op.writes == 0 ? 3 : prev ? 4 : 5;
        }
        if (step instanceof Step.SetRegister && op.writes > 0) {
            return 5;
        }
        return op.found && !compare(step) ? 3 : 1;
    }

    private static int chainedInsertLine(Op op, Step step, boolean card, boolean nothing) {
        if (card) {
            return nothing ? 1 : 5;
        }
        if (step instanceof Step.Write) {
            return 4;
        }
        if (step instanceof Step.WriteAt s) {
            return ChainedTable.KEYS.equals(s.array()) ? 2 : 3;
        }
        return op.writes > 0 ? 5 : 1;
    }

    private static int queueIndexLine(Step step, int register) {
        if (!(step instanceof Step.SetRegister r) || r.register() == ArrayQueue.X) {
            return 1;
        }
        return r.register() != register ? 6 : r.newValue() == 0 ? 4 : 5;
    }

    private static boolean nilCard(Step step) {
        return step instanceof Step.Note n && (n.args()[0] instanceof OperationCard c && c.isNil()
                || n.args()[0] instanceof StackCard s && s.isNil() || n.args()[0] instanceof QueueCard q && q.isNil());
    }

    private static boolean sizeStep(Step step) {
        return step instanceof Step.SetRegister r && r.register() != 0;
    }

    private static boolean compare(Step step) {
        return step instanceof Step.CompareValue || step instanceof Step.CompareValueAt;
    }

    private static boolean reading(Step step) {
        return step instanceof Step.Read || step instanceof Step.ReadAt;
    }

    private static boolean writing(Step step) {
        return step instanceof Step.Write || step instanceof Step.WriteAt;
    }

    private Position position(Op op, ArrayState state) {
        return new Position(op.proc, op.line, vars(op, state));
    }

    private static Integer place(Integer index) {
        return index == null ? null : index + 1;
    }

    private List<Var> vars(Op op, ArrayState state) {
        Var key = new Var("k", op.key);
        switch (id) {
            case SortedArraySet.ID:
                return List.of(key, new Var("i", place(op.i)),
                        new Var("var.size", state.register(SortedArraySet.SIZE)));
            case ArrayStack.ID:
                return List.of(new Var("x", op.key), new Var("var.top", state.register(ArrayStack.TOP)),
                        new Var("n", state.size()));
            case ArrayQueue.ID:
                return List.of(new Var("var.head", place(state.register(ArrayQueue.HEAD))),
                        new Var("var.tail", place(state.register(ArrayQueue.TAIL))),
                        new Var("var.size", state.register(ArrayQueue.SIZE)));
            case ArrayObjects.ID:
                return List.of(key, new Var("x", op.x), new Var("var.free", state.register(ArrayObjects.FREE)));
            case LeftChildRightSibling.ID:
                return List.of(new Var("x", op.x));
            case SentinelList.ID:
                return List.of(key, new Var("x", op.x));
            case DirectTable.ID:
                return List.of(key, new Var("var.size", state.register(DirectTable.SIZE)), new Var("m", state.size()));
            case ChainedTable.ID:
                return List.of(key, new Var("h(k)", op.i), new Var("var.size", state.register(ChainedTable.SIZE)));
            case DivisionHash.ID:
            case MultiplicationHash.ID:
                return List.of(new Var("k", trace.initial()[0]), new Var("h", op.i));
            default:
                return List.of(key, new Var("i", op.i), new Var("j", op.x));
        }
    }
}