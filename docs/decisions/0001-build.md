# 0001 – Build: version check of the pinned dependencies (S1-01)

Date: 2026-12-09. Source of truth: `gradle/libs.versions.toml`, `gradle/wrapper/gradle-wrapper.properties`.

Method: for every pinned version the `<release>` element and the version list of the `maven-metadata.xml`
were read (Maven Central `https://repo1.maven.org/maven2/<group>/<artifact>/maven-metadata.xml`; Google Maven
`https://dl.google.com/dl/android/maven2/...` for AGP; Gradle Plugin Portal `https://plugins.gradle.org/m2/...`
for plugins; `https://services.gradle.org/versions/current` for Gradle). Rule (CLAUDE.md "Verziók", S1-01):
a newer stable patch (same major.minor) is applied; a minor/major jump, a milestone (`-M`), RC or alpha is only
recorded.

| Entry | Artifact checked | Pinned | Latest stable | Decision |
|---|---|---|---|---|
| `gdx` | `com.badlogicgames.gdx:gdx` | 1.14.2 | 1.14.2 | keep |
| `lwjgl3` | `org.lwjgl:lwjgl` | 3.4.3 | 3.4.3 | keep |
| `junit` | `org.junit:junit-bom` | 6.1.3 | 6.1.3 (`<release>` is 6.2.0-M1, a milestone) | keep |
| `assertj` | `org.assertj:assertj-core` | 3.27.7 | 3.27.7 (`<release>` is 4.0.0-M1, a milestone) | keep |
| `archunit` | `com.tngtech.archunit:archunit` | 1.5.1 | 1.5.1 | keep |
| `jacoco` | `org.jacoco:org.jacoco.agent` | 0.8.15 | **0.8.16** | **updated to 0.8.16** (patch) |
| `gdxTeaVM` | plugin marker `com.github.xpenatan.gdx-teavm` (Central and Plugin Portal), `backend-web` | 1.6.2 | 1.7.1 | keep; 1.7.x is a minor jump, recorded only (spec 6 pins 1.6.2 for TeaVM 0.15.0) |
| `agp` | `com.android.tools.build:gradle` (Google Maven) | 9.5.1 | **9.5.3** (9.6.0 only as alpha) | **updated to 9.5.3** (patch) |
| `androidCompileSdk` / `androidTargetSdk` / `androidMinSdk` | – (SDK platform levels, not Maven artifacts) | 36 / 36 / 26 | – | keep (spec 6) |
| `java` / `javaRelease` | – (toolchain 25 LTS via foojay, bytecode 17) | 25 / 17 | – | keep |
| foojay resolver (settings plugin) | `org.gradle.toolchains.foojay-resolver-convention` (Plugin Portal) | 1.0.0 | 1.0.0 | keep |
| Gradle wrapper | `services.gradle.org/versions/current` | 9.9.1 | 9.9.3 (released 2026-11-27) | keep 9.9.1 – see below |

## Gradle 9.9.3

A newer Gradle patch exists. It is not applied in Sprint 1, because the S1-01 acceptance criterion and spec
chapter 6 (version table, "Gradle (wrapper) 9.9.1") pin the wrapper explicitly to 9.9.1 (`./gradlew --version`
must print `Gradle 9.9.1`), and the gdx-teavm compatibility note of spec 6 (fallback 9.7.1) was verified
against 9.9.1 only. The spec governs over the CLAUDE.md patch rule here; the move to 9.9.3 is to be made with
`./gradlew wrapper --gradle-version 9.9.3` together with a spec update, in its own decision entry.

## Effect of the updates

- JaCoCo 0.8.16: `core` coverage verification (`jacocoTestCoverageVerification`) and reports; the thresholds
  (line ≥ 90 %, branch ≥ 80 %) are unchanged. Verified with `./gradlew :core:check`.
- AGP 9.5.3: android module only (S1-14); same major.minor, no DSL change.

## Wrapper regeneration (2026-12-10)

`./gradlew wrapper --gradle-version 9.9.1` was run (BUILD SUCCESSFUL). The bootstrap wrapper files were not the
9.9.1 originals; the task changed all four (`git diff --stat`):

