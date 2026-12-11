# 0005 – A játék neve: Stepholm

**Kérdés.** A spec munkacíme „CodeWorld”. A megrendelő egyedi, még nem használt nevet kért a játéknak
(az elsőként javasolt „Algopolis” már foglalt).

**Döntés.** A játékos számára látható név **Stepholm** (magyarul és angolul azonos alak).

**Indoklás.**
- A játék lényege a lépés: minden pálya egy determinisztikus trace lépésenkénti visszajátszása, a játékos
  lépésenként jósol és hajt végre („step”).
- A „-holm” egy kitalált északi város hangulatát adja; a kilenc szektor (Rendezőpályaudvar, Diszpécserközpont,
  Raktárváros, Postahivatal, Erdő, Archívum, Tervezőiroda, Jeltorony, Trezor) ennek a városnak a kerületei.
- Rövid, két nyelven kiejthető, nem kell fordítani; nem utal tantárgyra, intézményre vagy más oldalra.
- Egyediség: 2026-12-10-i webes keresés a pontos alakra nem adott találatot (az „Algopolis” és az „Invarion”
  foglalt volt). Áruházi közzététel előtt védjegy- és domainellenőrzés szükséges.

**Hatókör.** Csak a látható név változik: `app.title` (i18n), asztali ablakcím, webes `<title>` és betöltő,
PWA-manifest, Android `app_name`, README. A belső azonosítók (`codeworld.*` csomagok, `CodeWorldGame`, Gradle
`rootProject.name`, a `codeworld-build` meta) változatlanok: átnevezésük nem ad értéket a játékosnak, viszont minden
modult érintene.

**Ellentmondás a spec-kel.** A spec és a CLAUDE.md „CodeWorld” néven hivatkozik a projektre; ez a projekt belső
neve marad, a termék neve Stepholm.
