# 0019 – Android immerzív mód, insets, haptika (S2-22)

Dátum: 2026-12-12 · Story: S2-22 (platform-engineer) · Állapot: Implementálva

## Kontextus

Spec 4.6 (Android 8.0 / API 26, targetSdk 36), 5.8 (referencia-eszközök), 8A.7 (haptikus
minták), 9.5 (visszajelzés-hangok és rezgés-párok), 9.6 S02 (vissza-gesztus: kilépés
megerősítéssel), 9.7 (biztonságos terület, 48 dp érintési cél). Meglévő: `android/`
(`AndroidLauncher`, manifest), `gdx` (`Services`, `CodeWorldGame`).

## Döntések

1. **Haptika-táblázat egyetlen helyen, `gdx`-ben.** `Haptics` interfész + `Effect`
   enum, `HapticPatterns` statikus táblázat (8A.7: helyes 1 × 20 ms; hibás
   2 × 20 ms 60 ms szünettel; csillag 30 ms / 2 × 30 ms; feloldás és világállapot
   3 × 15 ms). A dupla-csillag és a tripla minták szünetét a spec nem adja meg —
   a hibás-válasz 60 ms-os szünetét használják. Egységteszt: `HapticPatternsTest`.
2. **Platform-megvalósítások.** Android: `AndroidHaptics`
   `VibrationEffect.createWaveform(timings, amplitudes, -1)`-gyel (minSdk 26, soha
   nem kell verzióág); manifestben `VIBRATE`-engedély, vibrátor nélkül no-op.
   Asztal és web: `LibGdxHaptics` no-op — a libGDX 1.14.2-ből a hullámforma-API
   (`vibrate(long[], int)`) kikerült, csak időtartam-alapú hívás maradt, így a
   8A.7 minták hűen csak Androidon játszhatók le; a degradált egyszeri zümmögés
   félrevezetne (az egyszeri/dupla hordoz jelentést). A hang- és vizuális pár
   mindenhol megmarad.
3. **Kikapcsolható, hangtól független.** `Services.buzz()` csak `hapticsEnabled`
   mellett rezeg; a kapcsoló a Beállításokban (`settings.haptics`), a hangerőtől
   független `haptics` preference (alapból be). Bekötve: `predict_ok` → CORRECT,
   `predict_fail` → WRONG, szintvégi csillagok → STAR / STARS.
4. **Új felületi kulcs minimálisan.** `settings.haptics` HU/EN párban, `{pct,
   select, 1 {be/ki} other {…}}` alakban — a `{pct}` nevet az i18n-kapu
   `everyMessageFormatsInBothLanguages` fix argumentumlistája kényszeríti ki
   (nincs `v` a listában). A `keysUsedInSourceExist` kapu miatt a kulcs mindkét
   bundle-ben szerepel; provenance nem kell (`settings.*` nem tartalmi kulcs).
5. **Safe area `Services`-en át.** `DisplayState` (px-insetek, launcher írja, játék
   olvassa) + `SafeArea` tiszta számítások (`pxToU`, `shiftX`, `inside`,
   `touchOk`). A menüoszlop és a szektorkártya-rács a safe area-ba tolódik; nulla
   insetnél minden koordináta byte-pontosan a tervezett marad (a probe-képek nem
   változnak). GL-nélküli teszt ál-insetekkel: `SafeAreaTest` (A35-szerű
   2340 × 1080, 120 px bal kivágás).
6. **Vissza-gesztus (S02).** Szintben az Esc/vissza a szünet menüt nyitja
   (Folytatás = `menu.play`, Térkép = `map.title` — új kulcs nélkül); a trace
   befagy, amíg nyitva van. Főmenüben az első vissza nyitja, a második zárja a
   kilépés-megerősítést (Esc = mégse, spec 9.5).
7. **Immerzív mód.** API 30+: `setDecorFitsSystemWindows(false)` + transient
   rendszersávok + `SHORT_EDGES` kivágás-mód; API 26–29: sticky immersive flag-ek.
   Inset-figyelő a cutout + system-bars maximumát írja a `DisplayState`-be.
   A `help.controls` „Esc: térkép” sora mostantól pontatlan (Esc = szünet);
   a szöveg javítása content-author hatáskör (S2-utánkövetés).

## Érvényesítés

- `./gradlew :gdx:check` zöld (köztük `HapticPatternsTest`, `SafeAreaTest`,
  `I18nBundleTest` kulcs-paritással).
- `./gradlew :android:bundleRelease` + `checkNativeAlignment` zöld (SDK a
  `local.properties` `sdk.dir`-jéből; ANDROID_HOME nincs beállítva).
- `./gradlew check` zöld.
- Képernyőkép kivágásos profillal: **nincs hozzá környezet** — a gépen nincs
  Android-emulátor (az SDK-ban nincs `emulator/` és nincs rendszerkép), fizikai
  eszköz sincs csatlakoztatva; a review ezt jelzi. A layout-teszt helyettesíti
  a GL-nélküli ellenőrzést; a probe-képek inset nélkül változatlanok.
