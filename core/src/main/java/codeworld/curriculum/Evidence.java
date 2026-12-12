package codeworld.curriculum;

import java.util.List;

/**
 * Machine-checkable proof of a coverage claim.
 *
 * @param algorithmClass fully qualified class name of the algorithm (empty if none yet)
 * @param testClasses fully qualified test class names whose JUnit XML must be green
 * @param levelIds level identifiers that must exist in the level catalog
 * @param generatorClass fully qualified class name of the endless generator (empty if none yet)
 * @param generatorTestClass test class of the generator (its JUnit XML must be green, empty if none)
 * @param executeLevelIds EXECUTE-mode level identifiers of the topic; empty is the "no executable
 *     algorithm" mark (T01/T02, decision 0008/7): the gate then requires the catalog to have no
 *     EXECUTE level for the topic either
 */
public record Evidence(String algorithmClass, List<String> testClasses, List<String> levelIds,
        String generatorClass, String generatorTestClass, List<String> executeLevelIds) {

    public Evidence {
        algorithmClass = algorithmClass == null ? "" : algorithmClass;
        testClasses = List.copyOf(testClasses);
        levelIds = List.copyOf(levelIds);
        generatorClass = generatorClass == null ? "" : generatorClass;
        generatorTestClass = generatorTestClass == null ? "" : generatorTestClass;
        executeLevelIds = List.copyOf(executeLevelIds);
    }

    /** Evidence with nothing in it. */
    public static Evidence none() {
        return new Evidence("", List.of(), List.of(), "", "", List.of());
    }
}
