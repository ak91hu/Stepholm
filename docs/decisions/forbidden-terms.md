# Tiltott kifejezések listájának bővítése

Dátum: 2026-12-10 · Story: S1-17 · Állapot: elfogadva

A tematikát adó tárgy neve, kódja, félévjele és az intézmény (szervezeti egység) neve sehol nem szerepelhet
(spec 5.9). A kapu (`tools/ci/ForbiddenTerms.java`, `./gradlew forbiddenTerms`) a kifejezéseket csak SHA-256
hash-ként ismeri: `config/forbidden-terms.sha256`. Ez a leírás az eljárást rögzíti; kifejezést, példát vagy
utalást a tartalomra nem tartalmaz, és bővítéskor se kerüljön ilyen sehová (fájl, commit-üzenet, napló, chat).

## Sorformátum
```
<sha256-hex> <kategória> <mód> <hossz>
```
- `sha256-hex`: 64 hexa jegy (kis- vagy nagybetű; beolvasáskor kisbetűsítve), a normalizált alak UTF-8 bájtjainak hash-e.
- `kategória`: `N` név, `K` kód, `I` intézmény / szervezeti egység, `F` félévjel. A kimenetben csak ez jelenik meg.
- `mód`: `E` teljes egyezés vagy `P` előtag.
- `hossz`: a normalizált alak karakterszáma. `P` módban ez az illesztett előtag hossza; `E` módban nem
  használt, de kötelező (a normalizált alak hossza).
- `#`-kal kezdődő és üres sor megjegyzés. Mezőszámtól eltérő vagy nem 64 jegyű hash-t tartalmazó sor esetén
  a kapu 2-es kóddal leáll.

## Normalizálás (pontosan, ahogy a `ForbiddenTerms.words` és a `find` csinálja)
1. Unicode NFKD, majd minden kombináló jel (`\p{M}`) törlése – az ékezet eltűnik.
2. Kisbetűsítés (`Locale.ROOT`).
3. Szavakra bontás minden olyan karakternél, amely nem betű és nem szám (`Character.isLetterOrDigit`):
   szóköz, kötőjel, aláhúzás, pont, perjel stb.
4. A vizsgált szövegben minden szótól indulva az 1, 2, 3 és 4 egymást követő szó elválasztó nélkül
   összefűzve kerül összevetésre.
   - `E`: az összefűzött alak hash-e egyezik a sor hash-ével.
   - `P`: az összefűzött alak legalább `hossz` hosszú, és az első `hossz` karakterének hash-e egyezik
     (így a toldalékos és összetett alakok is fennakadnak).

Következmény: a kifejezés normalizált alakja = szavainak elválasztó nélküli összefűzése, legfeljebb 4 szóból.
Ennél több szóból álló kifejezést az első 4 szavára (vagy annak egy jellemző előtagjára) kell felvenni.

## Bővítés lépései
1. Hash és hossz számítása a kapu saját normalizálásával; a kifejezést a szabványos bemeneten add át,
   ne parancssori argumentumként és ne fájlban:
   ```
   java -Dfile.encoding=UTF-8 tools/ci/ForbiddenTerms.java --hash
   ```
   (gépeld be a kifejezést, majd Ctrl+Z Enter / Ctrl+D). Kimenet: `<sha256-hex> <hossz>`; a kifejezés nem jelenik meg.
2. Mód választása:
   - `E`, ha a kifejezés csak önállóan tiltott (pl. rövid kód vagy félévjel), és előtagként túl sok
     ártatlan szót fogna.
   - `P`, ha toldalékolt vagy összetett alakban is előfordulhat. Ekkor a hossz lehet a teljes normalizált
     hossz, vagy rövidebb, a toldalékot levágó előtag; az előtagot a `--hash` a csonkított kifejezésre
     adja. Túl rövid előtag hamis találatot okoz – a hossz legyen elég jellemző.
3. Új sor a `config/forbidden-terms.sha256` végére: `<sha256-hex> <kategória> <mód> <hossz>`.
   A listafájlt a kapu kihagyja a saját vizsgálatából.
