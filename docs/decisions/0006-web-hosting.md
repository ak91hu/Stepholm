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

**Kiegészítés (2026-12-17): saját cím.** A felhasználó önálló címet kért; a választás az ingyenes
`https://stepholm.pages.dev` (Cloudflare Pages) lett, saját domain helyett. Ugyanaz a workflow ugyanazt a
`web/build/dist/webapp` kimenetet a GitHub Pages mellett a Cloudflare Pagesre is telepíti (`wrangler pages deploy`,
`stepholm` projekt, amelyet az első futás hoz létre). A lépés csak akkor fut, ha a repóban megvan a
`CLOUDFLARE_API_TOKEN` (jogosultság: Account → Cloudflare Pages → Edit) és a `CLOUDFLARE_ACCOUNT_ID` secret; enélkül
kimarad, és a GitHub Pages-telepítés változatlanul megy. A betöltő oldalrelatív útvonalakat használ, így a
gyökér alatt is működik; a legnagyobb fájl (5 MB) és a fájlszám (kb. 3,7 ezer) a Cloudflare korlátain (25 MiB,
20 000 fájl) belül van. A `github.io` cím megmarad.
