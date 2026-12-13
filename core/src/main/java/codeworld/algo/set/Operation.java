package codeworld.algo.set;

import java.util.List;

/**
 * One dynamic-set operation: the procedure name plus its key arguments. The seven operations
 * are the {@link DynamicSet} contract in executable form: scenarios and operation cards are
 * built from these, never from hand-written strings.
 */
public sealed interface Operation permits Operation.Search, Operation.Insert, Operation.Delete,
        Operation.Minimum, Operation.Maximum, Operation.Predecessor, Operation.Successor {

    /** Procedure name of this operation (one of the {@link DynamicSet} constants). */
    String proc();

    /** Key arguments of this operation (empty for MINIMUM and MAXIMUM). */
    List<Integer> args();

    /** {@code KERES(S, k)}: asks whether {@code k} is in the set. */
    record Search(int key) implements Operation {
        @Override
        public String proc() {
            return DynamicSet.SEARCH;
        }

        @Override
        public List<Integer> args() {
            return List.of(key);
        }
    }

    /** {@code BESZÚR(S, k)}: adds {@code k} to the set. */
    record Insert(int key) implements Operation {
        @Override
        public String proc() {
            return DynamicSet.INSERT;
        }

        @Override
        public List<Integer> args() {
            return List.of(key);
        }
    }

    /** {@code TÖRÖL(S, k)}: removes {@code k} from the set. */
    record Delete(int key) implements Operation {
        @Override
        public String proc() {
            return DynamicSet.DELETE;
        }

        @Override
        public List<Integer> args() {
            return List.of(key);
        }
    }

    /** {@code MINIMUM(S)}: the smallest key of the set. */
    record Minimum() implements Operation {
        @Override
        public String proc() {
            return DynamicSet.MINIMUM;
        }

        @Override
        public List<Integer> args() {
            return List.of();
        }
    }

    /** {@code MAXIMUM(S)}: the largest key of the set. */
    record Maximum() implements Operation {
        @Override
        public String proc() {
            return DynamicSet.MAXIMUM;
        }

        @Override
        public List<Integer> args() {
            return List.of();
        }
    }

    /** {@code MEGELŐZŐ(S, k)}: the greatest key below {@code k}. */
    record Predecessor(int key) implements Operation {
        @Override
        public String proc() {
            return DynamicSet.PREDECESSOR;
        }

        @Override
        public List<Integer> args() {
            return List.of(key);
        }
    }

    /** {@code RÁKÖVETKEZŐ(S, k)}: the smallest key above {@code k}. */
    record Successor(int key) implements Operation {
        @Override
        public String proc() {
            return DynamicSet.SUCCESSOR;
        }

        @Override
        public List<Integer> args() {
            return List.of(key);
        }
    }
}
