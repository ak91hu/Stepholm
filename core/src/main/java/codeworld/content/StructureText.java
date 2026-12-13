package codeworld.content;

import codeworld.algo.hash.ChainedTable;
import codeworld.algo.hash.DivisionHash;
import codeworld.algo.hash.MultiplicationHash;
import codeworld.algo.hash.OpenAddressTable;
import codeworld.algo.list.SentinelList;
import codeworld.algo.objects.ArrayObjects;
import codeworld.algo.set.SortedArraySet;
import codeworld.algo.stack.ArrayQueue;
import codeworld.algo.stack.ArrayStack;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.Step;
import codeworld.algo.tree.LeftChildRightSibling;
import codeworld.game.PlayerAction;
import codeworld.i18n.Msg;
import codeworld.learn.Structures;

/** Textbook names of the cells, pointers and steps of the data-structure runs (T13–T22). */
public final class StructureText {

    private StructureText() {
    }

    /** Displayed number of cell {@code index}. */
    public static int place(String id, int index) {
        return index + Structures.firstIndex(id);
    }

    /** Whether the objects of {@code state} are packed into one array (key, next, prev). */
    public static boolean packed(String id, ArrayState state) {
        return ArrayObjects.ID.equals(id) && !state.hasArray(ArrayObjects.NEXT);
    }

    /** Whether cell {@code index} of {@code array} holds a pointer. */
    public static boolean link(String id, ArrayState state, String array, int index) {
        if (ArrayState.MAIN.equals(array)) {
            return ChainedTable.ID.equals(id) || packed(id, state) && index % ArrayObjects.WORDS != 0;
        }
        return !ChainedTable.KEYS.equals(array);
    }

    /** Name of {@code array}: S, V, key, next, T … */
    public static String array(Msg msg, String id, String array) {
        switch (array) {
            case SentinelList.NEXT:
                return msg.get("var.next");
            case SentinelList.PREV:
                return msg.get("var.prev");
            case ChainedTable.KEYS:
                return msg.get("var.key");
            case LeftChildRightSibling.LEFT:
                return msg.get("var.left");
            case LeftChildRightSibling.RIGHT:
                return msg.get("var.right");
            default:
                break;
        }
        switch (id) {
            case SortedArraySet.ID:
                return "S";
            case ArrayStack.ID:
                return msg.get("var.stack");
            case ArrayQueue.ID:
                return msg.get("var.queue");
            case SentinelList.ID:
            case ArrayObjects.ID:
            case LeftChildRightSibling.ID:
                return msg.get("var.key");
            case DivisionHash.ID:
            case MultiplicationHash.ID:
                return "k";
            default:
                return "T";
        }
    }

    /** Textbook notation of a cell, e.g. {@code next[3]}; packed objects are named field by field. */
    public static String cell(Msg msg, String id, ArrayState state, String array, int index) {
        if (ArrayState.MAIN.equals(array) && packed(id, state)) {
            String field = msg.get(index % ArrayObjects.WORDS == 0 ? "var.key"
                    : index % ArrayObjects.WORDS == 1 ? "var.next" : "var.prev");
            return field + "[" + index / ArrayObjects.WORDS + "]";
        }
        return array(msg, id, array) + "[" + place(id, index) + "]";
    }

    /** Displayed content of a cell: NIL for the null pointer and for an empty slot. */
    public static String value(String id, ArrayState state, String array, int index, int value) {
        return nil(id, state, array, index, value) ? "NIL" : Integer.toString(value);
    }

    /** A player's action in textbook notation. */
    public static String action(Msg msg, String id, ArrayState state, PlayerAction action) {
        if (action instanceof PlayerAction.Write a) {
            return step(msg, id, state, new Step.Write(a.index(), 0, a.value()));
        }
        if (action instanceof PlayerAction.WriteAt a) {
            return step(msg, id, state, new Step.WriteAt(a.array(), a.index(), 0, a.value()));
        }
        if (action instanceof PlayerAction.Copy a) {
            return step(msg, id, state, new Step.Copy(a.from(), a.fromIndex(), a.to(), a.toIndex(), 0));
        }
        throw new IllegalArgumentException("Not a structure action: " + action);
    }

    /** Whether {@code value} in this cell means "nothing". The sentinel of the list is a real node. */
    public static boolean nil(String id, ArrayState state, String array, int index, int value) {
        if (ChainedTable.ID.equals(id)) {
            return value == ChainedTable.NIL && link(id, state, array, index);
        }
        if (ArrayObjects.ID.equals(id) || LeftChildRightSibling.ID.equals(id)) {
            return value == 0 && link(id, state, array, index);
        }
        return value == OpenAddressTable.EMPTY && Structures.firstIndex(id) == 0 && !SentinelList.ID.equals(id);
    }

    /** Symbol of the register {@code register} changed by an operation, e.g. {@code top[S]}. */
    private static String register(Msg msg, String id, int register) {
        switch (id) {
            case ArrayStack.ID:
                return msg.get("var.top") + "[" + msg.get("var.stack") + "]";
            case ArrayQueue.ID:
                return msg.get(register == ArrayQueue.HEAD ? "var.head" : register == ArrayQueue.TAIL ? "var.tail"
                        : "var.size") + "[" + msg.get("var.queue") + "]";
            case ArrayObjects.ID:
                return register == ArrayObjects.FREE ? msg.get("var.free")
                        : msg.get("var.head") + "[L" + register + "]";
            default:
                return msg.get("var.size");
        }
    }

    private static String registerValue(String id, int register, int value) {
        if (ArrayObjects.ID.equals(id)) {
            return value == ArrayObjects.NIL ? "NIL" : Integer.toString(value);
        }
        boolean place = ArrayQueue.ID.equals(id) && (register == ArrayQueue.HEAD || register == ArrayQueue.TAIL);
        return Integer.toString(place ? value + 1 : value);
    }

    /** One step in textbook notation, e.g. {@code next[3] ← 5}, or null when it changes nothing visible. */
    public static String step(Msg msg, String id, ArrayState state, Step step) {
        if (step instanceof Step.Write s) {
            return cell(msg, id, state, ArrayState.MAIN, s.index()) + " ← "
                    + value(id, state, ArrayState.MAIN, s.index(), s.newValue());
        }
        if (step instanceof Step.WriteAt s) {
            return cell(msg, id, state, s.array(), s.index()) + " ← "
                    + value(id, state, s.array(), s.index(), s.newValue());
        }
        if (step instanceof Step.Copy s) {
            return cell(msg, id, state, s.to(), s.j()) + " ← " + cell(msg, id, state, s.from(), s.i());
        }
        if (step instanceof Step.SetRegister s) {
            return register(msg, id, s.register()) + " ← " + registerValue(id, s.register(), s.newValue());
        }
        if (step instanceof Step.Note n && (DivisionHash.NOTE.equals(n.messageKey())
                || MultiplicationHash.NOTE.equals(n.messageKey()))) {
            return "h(" + n.args()[0] + ") = " + n.args()[n.args().length - 1];
        }
        if (step instanceof Step.Return) {
            return msg.get("opt.opEnd");
        }
        return null;
    }
}