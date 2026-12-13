import javax.inject.Inject

plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "codeworld.android"
    compileSdk = libs.versions.androidCompileSdk.get().toInt()

    defaultConfig {
        applicationId = "codeworld.android"
        minSdk = libs.versions.androidMinSdk.get().toInt()
        targetSdk = libs.versions.androidTargetSdk.get().toInt()
        versionCode = 1
        versionName = "0.1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    // The browser's MP3 recordings are never played on Android (spec 8A.6).
    androidResources {
        ignoreAssetsPatterns += "<dir>web"
    }

    packaging {
        jniLibs {
            // Uncompressed, page-aligned natives (required for 16 KB page size devices).
            useLegacyPackaging = false
        }
    }
}

// libGDX natives from the gdx-platform natives artefacts (spec 4.6): ABI -> classifier.
val nativeAbis = listOf("arm64-v8a", "armeabi-v7a", "x86_64")
val natives = configurations.register("natives") {
    isCanBeConsumed = false
    isCanBeResolved = true
}

dependencies {
    implementation(project(":gdx"))
    implementation(libs.gdx.backend.android)
    nativeAbis.forEach { abi ->
        addProvider(natives.name, variantOf(libs.gdx.platform) { classifier("natives-$abi") })
    }
}

/** Unpacks the libGDX native jars into jniLibs layout: <out>/<abi>/lib*.so. */
abstract class CopyAndroidNatives : DefaultTask() {
    @get:InputFiles
    abstract val nativeJars: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @get:Inject
    abstract val archives: ArchiveOperations

    @get:Inject
    abstract val fs: FileSystemOperations

    @TaskAction
    fun copy() {
        fs.delete { delete(outputDir) }
        for (jar in nativeJars.files) {
            val abi = jar.name.substringAfter("natives-").substringBefore(".jar")
            fs.copy {
                from(archives.zipTree(jar)) { include("*.so") }
                into(outputDir.dir(abi))
            }
        }
    }
}

val copyAndroidNatives = tasks.register<CopyAndroidNatives>("copyAndroidNatives") {
    nativeJars.from(natives)
    outputDir.set(layout.buildDirectory.dir("generated/gdxNatives"))
}

androidComponents {
    onVariants { variant ->
        variant.sources.jniLibs?.addGeneratedSourceDirectory(copyAndroidNatives, CopyAndroidNatives::outputDir)
        variant.sources.assets?.addStaticSourceDirectory(rootDir.resolve("assets").absolutePath)
    }
}

// 16 KB page size check (S1-14): every arm64-v8a and x86_64 .so of the release AAB, every LOAD segment.
val javaExe = File(System.getProperty("java.home"), "bin/java").absolutePath
val releaseBundle = layout.buildDirectory.file("outputs/bundle/release/android-release.aab")

tasks.register<Exec>("checkNativeAlignment") {
    group = "verification"
    description = "Fails unless every arm64-v8a / x86_64 native library of the release AAB has p_align >= 0x4000."
    dependsOn("bundleRelease")
    inputs.file(releaseBundle)
    workingDir = rootDir
    executable = javaExe
    args("-Dfile.encoding=UTF-8", "tools/ci/NativeAlignment.java", releaseBundle.get().asFile.absolutePath)
}
