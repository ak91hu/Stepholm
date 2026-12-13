# 0020 – Android zenemotor: AudioTrackMusicEngine (S2-24)

Dátum: 2026-12-12 · Story: S2-24 (platform-engineer) · Függ: S2-22, S2-23

## Helyzet

Az S2-23 meghozta a `MusicEngine` interfészt, a `PlanEvaluator` közös kiértékelőt,
az asztali keverőt és a web-motort. Androidon eddig a játék néma maradt (az asztali
motor a nem verziózott `build/audio` WAV-mesterek híján csendesre váltott).

## Döntés

1. `gdx/audio/AndroidMixer` (tisztán JVM, GL- és Android-független): a keverő-matematika
   (`amp`, `clamp` −1 dBTP-n, `loopPos`, `mix`) és a dekóder-keret (`[0, loopSamples)`
   hurok a manifestből, fókuszvesztési −10 dB). Az `AudioTrackMusicEngine` minden
   mintáját ebből számolja, így a három platform ugyanazt a `MixPlan`-végrehajtást adja.
2. Dekóder-keret: stemenként két 8192-képkockás sztereó gyűrűpuffer, 16 bites
   elszámolásban 5·2·8192·2·2 = 655 360 bájt, a 4 MiB-es keret alatt
   (`AndroidMixer.decoderBytesTotal()`, `AndroidMixerTest.decoderBudgetBelow4MB`).
   A motor a keretszámokat az `AndroidMixer` állandóiból veszi.
3. `android/AudioTrackMusicEngine`: `AudioTrack` (stream, 48 kHz sztereó PCM 16 bit),
   stemenként `MediaExtractor` + `MediaCodec` streaming dekóder a saját keverőszálon
   (`audio/android/*.ogg`, 48 kHz sztereó Vorbis q4). A hurok a manifest
   `loopSamples`-éből jön (az OGG-k pontosan hurokhosszúak). Rövid jelzések libGDX
   `Sound`-dal a `stg_rail_*` OGG-kből (lustán töltve, gyorsítótárazva); hiányuk csak
   a zenei busz-duckot hagyja meg, hibát soha. Maximum 5 réteghang + jelzések, a
   12-es kereten belül.
4. Életciklus: `pause()`/`resume()` az `AudioTrack`-et állítja (a libGDX-életciklus
   `onPause`/`onResume`-ból hívja a `CodeWorldGame`-en át); hangfókusz elvesztésekor
   a teljes keverék −10 dB-lel halkul, fókusz-visszatéréskor visszaáll.
5. Bekötés: `AndroidLauncher.onCreate` a játékra teszi a motort (`setMusicEngine`)
   az `initialize` előtt; a `MusicData` a csomagolt profilokból jön.
6. Tesztelés: `AndroidMixerTest` (JVM, 6 teszt) — rétegösszeg, görbe + busz-duck,
   hurok-varrat, korlátozó, fókusz-duck és a pufferkeret referencia-keveréssel
   szemben. Eszköz/emulátor ezen a gépen nincs (nincs `emulator/`, nincs
   csatlakoztatott eszköz), így a főmenü-zene + Jóslás-duck meghallgatását a
   sprint-review jelzi; a keverés helyességét a JVM-teszt és a közös kiértékelő
   fedi le.

## Következmény

- Új: `gdx/.../audio/AndroidMixer.java` (+ `AndroidMixerTest`), 
  `android/.../AudioTrackMusicEngine.java`; érintett: `AndroidLauncher` (+2 sor).
- `./gradlew :android:bundleRelease` zöld; `./gradlew check` zöld.