| File | Change |
|---|---|
| `gradle/wrapper/gradle-wrapper.jar` | 43 764 → 49 154 bytes (the 9.9.1 wrapper jar) |
| `gradle/wrapper/gradle-wrapper.properties` | `retries=0`, `retryBackOffMs=500` added; `distributionUrl` unchanged (`gradle-9.9.1-bin.zip`) |
| `gradlew` | 9.9.1 POSIX template (empty `CLASSPATH` removed, `-jar` start, header text) |
| `gradlew.bat` | 9.9.1 Windows template (52 insertions, 34 deletions) |

`./gradlew --version` afterwards:

```
Gradle 9.9.1
Build time:    2026-11-10 16:22:15 UTC
Revision:      47a96e4ed1822d6aa7fa32bed4461208e69077a6
Kotlin:        2.4.21
Groovy:        4.0.33
Launcher JVM:  17.0.21.1 (Amazon.com Inc. 17.0.21.1+2-LTS)
OS:            Windows 11 10.0 amd64
```

## Story vs. spec: desktop window size

S1-01 (acceptance criterion 2) asks for a `DesktopLauncher` window of 1280 × 720. The spec defines the design
view as 1600 × 900:

- `docs/spec/spec.md:1055` – "A tervezési nézet 1600 × 900 (16:9)" (plate camera matches this view);
- `docs/spec/spec.md:1137` – UI sizes are in u of the Tágas class, "1600 × 900 u referencia-nézet";
- `docs/spec/spec.md:1186` – every screen is designed in the Tágas class (1600 × 900 u) and rendered by the
  VisualProbe (`--probe`, spec 5.5) to a screenshot;
- `docs/spec/spec.md:1644` – layout class table: Tágas = 1600 × 900 u (desktop browser); 1280 × 720 u (line 1643)
  is only the Közepes class.

The desktop launcher is the development window and the VisualProbe host, so its screenshots must show the
reference (Tágas) view. Per CLAUDE.md the spec governs: `lwjgl3/src/main/java/codeworld/lwjgl3/DesktopLauncher.java`
keeps `setWindowedMode(1600, 900)` (60 FPS, vsync, title "CodeWorld" as in the story). The story text (1280 × 720)
is superseded by this entry.

## Változások az A. függelék fájljain

Baseline: the Appendix A files as committed by the bootstrap (`3afc524`, `git show HEAD:<file>`); compared with
`git diff HEAD`. `core/build.gradle.kts`, `gdx/build.gradle.kts`, `gradle.properties` and `.gitattributes` are
unchanged.

