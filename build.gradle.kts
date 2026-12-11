val sprintNumber = providers.gradleProperty("sprint").orElse("?")

// Tiltott kifejezések kapuja (spec 13.5): a forrásfán, az asseteken és a kész csomagokon.
// A lista csak SHA-256 hash-eket tartalmaz (config/forbidden-terms.sha256).
// A Gradle-t futtató JDK (≥ 17) indítja a forrásfájlt; toolchain nem kell hozzá.
val javaExe = File(System.getProperty("java.home"), "bin/java").absolutePath

tasks.register<Exec>("forbiddenTermsSelfTest") {
    group = "verification"
    description = "A tiltott-kifejezés detektor öntesztje (kanári szóval)."
    executable = javaExe
    args("-Dfile.encoding=UTF-8", "tools/ci/ForbiddenTerms.java", "--self-test")
}

tasks.register<Exec>("forbiddenTerms") {
    group = "verification"
    description = "Tiltott kifejezések: UI-szöveg, metaadat, store-leírás, fájlnevek, kész csomagok."
    dependsOn("forbiddenTermsSelfTest")
    executable = javaExe
    // A teljes repó (a gépenkénti és köztes mappák, pl. .git, .gradle, build/, .venv*, kihagyva),
    // valamint a kész csomagok a build/ alól.
    args("-Dfile.encoding=UTF-8", "tools/ci/ForbiddenTerms.java", "config/forbidden-terms.sha256",
        ".", "web/build/dist", "android/build/outputs")
}

tasks.register<Exec>("forbiddenBrands") {
    group = "verification"
    description = "Márkanév-kapu: más feladatoldal neve nem szerepelhet az alkalmazásban (forrás, asset, áruház, csomag)."
    dependsOn("forbiddenTermsSelfTest")
    executable = javaExe
    args("-Dfile.encoding=UTF-8", "tools/ci/ForbiddenTerms.java", "config/forbidden-brands.sha256",
        "core/src", "gdx/src", "web/src", "android/src", "lwjgl3/src", "assets", "store",
        "web/build/dist", "android/build/outputs")
}

tasks.register("check") {
    group = "verification"
    description = "Gyökérszintű ellenőrzés: tiltott kifejezések (a modulok check-je külön fut)."
    dependsOn("forbiddenTerms", "forbiddenBrands")
}

// Platform builds (S1-13, S1-14): the web JS build always; Android unless -PskipAndroid=true.
val skipAndroid = providers.gradleProperty("skipAndroid").map(String::toBoolean).orElse(false).get()
val androidIncluded = findProject(":android") != null
val platformTasks = buildList {
    add(":web:webDist")
    if (!skipAndroid && androidIncluded) {
        add(":android:bundleRelease")
        add(":android:checkNativeAlignment")
    }
}

// The package scans must see the finished web dist and AAB.
listOf("forbiddenTerms", "forbiddenBrands").forEach { name ->
    tasks.named(name) { mustRunAfter(platformTasks) }
}

tasks.register("sprintGate") {
    group = "verification"
    description = "Sprint quality gate. Usage: ./gradlew sprintGate -Psprint=N [-PskipVisual=true] [-PskipAndroid=true]"
    dependsOn(":core:curriculumGate", ":gdx:check", ":lwjgl3:check", "forbiddenTerms", "forbiddenBrands")
    dependsOn(platformTasks)
    val androidMissing = !skipAndroid && !androidIncluded
    // a task-local provider: the doLast lambda must not capture the build script object (configuration cache)
    val sprint = sprintNumber
    doFirst {
        if (androidMissing) {
            throw GradleException("Android SDK (platform 36) not found, the android module is not in the build. " +
                "Install the SDK (ANDROID_HOME or local.properties sdk.dir) or run with -PskipAndroid=true.")
        }
    }
    doLast {
        println("SPRINT GATE PASSED: S" + sprint.get())
    }
}
