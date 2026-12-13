# 0033 – Az 1–4. sprint nyitott pontjainak lezárása

Dátum: 2026-12-13. A 0032 „Nyitva marad” listájából.

- **Kiegészítés lépcsőfok** (spec 3.3, felülírja a 0008 halasztását): `Mode.COMPLETE` minden végrehajtható pályán, a Jóslás
  és a Végrehajtás között. Ugyanaz a futás, de minden második végrehajtható lépés készen van. A „Ma” és a Téma részletei a
  2. szinten előbb ezt, utána a Végrehajtást ajánlja. Szintet nem ad; a 3. szint feltétele változatlan.
- **Szektorok hangja** (spec 8A.4–8A.6): a Diszpécserközpont, a Raktárváros és a Postahivatal teljes készlete
  (`tools/audio/sectors.py`, `build_sectors.py`): 5 réteg, 5 állapot-ágy, 4 jelzés, tárgyhangok, 3 ambiens, szektoronként
  hangkapuval. Az ambiens és a tárgyhangok eddig az 1. szektorban sem szóltak; most mind a négyben igen (`SceneSounds`).
  Egy fájl csak arra a platformra kerül, amelyik lejátssza. Sorrend újragyártáskor: `build_reference.py --publish`, majd
  `build_sectors.py --publish`.
- **Sötét háttérképek**: `tools/art/develop.py` árnyékgörbéje a `warehouse_w4`, `post_w1` és `post_w4` képre és a hozzájuk
  tartozó sprite-okra. A görbe csak a renderben meglévő árnyékot nyitja ki, a fél fényerő fölötti tónusok változatlanok.
  Új render nem kellett; a `build_all.py` a következő rendernél magától alkalmazza.
- **Telefonos nézet** (spec 9.7): 480 dp alatti kijelzőn nagyítógomb jelenik meg (`Lens`): kétszeres nagyítás, húzható nézet,
  a koppintás a nagyított képen is célba ér. Ez nem külön Kompakt elrendezés: a panelek helye változatlan.
- **QR-kód**: a mentési kód tömörítve készül, és a Beállításokban QR-képként is megjelenik (`QrCode`, független dekóderrel
  ellenőrizve). 2953 bájt fölött a fájl és a vágólap marad.
- **Feladatműhely-lista**: a P05 és a P08 a felületről nem volt elérhető, mert témánként csak az első feladat nyílt meg. A
  főmenü Feladatműhely pontja mind az ötöt felsorolja.
- **Web**: induláskor csak a képernyők által olvasott fájlok töltődnek le; a zenét a motor kéri, háttérképből csak az ablakhoz
  illő felbontás jön. Témaváltáskor az előző zene hurkai leállnak (eddig tovább szóltak), a pufferei felszabadulnak.

## Nyitva marad

- Külön Kompakt elrendezés (fiókok, alsó lap) képernyőnként.
- A Folytatás a pályát nyitja meg, nem a megszakított lépést (S02).
- Kvíz: témánként 3 kártya (S2-10) az S12 szerinti 6 helyett; anyanyelvi átnézés (D3).
- Android-készüléken végzett próba.
