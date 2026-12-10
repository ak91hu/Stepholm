package codeworld.curriculum;

import java.util.List;

/**
 * Machine-checkable proof of a coverage claim.
 *
 * @param algorithmClass fully qualified class name of the algorithm (empty if none yet)
 * @param testClasses fully qualified test class names whose JUnit XML must be green
 * @param levelIds level identifiers that must exist in the level catalog
 */
public record Evidence(String algorithmClass, List<String> testClasses, List<String> levelIds) {

    public Evidence {
        algorithmClass = algorithmClass == null ? "" : algorithmClass;
        testClasses = List.copyOf(testClasses);
        levelIds = List.copyOf(levelIds);
    }

    /** Evidence with nothing in it. */
    public static Evidence none() {
        return new Evidence("", List.of(), List.of());
    }
}