4. Ellenőrzés:
   - `./gradlew forbiddenTermsSelfTest` → `FORBIDDEN-TERMS SELF-TEST PASSED`.
   - Próba: ideiglenes, nem commitolt fájl a repóban, benne a kifejezés (és ha `P`, egy toldalékos alakja);
     `./gradlew forbiddenTerms` bukjon, és csak a kategóriát és a helyet írja ki. A próbafájlt töröld,
     majd a kapu legyen újra zöld. A próbafájl tartalmát és a parancs bemenetét ne mentsd sehová.
   - `./gradlew forbiddenTerms` zöld a teljes repón; ha nem, a találatot a tartalomban javítsd, a listát ne gyengítsd.
5. Commit csak a hash-sorral; az üzenet a kategóriát nevezheti meg (pl. „új K-bejegyzés”), a kifejezést nem.

## Hatókör és kimenet
- Vizsgált: a teljes repó a gyökértől, a gépenkénti és köztes mappák nélkül (`.git`, `.gradle`, `.kotlin`,
  `.idea`, `.vscode`, `node_modules`, `build`, `out`, `__pycache__`, `.venv*`; fájl: `local.properties`,
  `settings.local.json`), továbbá külön gyökérként a kész csomagok: `web/build/dist` és `android/build/outputs`.
  A kihagyás csak név szerinti; a `.gitignore`-ban szereplő, de nem kihagyott helyi fájlok (pl. a gyökérben
  lévő spec-másolatok) óvatosságból szintén vizsgálatra kerülnek.
- Fájl- és mappanevek, szövegfájlok tartalma, bináris fájlok UTF-8 és UTF-16LE karakterláncai, ZIP-alapú
  csomagok (AAB, APK, JAR, DOCX, …) bejegyzései rekurzívan (legfeljebb 4 szint).
- Szövegfájl a kiterjesztés alapján (`java`, `kts`, `md`, `json`, `xml`, `html`, `js`, `py`, …): a teljes
  tartalom UTF-8-ként, szűrés nélkül.
- Bináris fájl (minden más, nem ZIP): előszűrő, mint a `strings(1)`, két menetben.
  - UTF-8 menet: a bájtsor UTF-8-ként dekódolva, kódpontonként (helyettesítő párok egyben). Egy kódpont akkor
    marad a futamban, ha nem vezérlőkarakter, és NFKD-alakjának minden karaktere latin: U+0000–U+024F,
    U+0300–U+036F (kombináló jelek) vagy U+1E00–U+1EFF. Minden más (érvénytelen bájt → U+FFFD, más írás)
    elválasztó.
  - UTF-16LE menet páros és páratlan eltolással: kétbájtos egységek, az egymást követő helyettesítő pár egy
    kódpont. Egy kódpont akkor marad a futamban, ha NFKD-alakja a fenti értelemben latin, és van benne betű,
    szám, szóköz (`Character.isSpaceChar`), aláhúzás vagy kötőjel.
  - Csak a legalább 4 karakteres futam kerül a normalizálásra. A kompatibilitási alakok (teljes szélességű
    betűk, ligatúrák, felső/alsó indexek, római számok, karikás és matematikai betűk) NFKD-alakja latin, így
    ezek fennmaradnak, és a normalizálás után illeszkednek. A más írású „karakter” tömörített adat zaja;
    a listában csak latin betűs kifejezés lehet (nem latin írású kifejezést a bináris menet nem találna meg).
- Találatnál a kimenet: `<kategória>  <hely>`. Ha a hely valamelyik szakasza (mappa-, fájl- vagy
  ZIP-bejegyzésnév) maga is tiltott kifejezést tartalmaz, az `<név #i>` jelölésre cserélődik; szakaszhatáron
  átnyúló kifejezésnél a legrövidebb illeszkedő szakaszsor minden tagja cserélődik, amíg a hely tiszta nem lesz. Így a kifejezés a helyen keresztül sem jut a naplóba.
- A márkanév-kapu (`config/forbidden-brands.sha256`, `forbiddenBrands`) ugyanezt a formátumot és eljárást
  használja (kategória `M`), de csak az alkalmazás forrását, az asseteket, az áruházi szöveget és a csomagokat vizsgálja.
