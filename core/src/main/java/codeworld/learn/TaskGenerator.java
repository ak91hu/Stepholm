package codeworld.learn;

import java.util.Set;

/** Deterministic task source of one topic (spec 4.7). */
public interface TaskGenerator {

    String topic();

    /** The interpretation of a seed is bound to this version. */
    int version();

    Task generate(long seed, Difficulty d, Set<CaseId> mustCover);
}
