val sprintNumber = providers.gradleProperty("sprint").orElse("?")

// Tiltott kifejezések kapuja (spec 13.5): a forrásfán, az asseteken és a kész csomagokon.
// A lista csak SHA-256 hash-eket tartalmaz (config/forbidden-terms.sha256).
// A Gradle-t futtató JDK (≥ 17) indítja a forrásfájlt; toolchain nem kell hozzá.
val javaExe = File(System.getProperty("java.home"), "bin/java").absolutePath

tasks.register<Exec>("forbiddenTermsSelfTest") {
    group = "verification"
    description = "A tiltott-kifejezés detektor öntesztje (kanári szóval)."
    executable = javaExe
    args("tools/ci/ForbiddenTerms.java", "--self-test")
}

tasks.register<Exec>("forbiddenTerms") {
    group = "verification"
    description = "Tiltott kifejezések: UI-szöveg, metaadat, store-leírás, fájlnevek, kész csomagok."
    dependsOn("forbiddenTermsSelfTest")
    executable = javaExe
    args("tools/ci/ForbiddenTerms.java", "config/forbidden-terms.sha256",
        "core/src", "gdx/src", "web/src", "android/src", "lwjgl3/src", "assets", "store", "docs", "tools",
        "web/build/dist", "android/build/outputs")
}

tasks.register<Exec>("forbiddenBrands") {
    group = "verification"
    description = "Márkanév-kapu: más feladatoldal neve nem szerepelhet az alkalmazásban (forrás, asset, áruház, csomag)."
    dependsOn("forbiddenTermsSelfTest")
    executable = javaExe
    args("tools/ci/ForbiddenTerms.java", "config/forbidden-brands.sha256",
        "core/src", "gdx/src", "web/src", "android/src", "lwjgl3/src", "assets", "store",
        "web/build/dist", "android/build/outputs")
}

tasks.register("check") {
    group = "verification"
    description = "Gyökérszintű ellenőrzés: tiltott kifejezések (a modulok check-je külön fut)."
    dependsOn("forbiddenTerms", "forbiddenBrands")
}

tasks.register("sprintGate") {
    group = "verification"
    description = "Sprint quality gate. Usage: ./gradlew sprintGate -Psprint=N [-PskipVisual=true]"
    dependsOn(":core:curriculumGate", ":gdx:check", ":lwjgl3:check", "forbiddenTerms", "forbiddenBrands")
    doLast {
        println("SPRINT GATE PASSED: S" + sprintNumber.get())
    }
}
