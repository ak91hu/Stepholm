package codeworld.content;

import codeworld.algo.hash.ChainedTable;
import codeworld.algo.hash.DirectTable;
import codeworld.algo.hash.DivisionHash;
import codeworld.algo.hash.DoubleHashing;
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
import codeworld.algo.tree.LeftChildRightSibling;
import codeworld.content.Narration.Line;
import java.util.Map;

/** Narration of the data-structure runs (T13–T22): every step told in the words of its structure. */
final class StructureNarration {

    private StructureNarration() {
    }

    /** Text of {@code step} of structure {@code id}; {@code before} is the state before it. */
    static Line of(String id, Step step, ArrayState before) {
        if (step instanceof Step.Call s) {
            String proc = StructureTrack.procedure(id, s.proc());
            return line("narr.s.call", "name", proc == null ? s.proc() : proc);
        }
        if (step instanceof Step.Return s) {
            return before.callStack().size() <= 1 ? line("narr.s.done")
                    : line("narr.s.return", "name", name(id, s.proc()));
        }
        if (step instanceof Step.SetRegister s) {
            return register(id, s.register(), s.newValue());
        }
        if (step instanceof Step.Note s) {
            return note(s);
        }
        if (step instanceof Step.Write s) {
            return write(id, before, ArrayState.MAIN, s.index(), s.newValue());
        }
        if (step instanceof Step.WriteAt s) {
            return write(id, before, s.array(), s.index(), s.newValue());
        }
        if (step instanceof Step.Read s) {
            return read(id, before, ArrayState.MAIN, s.index(), s.value());
        }
        if (step instanceof Step.ReadAt s) {
            return read(id, before, s.array(), s.index(), s.value());
        }
        if (step instanceof Step.Copy s) {
            return line("narr.s.shift", "value", s.value(), "j", s.i() + 1, "to", s.j() + 1);
        }
        if (step instanceof Step.CompareValue s) {
            return line("narr.s.compare", "value", before.value(s.i()), "key", s.value());
        }
        if (step instanceof Step.CompareValueAt s) {
            return line("narr.s.compare", "value", before.value(s.array(), s.i()), "key", s.value());
        }
        if (step instanceof Step.Compare s) {
            return line("narr.s.best", "value", before.value(s.i()), "key", before.value(s.j()));
        }
        return step instanceof Step.Alloc s ? line("narr.s.alloc", "count", s.length()) : null;
    }

    private static String name(String id, String proc) {
        String known = StructureTrack.procedure(id, proc);
        return known == null ? proc : known;
    }

    private static Line register(String id, int register, int value) {
        switch (id) {
            case ArrayStack.ID:
                return register == ArrayStack.X ? line("narr.s.key", "key", value)
                        : value == 0 ? line("narr.s.topEmpty") : line("narr.s.top", "pos", value);
            case ArrayQueue.ID:
                return register == ArrayQueue.X ? line("narr.s.key", "key", value)
                        : register == ArrayQueue.HEAD ? line("narr.s.head", "pos", value + 1)
                        : register == ArrayQueue.TAIL ? line("narr.s.tail", "pos", value + 1)
                        : line("narr.s.size", "value", value);
            case ArrayObjects.ID:
                if (register == ArrayObjects.KEY) {
                    return line("narr.s.key", "key", value);
                }
                if (register == ArrayObjects.FREE) {
                    return value == 0 ? line("narr.s.freeEmpty") : line("narr.s.free", "pos", value);
                }
                return value == 0 ? line("narr.s.listEmpty", "n", register)
                        : line("narr.s.listHead", "n", register, "pos", value);
            case LeftChildRightSibling.ID:
                return line("narr.s.root", "pos", value);
            case ChainedTable.ID:
                if (register == ChainedTable.FREE) {
                    return line("narr.s.nextNode", "pos", value);
                }
                break;
            default:
                break;
        }
        return register == SortedArraySet.KEY ? line("narr.s.key", "key", value)
                : line("narr.s.size", "value", value);
    }

    private static Line write(String id, ArrayState state, String array, int index, int value) {
        int cell = StructureText.packed(id, state) ? index / ArrayObjects.WORDS : index;
        if (StructureText.link(id, state, array, index)) {
            String field = field(id, state, array, index);
            return StructureText.nil(id, state, array, index, value) ? line("narr.s." + field + "Nil", "to", cell)
                    : line("narr.s." + field, "to", cell, "pos", value);
        }
        if (SentinelList.ID.equals(id) || ArrayObjects.ID.equals(id) || ChainedTable.ID.equals(id)) {
            return line("narr.s.nodeKey", "to", cell, "value", value);
        }
        if (StructureText.place(id, 0) == 1) {
            return line("narr.s.place", "to", index + 1, "value", value);
        }
        return value == OpenAddressTable.EMPTY ? line("narr.s.slotEmpty", "to", index)
                : line("narr.s.slot", "to", index, "value", value);
    }

