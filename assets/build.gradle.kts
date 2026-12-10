// Asset-ellenőrzések (spec 8A.1, 13): a hang-eredetnyilvántartás a kiadási fájlokkal egyezik.
// Az assets/ mappát a platformok csomagolják, ezért a build-kimenet a gyökér build/ alá kerül.
plugins {
    base
}

layout.buildDirectory.set(rootProject.layout.buildDirectory.dir("assets-project"))

val javaExe = File(System.getProperty("java.home"), "bin/java").absolutePath

val audioProvenanceSelfTest = tasks.register<Exec>("audioProvenanceSelfTest") {
    group = "verification"
    description = "Az eredetnyilvántartás-ellenőrző öntesztje (hiányzó tétel, eltérő hash, hiányzó fájl)."
    workingDir = rootDir
    executable = javaExe
    args("-Dfile.encoding=UTF-8", "tools/ci/AudioProvenance.java", "--self-test")
    inputs.file(rootDir.resolve("tools/ci/AudioProvenance.java"))
    outputs.upToDateWhen { false }
}

val audioProvenance = tasks.register<Exec>("audioProvenance") {
    group = "verification"
    description = "assets/audio/provenance.json: a várt tételek (tools/audio/release_ids.txt) mind nyilvántartva, Android + web fájllal, SHA-256 egyezik."
    dependsOn(audioProvenanceSelfTest)
    workingDir = rootDir
    executable = javaExe
    args("-Dfile.encoding=UTF-8", "tools/ci/AudioProvenance.java", projectDir.absolutePath,
        rootDir.resolve("tools/audio/release_ids.txt").absolutePath)
    outputs.upToDateWhen { false }
}

tasks.named("check") {
    dependsOn(audioProvenance)
}
