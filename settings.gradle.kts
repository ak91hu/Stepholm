pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        google()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenCentral()
        google()
    }
}

rootProject.name = "codeworld"

include("core", "gdx", "lwjgl3", "web")
// Asset-ellenőrzések (S1-18: :assets:audioProvenance); az assets/ mappa maga a projektkönyvtár.
include("assets")

// Az android modul csak akkor kerül a buildbe, ha az Android SDK (platform 36) elérhető:
// ANDROID_HOME / ANDROID_SDK_ROOT vagy a local.properties sdk.dir bejegyzése (S1-14).
val localProperties = java.util.Properties().apply {
    val f = file("local.properties")
    if (f.isFile) {
        f.reader(Charsets.UTF_8).use { load(it) }
    }
}
val androidSdkDir = listOfNotNull(
    localProperties.getProperty("sdk.dir"),
    providers.environmentVariable("ANDROID_HOME").orNull,
    providers.environmentVariable("ANDROID_SDK_ROOT").orNull
).map(::File).firstOrNull { it.isDirectory }
val androidPlatform = "android-" + file("gradle/libs.versions.toml").readLines()
    .first { it.startsWith("androidCompileSdk") }.substringAfter('"').substringBefore('"')

if (androidSdkDir != null && androidSdkDir.resolve("platforms/$androidPlatform").isDirectory) {
    include("android")
} else {
    logger.warn(
        "WARNING: Android SDK with platforms/$androidPlatform not found (ANDROID_HOME, ANDROID_SDK_ROOT or " +
            "local.properties sdk.dir); the android module is skipped. Run the gate with -PskipAndroid=true."
    )
}