    private static String field(String id, ArrayState state, String array, int index) {
        if (ArrayState.MAIN.equals(array)) {
            return ChainedTable.ID.equals(id) ? "chain" : index % ArrayObjects.WORDS == 1 ? "next" : "prev";
        }
        switch (array) {
            case SentinelList.PREV:
                return "prev";
            case LeftChildRightSibling.LEFT:
                return "left";
            case LeftChildRightSibling.RIGHT:
                return "right";
            default:
                return "next";
        }
    }

    private static Line read(String id, ArrayState state, String array, int index, int value) {
        int cell = StructureText.packed(id, state) ? index / ArrayObjects.WORDS : index;
        if (StructureText.link(id, state, array, index)) {
            return line("narr.s.follow", "to", cell, "value", StructureText.value(id, state, array, index, value));
        }
        if (StructureText.place(id, 0) == 1) {
            return line("narr.s.readPlace", "to", index + 1, "value", value);
        }
        if (ChainedTable.ID.equals(id) || SentinelList.ID.equals(id) || ArrayObjects.ID.equals(id)) {
            return line("narr.s.readNode", "to", cell, "value", value);
        }
        return value == OpenAddressTable.EMPTY ? line("narr.s.readEmpty", "to", index)
                : line("narr.s.readSlot", "to", index, "value", value);
    }

    private static Line note(Step.Note s) {
        Object[] a = s.args();
        if (a.length > 0 && a[0] instanceof OperationCard card) {
            return card(card.op(), card.args().isEmpty() ? null : card.args().get(0), card.result());
        }
        if (a.length > 0 && a[0] instanceof StackCard card) {
            return vessel(card.op(), card.result());
        }
        if (a.length > 0 && a[0] instanceof QueueCard card) {
            return vessel(card.op(), card.result());
        }
        switch (s.messageKey()) {
            case ArrayStack.OVERFLOW_NOTE:
            case ArrayQueue.OVERFLOW_NOTE:
                return line("narr.overflow", "value", a[0]);
            case ArrayStack.UNDERFLOW_NOTE:
            case ArrayQueue.UNDERFLOW_NOTE:
                return line("narr.underflow");
            case ArrayObjects.OUT_OF_STORAGE:
                return line("narr.noRoom");
            case ArrayObjects.ALLOC_NOTE:
                return line("narr.allocCell", "pos", a[0]);
            case ArrayObjects.FREE_NOTE:
                return line("narr.freeCell", "pos", a[0]);
            case OpenAddressTable.PROBE_NOTE:
                return line("narr.probe", "n", (Integer) a[1] + 1, "pos", a[2]);
            case DivisionHash.NOTE:
                return line("narr.divide", "key", a[0], "n", a[1], "count", a[2]);
            case MultiplicationHash.NOTE:
                return line("narr.multiply", "key", a[0], "a", a[1], "n", 1 << (Integer) a[2], "b", a[4], "k", a[3],
                        "count", a[5]);
            case DivisionHash.TRAP_NOTE:
                return line("narr.trap", "n", a[1]);
            case DoubleHashing.COPRIME_NOTE:
                return line("narr.coprime", "count", a[1], "n", a[2]);
            case ChainedTable.CHAIN_NOTE:
                return line("narr.chainLink", "key", a[0], "pos", a[1]);
            case ChainedTable.LOAD_NOTE:
                return line("narr.loadFactor", "count", a[0], "n", a[1]);
            case DirectTable.WASTE_NOTE:
                return line("narr.waste", "count", a[0], "n", a[1]);
            default:
                return null;
        }
    }

    private static Line vessel(String op, Integer result) {
        switch (op) {
            case ArrayStack.STACK_EMPTY:
                return line(result == 1 ? "narr.s.empty" : "narr.s.notEmpty");
            case ArrayStack.PUSH:
            case ArrayQueue.ENQUEUE:
                return line(result == 1 ? "narr.s.stored" : "narr.s.notStored");
            default:
                return result == null ? line("narr.s.none") : line("narr.s.taken", "value", result);
        }
    }

    private static Line card(String op, Integer key, Integer result) {
        switch (op) {
            case DynamicSet.SEARCH:
                return line(result == null ? "narr.s.missing" : "narr.s.found", "key", key);
            case DynamicSet.INSERT:
                return line(result == 1 ? "narr.s.inserted" : "narr.s.notInserted", "key", key);
            case DynamicSet.DELETE:
                return line(result == 1 ? "narr.s.deleted" : "narr.s.missing", "key", key);
            case DynamicSet.MINIMUM:
                return result == null ? line("narr.s.none") : line("narr.s.min", "value", result);
            case DynamicSet.MAXIMUM:
                return result == null ? line("narr.s.none") : line("narr.s.max", "value", result);
            case DynamicSet.PREDECESSOR:
                return result == null ? line("narr.s.none") : line("narr.s.pred", "key", key, "value", result);
            default:
                return result == null ? line("narr.s.none") : line("narr.s.succ", "key", key, "value", result);
        }
    }

    private static Line line(String key, Object... pairs) {
        Map<String, Object> args = new java.util.LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            args.put((String) pairs[i], pairs[i + 1]);
        }
        return new Line(key, args);
    }
}