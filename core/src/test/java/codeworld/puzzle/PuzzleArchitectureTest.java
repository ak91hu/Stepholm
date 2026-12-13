package codeworld.puzzle;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Package rule of spec 4.5 for the workshop: the puzzle framework stays independent. */
class PuzzleArchitectureTest {

    private static JavaClasses classes;

    @BeforeAll
    static void load() {
        classes = new ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("codeworld");
    }

    @Test
    void puzzleDoesNotDependOnTheGameOrContent() {
        noClasses().that().resideInAPackage("codeworld.puzzle..")
                .should().dependOnClassesThat().resideInAnyPackage("codeworld.game..",
                        "codeworld.content..", "codeworld.curriculum..", "codeworld.learn..",
                        "codeworld.algo..", "codeworld.gate..", "codeworld.audio..", "codeworld.i18n..")
                .check(classes);
    }
}
