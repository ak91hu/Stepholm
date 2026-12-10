import java.security.MessageDigest

plugins {
    alias(libs.plugins.gdx.teavm)
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(libs.versions.java.get().toInt()))
    }
}

dependencies {
    implementation(project(":gdx"))

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("failed", "skipped")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(libs.versions.javaRelease.get().toInt())
}

// JS build (spec 4.6): ./gradlew :web:build or :web:webDist -> web/build/dist/js/release/webapp
gdxTeaVM {
    assets(rootDir.resolve("assets"))
    js("release") {
        mainClass.set("codeworld.web.WebLauncher")
        htmlTitle.set("CodeWorld")
        // Own loader (web/src/main/webapp/index.html), installed by webDist.
        generateIndexHtml.set(false)
        copyLoadingAsset.set(false)
        obfuscated.set(false)
    }
}

val jsBuildTask = "gdx_teavm_web_js_release_build"
val webappDir = layout.buildDirectory.dir("dist/js/release/webapp")

val webDist = tasks.register("webDist") {
    group = "build"
    description = "JavaScript web build with the CodeWorld loader and PWA manifest (web/build/dist/js/release/webapp)."
    dependsOn(jsBuildTask)
    val shell = layout.projectDirectory.dir("src/main/webapp")
    val out = webappDir
    inputs.dir(shell)
    outputs.upToDateWhen { false }
    doLast {
        val dir = out.get().asFile
        val app = dir.resolve("app.js")
        check(app.isFile) { "TeaVM output missing: $app" }
        val digest = MessageDigest.getInstance("SHA-256").digest(app.readBytes())
        val buildHash = digest.take(4).joinToString("") { "%02x".format(it) }
        shell.asFile.walkTopDown().filter { it.isFile }.forEach { src ->
            val target = dir.resolve(src.relativeTo(shell.asFile).path)
            target.parentFile.mkdirs()
            if (src.extension in setOf("html", "webmanifest", "js", "svg")) {
                target.writeText(src.readText(Charsets.UTF_8).replace("@BUILD_HASH@", buildHash), Charsets.UTF_8)
            } else {
                src.copyTo(target, overwrite = true)
            }
        }
        println("Web build ($buildHash): $dir")
    }
}

tasks.named("assemble") {
    dependsOn(webDist)
}

tasks.matching { it.name == "gdx_teavm_web_js_release_run" }.configureEach {
    dependsOn(webDist)
}
