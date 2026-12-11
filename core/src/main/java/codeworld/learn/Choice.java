package codeworld.learn;

import codeworld.algo.trace.Step;

/**
 * One option of a generated question: the step it proposes and, for a decoy, the buggy model it
 * comes from ({@code misconceptionId} is null for the correct option).
 */
public record Choice(Step step, String misconceptionId) {

    public boolean correct() {
        return misconceptionId == null;
    }
}
