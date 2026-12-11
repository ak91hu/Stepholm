package codeworld.learn;

/** Decision types and their difficulty offset b_típus (spec 3.5). */
public enum DecisionType {
    COMPARE_SHIFT_SWAP(0.0),
    INDEX_ADDRESS(0.3),
    TABLE_CELL(0.4),
    MODULAR_STEP(0.5),
    CASE_IDENTIFICATION(0.6);

    private final double offset;

    DecisionType(double offset) {
        this.offset = offset;
    }

    public double offset() {
        return offset;
    }
}
