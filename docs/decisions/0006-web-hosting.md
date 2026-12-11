# 0006 – Webes kiadás: GitHub Pages

**Kérdés.** A böngészős változatot ingyenes tárhelyen kell kiszolgálni. Elsőként Render.com volt kijelölve, azzal a
kiegészítéssel, hogy ha van jobb ingyenes megoldás, az is mehet.

**Döntés.** GitHub Pages, GitHub Actions-ös builddel (`.github/workflows/pages.yml`): `actions/setup-java`
(Temurin 25, egyezik a `libs.versions.toml` `java = "25"` értékével) → `./gradlew :web:webDist` →
`actions/upload-pages-artifact` (`web/build/dist/js/release/webapp`) → `actions/deploy-pages`.
Cím: https://ak91hu.github.io/stepholm/.

**Indoklás a Render.com-mal szemben.**
- A Render statikus oldalainak build-környezetében nincs JDK, ezért ott Docker-alapú webszolgáltatás kellett volna;
  az ingyenes webszolgáltatás tétlenség után leáll, és az első látogatónál percnyi hidegindítással indul.
  A Pages statikus fájlokat CDN-ről, mindig azonnal szolgál ki.
- A forráskód úgyis a `ak91hu/stepholm` repóba kerül: nem kell külön szolgáltatói fiók, Docker-kép és nginx.
- Publikus repónál ingyenes; a korlátok (kb. 1 GB oldalméret, havi kb. 100 GB forgalom) elegendők.

**Technikai megjegyzések.**
- Az oldal az `/stepholm/` alútvonalon fut: a betöltő (`index.html`), az `app.js`, az assetek és a PWA-manifest
  (`start_url`/`scope` = `./`) relatív útvonalakat használnak.
- A futtatón alapból van Android SDK; a workflow kiüríti az `ANDROID_HOME`/`ANDROID_SDK_ROOT` változókat, így a
  `settings.gradle.kts` kihagyja az android modult (a webes buildhez nem kell).
- A Pages nem enged egyedi fejléceket: a gyorsítótárazás a Pages alapértéke (kb. 10 perc), a tömörítést a Pages
  maga végzi.

**Ismert korlátok.**
- A workflow csak az első pushnál fut először; a naplót ellenőrizni kell. Egyszeri beállítás: Settings → Pages →
  Source: GitHub Actions.
- A gdx-teavm a teljes `assets/` mappát a webes kimenetbe teszi (most kb. 64 MB, benne az Android OGG-k és a
  plate-ek minden szintje); ez lassú első betöltést jelent. Webes asset-szűrés későbbi platform-story feladata.
