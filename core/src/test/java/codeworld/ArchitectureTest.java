package codeworld;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Package rules of spec 4.5. */
class ArchitectureTest {

    private static JavaClasses classes;

    @BeforeAll
    static void load() {
        classes = new ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("codeworld");
    }

    @Test
    void algoIsIndependentOfTheGame() {
        noClasses().that().resideInAPackage("codeworld.algo..")
                .should().dependOnClassesThat().resideInAnyPackage("codeworld.game..", "codeworld.content..",
                        "codeworld.gate..", "codeworld.curriculum..")
                .check(classes);
    }

    @Test
    void gameDoesNotDependOnContent() {
        noClasses().that().resideInAPackage("codeworld.game..")
                .should().dependOnClassesThat().resideInAPackage("codeworld.content..")
                .check(classes);
    }

    @Test
    void growthDependsOnlyOnAlgo() {
        noClasses().that().resideInAPackage("codeworld.growth..")
                .should().dependOnClassesThat().resideInAnyPackage("codeworld.game..", "codeworld.content..",
                        "codeworld.gate..", "codeworld.curriculum..", "codeworld.learn..")
                .check(classes);
    }

    @Test
    void noPackageCycles() {
        slices().matching("codeworld.(*)..").should().beFreeOfCycles().check(classes);
    }

    @Test
    void noPublicStaticMutableFields() {
        fields().that().areDeclaredInClassesThat().resideInAPackage("codeworld..")
                .and().arePublic().and().areStatic()
                .should().haveModifier(JavaModifier.FINAL)
                .check(classes);
    }

    @Test
    void noLibGdxInCore() {
        noClasses().that().resideInAPackage("codeworld..")
                .should().dependOnClassesThat().resideInAPackage("com.badlogic..")
                .check(classes);
    }
}