| File | Change | Reason | Story |
|---|---|---|---|
| `settings.gradle.kts` | `google()` added to `pluginManagement` and `dependencyResolutionManagement` repositories | AGP and the Android dependencies are only on Google Maven | S1-14 |
| `settings.gradle.kts` | `include(..., "web")` | gdx-teavm web module | S1-13 |
| `settings.gradle.kts` | `android` included only if the SDK with `platforms/android-<androidCompileSdk>` exists (`local.properties` `sdk.dir`, `ANDROID_HOME`, `ANDROID_SDK_ROOT`); otherwise a warning | the build (and `check`) must stay green on machines without the Android SDK; the gate then needs `-PskipAndroid=true` (CLAUDE.md "Környezeti problémák") | S1-14 |
| `settings.gradle.kts` | `local.properties` read with `reader(Charsets.UTF_8)` | the SDK path contains non-ASCII characters (user directory); `Properties.load(InputStream)` reads ISO-8859-1 and corrupts it | S1-14 |
| `build.gradle.kts` | `-Dfile.encoding=UTF-8` before `tools/ci/ForbiddenTerms.java` in `forbiddenTermsSelfTest`, `forbiddenTerms`, `forbiddenBrands` | the Java source launcher otherwise uses the Windows code page for source and file I/O, breaking accented text | S1-17 |
| `build.gradle.kts` | `platformTasks` (`:web:webDist`; `:android:bundleRelease`, `:android:checkNativeAlignment` unless `-PskipAndroid=true`) as `sprintGate` dependencies; `forbiddenTerms`/`forbiddenBrands` `mustRunAfter` them; `sprintGate` fails with a clear message if Android is required but the module is missing | the gate must build both platforms and scan the finished packages (`web/build/dist`, `android/build/outputs`) | S1-13, S1-14 |
| `build.gradle.kts` | `forbiddenTerms` scan roots: `.` (the whole repository) plus `web/build/dist` and `android/build/outputs`; `forbiddenBrands` keeps the Appendix A roots | spec 5.9: the terms must not appear anywhere, including root files (`README.md`, `CLAUDE.md`, `*.gradle.kts`, `gradle/`, `stories/`); docs may name brands (spec 4.12) | S1-17 |
| `tools/ci/ForbiddenTerms.java` | location masking: a path segment (folder, file, ZIP entry) containing a term is printed as `<név #i>`, segments of a term spanning boundaries are all masked | the output must show only category + location, never the term (spec 5.9 "Kimenet") | S1-17 |
| `tools/ci/ForbiddenTerms.java` | skip list by directory name (`.git`, `.gradle`, `.kotlin`, `.idea`, `.vscode`, `node_modules`, `build`, `out`, `__pycache__`, `.venv*`) and file name (`local.properties`, `settings.local.json`); explicitly passed roots are never skipped | the root scan must not read machine-local or intermediate output (virtualenvs, Gradle caches), but must read the finished packages under `build/` | S1-17 |
| `tools/ci/ForbiddenTerms.java` | `--hash` mode (term from stdin, prints only hash + length) | extending the list with exactly the gate's normalisation, without writing the term (`docs/decisions/forbidden-terms.md`) | S1-17 |
| `tools/ci/ForbiddenTerms.java` | binary pre-filter: in binary content a code point stays in a run only if its NFKD form is entirely Latin (U+0000–U+024F, U+0300–U+036F, U+1E00–U+1EFF); surrogate pairs decoded; compatibility forms (fullwidth, ligatures, super/subscripts, Roman numerals, circled, mathematical letters) therefore still match | non-Latin "characters" in compressed data are noise; filtering them makes the whole-repo scan ~3.5× faster without missing Latin terms (the list only holds Latin-script terms) | S1-17 |
| `tools/ci/ForbiddenTerms.java` | hashing speed-up: raw 32-byte digest as map key (no hex formatting); a `P` prefix of a given length is hashed once per word chain (only when the chain first reaches that length) | same matches with fewer SHA-256 calls | S1-17 |
| `.gitignore` | `*.jfr` | Java Flight Recorder dumps from profiling | S1-17 |
| `lwjgl3/build.gradle.kts` | `run` task: `systemProperty("codeworld.root", rootDir.absolutePath)` | `run` works in `assets/`; relative `--out` paths of the VisualProbe are resolved from the project root | S1-10 |
| `gradle/libs.versions.toml` | `jacoco` 0.8.15 → 0.8.16, `agp` 9.5.1 → 9.5.3, header comment | stable patch updates (table above) | S1-01 |
| `gradle/libs.versions.toml` | library `gdx-backend-android` (version ref `gdx`) | Android launcher module | S1-14 |
| `.gitignore` | `.venv*/`, `__pycache__/` | Python virtual environments and caches of `tools/art`, `tools/audio`, `tools/i18n`, `tools/puzzles` | S1-15, S1-18, S1-19 |
| `.gitignore` | `/CodeWorld_Spec_v3_4.docx`, `/CodeWorld_Specifikacio_v3_4.pdf` | local copies of the spec at the repository root; the versioned spec is `docs/spec/` | – |
| `.gitignore` | `local.properties` | machine-specific Android SDK path | S1-14 |
| `gradle/wrapper/*`, `gradlew`, `gradlew.bat` | regenerated by `./gradlew wrapper --gradle-version 9.9.1` | S1-01 acceptance criterion 1 (see "Wrapper regeneration") | S1-01 |
