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

tasks.check {
    dependsOn(tasks.jacocoTestCoverageVerification)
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
