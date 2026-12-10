package codeworld.algo.trace;

/** Visual state of a cell (spec 9.4 state language: shape + colour). */
public enum MarkKind {
    /** Under examination (◆, amber). */
    EXAMINED,
    /** Holds or receives the key (▲, blue). */
    KEY,
    /** In its final place (✓, green). */
    PLACED,
    /** Error (✕, red). */
    ERROR
}
