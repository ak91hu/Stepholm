package codeworld.gdx.level;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.algo.trace.Step;
import org.junit.jupiter.api.Test;

/** The step focus points at the touched lane cell, counter or bucket (spec S2-07). */
class StepFocusTest {

    @Test
    void auxReadsWritesLoadsStoresFocusTheCell() {
        assertThat(StepFocus.of(new Step.ReadAt("L", 2, 7)))
                .isEqualTo(new StepFocus.Focus(new StepFocus.Aux("L", 2), -1));
        assertThat(StepFocus.of(new Step.WriteAt("B", 0, 1, 5)))
                .isEqualTo(new StepFocus.Focus(new StepFocus.Aux("B", 0), -1));
        assertThat(StepFocus.of(new Step.LoadAt(0, "R", 3, 9)))
                .isEqualTo(new StepFocus.Focus(new StepFocus.Aux("R", 3), -1));
        assertThat(StepFocus.of(new Step.StoreAt("C", 4, 0, 1, 2)))
                .isEqualTo(new StepFocus.Focus(new StepFocus.Aux("C", 4), -1));
        assertThat(StepFocus.of(new Step.CompareValueAt("L", 1, 0, 5, 1)))
                .isEqualTo(new StepFocus.Focus(new StepFocus.Aux("L", 1), -1));
    }

    @Test
    void mergeCopyFocusesTheLaneCell() {
        assertThat(StepFocus.of(new Step.Copy("L", 2, "A", 5, 7)))
                .isEqualTo(new StepFocus.Focus(new StepFocus.Aux("L", 2), -1));
        assertThat(StepFocus.of(new Step.Copy("A", 5, "B", 0, 7)))
                .isEqualTo(new StepFocus.Focus(new StepFocus.Aux("B", 0), -1));
    }

    @Test
    void countAndBucketAppendFocus() {
        assertThat(StepFocus.of(new Step.Count("C", 3, 1, 2)))
                .isEqualTo(new StepFocus.Focus(new StepFocus.Aux("C", 3), -1));
        assertThat(StepFocus.of(new Step.BucketAppend(4, 72, 2)))
                .isEqualTo(new StepFocus.Focus(null, 4));
    }

    @Test
    void swapsAndNullFocusNothing() {
        assertThat(StepFocus.of(new Step.Swap(1, 4))).isEqualTo(StepFocus.none());
        assertThat(StepFocus.of(null)).isEqualTo(StepFocus.none());
    }
}
