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

// JS + Wasm GC builds (spec 4.6): ./gradlew :web:build or :web:webDist -> web/build/dist/webapp
// (one index.html at the root, js/ and wasm/ backend payloads beneath it).
gdxTeaVM {
    assets(rootDir.resolve("assets"))
    js("release") {
        mainClass.set("codeworld.web.WebLauncher")
        htmlTitle.set("Stepholm")
        // Own loader (web/src/main/webapp/index.html), installed by webDist.
        generateIndexHtml.set(false)
        copyLoadingAsset.set(false)
        // Minified names: the script is about a third of the readable build (decision 0035).
        obfuscated.set(true)
    }
    wasm("release") {
        mainClass.set("codeworld.web.WebLauncher")
        htmlTitle.set("Stepholm")
        // Own loader (web/src/main/webapp/index.html), installed by webDist.
        generateIndexHtml.set(false)
        copyLoadingAsset.set(false)
        obfuscated.set(false)
    }
}

val jsBuildTask = "gdx_teavm_web_js_release_build"
val wasmBuildTask = "gdx_teavm_web_wasm_release_build"
val jsWebappDir = layout.buildDirectory.dir("dist/js/release/webapp")
val wasmWebappDir = layout.buildDirectory.dir("dist/wasm/release/webapp")
val webappDir = layout.buildDirectory.dir("dist/webapp")

val webDist = tasks.register("webDist") {
    group = "build"
    description = "JavaScript + Wasm GC web builds with the Stepholm loader and PWA manifest (web/build/dist/webapp)."
    // The action below reads script-level providers; those do not survive a configuration-cache
    // round-trip (this$0 == null on reuse), so the task opts out. Nothing is lost: the task
    // is never up-to-date by design.
    notCompatibleWithConfigurationCache("reads build script state in doLast")
    dependsOn(jsBuildTask, wasmBuildTask)
    val shell = layout.projectDirectory.dir("src/main/webapp")
    val out = webappDir
    inputs.dir(shell)
    outputs.upToDateWhen { false }
    doLast {
        val jsDir = jsWebappDir.get().asFile
        val wasmDir = wasmWebappDir.get().asFile
        val jsApp = jsDir.resolve("app.js")
        val wasmApp = wasmDir.resolve("app.wasm")
        val wasmRuntime = wasmDir.resolve("app.wasm-runtime.js")
        for (file in listOf(jsApp, wasmApp, wasmRuntime)) {
            check(file.isFile) { "TeaVM output missing: $file" }
        }
        // Both backends are compiled from identical asset inputs and resolve page-relative
        // URLs (assets/, scripts/) against the page directory, so the served tree shares
        // a single copy. Fail loudly if the two outputs ever diverge.
        val sharedRoots = listOf("assets", "scripts")
        for (root in sharedRoots) {
            val jsEntries = jsDir.resolve(root).walkTopDown().filter { it.isFile }
                .map { it.relativeTo(jsDir).path }.toSortedSet()
            val wasmEntries = wasmDir.resolve(root).walkTopDown().filter { it.isFile }
                .map { it.relativeTo(wasmDir).path }.toSortedSet()
            check(jsEntries.isNotEmpty()) { "JS output has no $root/: $jsDir" }
            check(jsEntries == wasmEntries) {
                "JS and Wasm $root/ trees differ: " +
                    "only in JS=${(jsEntries - wasmEntries).take(10)}, " +
                    "only in Wasm=${(wasmEntries - jsEntries).take(10)}"
            }
        }
        val digest = MessageDigest.getInstance("SHA-256")
        for (file in listOf(jsApp, wasmApp, wasmRuntime)) {
            digest.update(file.readBytes())
        }
        val buildHash = digest.digest().take(4).joinToString("") { "%02x".format(it) }
        val dir = out.get().asFile
        dir.deleteRecursively()
        dir.mkdirs()
        // Backend payloads (only the entry binaries; the shared trees go to the root).
        for (file in listOf(jsApp to "js/app.js", wasmApp to "wasm/app.wasm", wasmRuntime to "wasm/app.wasm-runtime.js")) {
            val target = dir.resolve(file.second)
            target.parentFile.mkdirs()
            file.first.copyTo(target)
        }
        for (root in sharedRoots) {
            jsDir.resolve(root).copyRecursively(dir.resolve(root))
        }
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
        val sizes = listOf(jsApp, wasmApp, wasmRuntime).associate { file ->
            file to "%.1f MB".format(file.length() / 1048576.0)
        }
        println("  js/app.js: ${sizes[jsApp]}, " +
            "wasm/app.wasm: ${sizes[wasmApp]}, " +
            "wasm/app.wasm-runtime.js: ${sizes[wasmRuntime]}")
    }
}

tasks.named("assemble") {
    dependsOn(webDist)
}
