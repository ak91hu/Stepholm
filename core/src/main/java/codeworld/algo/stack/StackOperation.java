package codeworld.algo.stack;

import java.util.List;

/**
 * One stack operation: the procedure name plus its value argument. PUSH carries the pushed
 * value; POP and STACK-EMPTY carry none. Scenarios and operation cards are built from these,
 * never from hand-written strings.
 */
public sealed interface StackOperation permits StackOperation.Push, StackOperation.Pop,
        StackOperation.StackEmpty {

    /** Procedure name of this operation (one of the {@link ArrayStack} constants). */
    String proc();

    /** Value argument of this operation (empty for POP and STACK-EMPTY). */
    List<Integer> args();

    /** {@code VEREMBE(V, x)}: pushes {@code x} on the stack. */
    record Push(int value) implements StackOperation {
        @Override
        public String proc() {
            return ArrayStack.PUSH;
        }

        @Override
        public List<Integer> args() {
            return List.of(value);
        }
    }

    /** {@code VEREMBŐL(V)}: removes and returns the top element, NIL when empty. */
    record Pop() implements StackOperation {
        @Override
        public String proc() {
            return ArrayStack.POP;
        }

        @Override
        public List<Integer> args() {
            return List.of();
        }
    }

    /** {@code ÜRES-VEREM(V)}: asks whether the stack holds no element. */
    record StackEmpty() implements StackOperation {
        @Override
        public String proc() {
            return ArrayStack.STACK_EMPTY;
        }

        @Override
        public List<Integer> args() {
            return List.of();
        }
    }
}
