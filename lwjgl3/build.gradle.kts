plugins {
    application
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(libs.versions.java.get().toInt()))
    }
}

dependencies {
    implementation(project(":gdx"))
    implementation(libs.gdx.backend.lwjgl3)
    runtimeOnly(variantOf(libs.gdx.platform) { classifier("natives-desktop") })
}

val lwjglVersion = libs.versions.lwjgl3.get()

configurations.configureEach {
    resolutionStrategy.eachDependency {
        if (requested.group == "org.lwjgl") {
            useVersion(lwjglVersion)
            because("Java 25+ requires LWJGL 3.4.x")
        }
    }
}

sourceSets {
    main {
        resources.srcDir(rootDir.resolve("assets"))
    }
}

application {
    mainClass.set("codeworld.lwjgl3.DesktopLauncher")
    applicationName = "codeworld"
    applicationDefaultJvmArgs = listOf(
        "--enable-native-access=ALL-UNNAMED",
        "--sun-misc-unsafe-memory-access=allow"
    )
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(libs.versions.java.get().toInt())
}

val isMac = System.getProperty("os.name").lowercase().contains("mac")

tasks.named<JavaExec>("run") {
    workingDir = rootDir.resolve("assets")
    systemProperty("codeworld.root", rootDir.absolutePath)
    if (isMac) {
        jvmArgs("-XstartOnFirstThread")
    }
}
