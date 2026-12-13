package codeworld.learn;

import codeworld.algo.trace.Trace;

/** A runnable wrong variant of an algorithm; its steps are the decoys of generated questions. */
public interface BuggyModel {

    String misconceptionId();

    String topic();

    Trace run(Object input);

    /** i18n key of the explanation shown when the player picks this model's step. */
    default String explanationKey() {
        return "buggy." + misconceptionId() + ".explain";
    }

    /** i18n key of the short name shown with the explanation. */
    default String titleKey() {
        return "buggy." + misconceptionId() + ".title";
    }
}
