package codeworld.algo.set;

/**
 * Representation-independent contract of the CLRS chapter 10 dynamic-set operations
 * (Dinamikus halmazok; spec 2 and 12/T13): every later structure (T14–T22) implements this
 * card set, so teaching and judging never depend on how the set is stored.
 *
 * <p>A set holds distinct whole-number keys. The operations split into queries (never change
 * the set: {@link #search}, {@link #minimum}, {@link #maximum}, {@link #predecessor},
 * {@link #successor}) and modifiers (change the set by at most the named key: {@link #insert},
 * {@link #delete}). Absence is an ordinary case, never an exception: an empty set and a
 * missing key are reported by {@code null} (NIL on the operation cards) or {@code false}
 * (spec 12, T13 mandatory cases).
 */
public interface DynamicSet {

    /** Procedure name of the search operation. */
    String SEARCH = "SEARCH";
    /** Procedure name of the insert operation. */
    String INSERT = "INSERT";
    /** Procedure name of the delete operation. */
    String DELETE = "DELETE";
    /** Procedure name of the minimum operation. */
    String MINIMUM = "MINIMUM";
    /** Procedure name of the maximum operation. */
    String MAXIMUM = "MAXIMUM";
    /** Procedure name of the predecessor operation. */
    String PREDECESSOR = "PREDECESSOR";
    /** Procedure name of the successor operation. */
    String SUCCESSOR = "SUCCESSOR";

    /**
     * Query ({@code KERES(S, k)}): the key itself when present, {@code null} (NIL) otherwise.
     */
    Integer search(int key);

    /**
     * Modifier ({@code BESZÚR(S, k)}): adds a missing key; true when the set changed,
     * false when the key was already present (then nothing happens).
     */
    boolean insert(int key);

    /**
     * Modifier ({@code TÖRÖL(S, k)}): removes a present key; true when the set changed,
     * false when the key was absent (then nothing happens).
     */
    boolean delete(int key);

    /**
     * Query ({@code MINIMUM(S)}): the smallest key, {@code null} (NIL) on the empty set.
     */
    Integer minimum();

    /**
     * Query ({@code MAXIMUM(S)}): the largest key, {@code null} (NIL) on the empty set.
     */
    Integer maximum();

    /**
     * Query ({@code MEGELŐZŐ(S, k)}): the greatest key below {@code key},
     * {@code null} (NIL) when no key is smaller (also on the empty set).
     */
    Integer predecessor(int key);

    /**
     * Query ({@code RÁKÖVETKEZŐ(S, k)}): the smallest key above {@code key},
     * {@code null} (NIL) when no key is larger (also on the empty set).
     */
    Integer successor(int key);

    /** Number of keys currently in the set. */
    int size();
}
