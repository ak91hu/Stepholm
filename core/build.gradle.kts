plugins {
    `java-library`
    jacoco
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(libs.versions.java.get().toInt()))
    }
}

dependencies {
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.assertj.core)
    testImplementation(libs.archunit)
    // Independent decoder for the QR code of the save code (tests only).
    testImplementation(libs.zxing.core)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(libs.versions.javaRelease.get().toInt())
    options.compilerArgs.addAll(listOf("-Xlint:all,-serial,-processing", "-Werror"))
}

jacoco {
    toolVersion = libs.versions.jacoco.get()
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("failed", "skipped")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
    finalizedBy(tasks.jacocoTestReport)
}

tasks.jacocoTestReport {
    dependsOn(tasks.test)
    reports {
        xml.required.set(true)
        html.required.set(true)
    }
}

tasks.jacocoTestCoverageVerification {
    dependsOn(tasks.test)
    violationRules {
        rule {
            limit {
                counter = "LINE"
                minimum = "0.90".toBigDecimal()
            }
            limit {
                counter = "BRANCH"
                minimum = "0.80".toBigDecimal()
            }
        }
    }
}

val i18nPython = listOf(".venv-i18n/Scripts/python.exe", ".venv-i18n/bin/python")
    .map { rootDir.resolve(it) }.firstOrNull { it.exists() } ?: rootDir.resolve(".venv-i18n/Scripts/python.exe")
tasks.register<JavaExec>("puzzleGate") {
    group = "verification"
    description = "Puzzle Workshop gate (spec 3.12, 5.9): 10 000 seeds per task, reference == independent, naive >= 10^9 and >= 50x efficient, input <= 64 kB."
    dependsOn(tasks.named("classes"))
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("codeworld.puzzle.PuzzleGate")
}

val spellcheckReport = layout.buildDirectory.file("reports/spellcheck.txt")

val spellcheck = tasks.register<Exec>("spellcheck") {
    group = "verification"
    description = "Hunspell hu_HU + en_GB with the project word lists over the i18n texts: 0 unknown words (tools/i18n/spellcheck.py)."
    val script = rootDir.resolve("tools/i18n/spellcheck.py")
    inputs.files(fileTree("src/main/resources/i18n") { include("messages_*.properties", "misconceptions_*.json", "quiz_*.json") })
    inputs.files(script, rootDir.resolve("tools/i18n/project_hu.dic"), rootDir.resolve("tools/i18n/project_en.dic"))
    outputs.file(spellcheckReport)
    executable = i18nPython.absolutePath
    args("-I", script.absolutePath)
    val report = spellcheckReport
    val python = i18nPython
    doFirst {
        if (!python.exists()) {
            throw GradleException("Missing $python: python -m venv .venv-i18n && .venv-i18n/Scripts/python -m pip install spylls")
        }
    }
    doLast {
        report.get().asFile.writeText("SPELLCHECK PASSED\n")
    }
}

tasks.check {
    dependsOn(tasks.jacocoTestCoverageVerification)
    dependsOn(spellcheck)
    dependsOn("puzzleGate")
}

val sprintNumber = providers.gradleProperty("sprint").orElse("1")
val skipVisual = providers.gradleProperty("skipVisual").orElse("false")
val repoRoot = rootDir.absolutePath

tasks.register<JavaExec>("curriculumGate") {
    group = "verification"
    description = "Fails unless the curriculum topics planned for the sprint reach their required status."
    dependsOn(tasks.check)
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("codeworld.gate.CurriculumGate")
    args(sprintNumber.get(), repoRoot, skipVisual.get())
}

tasks.register<JavaExec>("generateSfx") {
    group = "build"
    description = "Synthesizes all sound effects of SfxCatalog into assets/sfx/*.wav"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("codeworld.audio.GenerateSfx")
    args(rootDir.resolve("assets/sfx").absolutePath)
}
