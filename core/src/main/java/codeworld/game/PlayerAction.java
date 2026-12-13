package codeworld.game;

import codeworld.algo.trace.Step;
import java.util.Objects;
import java.util.Set;

/**
 * One array operation the player performs in EXECUTE mode, in 1:1 correspondence with the
 * state-changing {@link Step} records: {@code Swap} for {@link Step.Swap}, {@code Write} for
 * {@link Step.Write} (a shift), {@code Load}/{@code Store} for the key register traffic on the main
 * array, {@code LoadAt}/{@code StoreAt} for the same on an auxiliary array or a bucket,
 * {@code WriteAt} for an auxiliary write (zeroing, cumulative, decrement), {@code Copy} for a move
 * between two arrays, {@code Count} for a counter increment, {@code BucketAppend} for dropping an
 * element into a bucket. Values the player cannot choose (the moved value) are taken from the
 * current state; values the player does choose (a write target) are part of the action. Pure
 * selection (marking a cell) is not an action and is never judged.
 */
public sealed interface PlayerAction
        permits PlayerAction.Swap, PlayerAction.Write, PlayerAction.Load, PlayerAction.Store,
        PlayerAction.LoadAt, PlayerAction.StoreAt, PlayerAction.WriteAt, PlayerAction.Copy,
        PlayerAction.Count, PlayerAction.BucketAppend {

    /** True when this action performs exactly {@code step}. */
    boolean matches(Step step);

    /** The {@link Step} type this action performs (for per-level configuration). */
    Class<? extends Step> stepType();

    /** Exchange of {@code A[i]} and {@code A[j]}. */
    record Swap(int i, int j) implements PlayerAction {
        @Override
        public boolean matches(Step step) {
            return step instanceof Step.Swap s && s.i() == i && s.j() == j;
        }

        @Override
        public Class<? extends Step> stepType() {
            return Step.Swap.class;
        }
    }

    /** {@code A[index] ← value} (a shift). */
    record Write(int index, int value) implements PlayerAction {
        @Override
        public boolean matches(Step step) {
            return step instanceof Step.Write s && s.index() == index && s.newValue() == value;
        }

        @Override
        public Class<? extends Step> stepType() {
            return Step.Write.class;
        }
    }

    /** Lifting the key: {@code register ← A[fromIndex]}. */
    record Load(int register, int fromIndex) implements PlayerAction {
        @Override
        public boolean matches(Step step) {
            return step instanceof Step.Load s && s.register() == register && s.fromIndex() == fromIndex;
        }

        @Override
        public Class<? extends Step> stepType() {
            return Step.Load.class;
        }
    }

    /** Setting the key down: {@code A[index] ← register}. */
    record Store(int index, int register) implements PlayerAction {
        @Override
        public boolean matches(Step step) {
            return step instanceof Step.Store s && s.index() == index && s.register() == register;
        }

        @Override
        public Class<? extends Step> stepType() {
            return Step.Store.class;
        }
    }

    /** Lifting the key from an auxiliary array or a bucket: {@code register ← array[fromIndex]}. */
    record LoadAt(int register, String array, int fromIndex) implements PlayerAction {
        public LoadAt {
            Objects.requireNonNull(array, "array");
        }

        @Override
        public boolean matches(Step step) {
            return step instanceof Step.LoadAt s && s.register() == register && s.array().equals(array)
                    && s.fromIndex() == fromIndex;
        }

        @Override
        public Class<? extends Step> stepType() {
            return Step.LoadAt.class;
        }
    }

    /** Setting the key down into an auxiliary array or a bucket: {@code array[index] ← register}. */
    record StoreAt(String array, int index, int register) implements PlayerAction {
        public StoreAt {
            Objects.requireNonNull(array, "array");
        }

        @Override
        public boolean matches(Step step) {
            return step instanceof Step.StoreAt s && s.array().equals(array) && s.index() == index
                    && s.register() == register;
        }

        @Override
        public Class<? extends Step> stepType() {
            return Step.StoreAt.class;
        }
    }

    /** {@code array[index] ← value} (zeroing, cumulative or decrement write). */
    record WriteAt(String array, int index, int value) implements PlayerAction {
        public WriteAt {
            Objects.requireNonNull(array, "array");
        }

        @Override
        public boolean matches(Step step) {
            return step instanceof Step.WriteAt s && s.array().equals(array) && s.index() == index
                    && s.newValue() == value;
        }

        @Override
        public Class<? extends Step> stepType() {
            return Step.WriteAt.class;
        }
    }

    /** {@code to[toIndex] ← from[fromIndex]} between two arrays. */
    record Copy(String from, int fromIndex, String to, int toIndex) implements PlayerAction {
        public Copy {
            Objects.requireNonNull(from, "from");
            Objects.requireNonNull(to, "to");
        }

        @Override
        public boolean matches(Step step) {
            return step instanceof Step.Copy s && s.from().equals(from) && s.i() == fromIndex
                    && s.to().equals(to) && s.j() == toIndex;
        }

        @Override
        public Class<? extends Step> stepType() {
            return Step.Copy.class;
        }
    }

    /** Counter increment {@code array[index] ← array[index] + 1}. */
    record Count(String array, int index) implements PlayerAction {
        public Count {
            Objects.requireNonNull(array, "array");
        }

        @Override
        public boolean matches(Step step) {
            return step instanceof Step.Count s && s.array().equals(array) && s.k() == index;
        }

        @Override
        public Class<? extends Step> stepType() {
            return Step.Count.class;
        }
    }

    /** Dropping {@code A[fromIndex]} into {@code bucket}. */
    record BucketAppend(int bucket, int fromIndex) implements PlayerAction {
        @Override
        public boolean matches(Step step) {
            return step instanceof Step.BucketAppend s && s.bucket() == bucket && s.fromIndex() == fromIndex;
        }

        @Override
        public Class<? extends Step> stepType() {
            return Step.BucketAppend.class;
        }
    }

    /** The step types an EXECUTE level can ask the player to perform (everything else auto-plays). */
    static Set<Class<? extends Step>> executableSteps() {
        return Set.of(Step.Swap.class, Step.Write.class, Step.Load.class, Step.Store.class,
                Step.LoadAt.class, Step.StoreAt.class, Step.WriteAt.class, Step.Copy.class, Step.Count.class,
                Step.BucketAppend.class);
    }

    /**
     * The action performing {@code step}; throws {@link IllegalArgumentException} for steps the
     * player never performs (comparisons, reads, marks, narration, call frames, pivot picks and the
     * structural or bookkeeping writes, which auto-play).
     */
    static PlayerAction from(Step step) {
        Objects.requireNonNull(step, "step");
        if (step instanceof Step.Swap s) {
            return new Swap(s.i(), s.j());
        }
        if (step instanceof Step.Write s) {
            return new Write(s.index(), s.newValue());
        }
        if (step instanceof Step.Load s) {
            return new Load(s.register(), s.fromIndex());
        }
        if (step instanceof Step.Store s) {
            return new Store(s.index(), s.register());
        }
        if (step instanceof Step.LoadAt s) {
            return new LoadAt(s.register(), s.array(), s.fromIndex());
        }
        if (step instanceof Step.StoreAt s) {
            return new StoreAt(s.array(), s.index(), s.register());
        }
        if (step instanceof Step.WriteAt s) {
            return new WriteAt(s.array(), s.index(), s.newValue());
        }
        if (step instanceof Step.Copy s) {
            return new Copy(s.from(), s.i(), s.to(), s.j());
        }
        if (step instanceof Step.Count s) {
            return new Count(s.array(), s.k());
        }
        if (step instanceof Step.BucketAppend s) {
            return new BucketAppend(s.bucket(), s.fromIndex());
        }
        throw new IllegalArgumentException("Not a player step: " + step);
    }
}
