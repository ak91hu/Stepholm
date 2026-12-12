# 0026 – S2-29 Főmenü és szektortérkép az új renderekkel, menütéma

- Állapot: Jóváhagyva (implementáció kész, `check` zöld)
- Story: S2-29; spec 9.6 S02/S03, 8A.4 (Szabad profil)

## Döntés

1. A főmenü a `rail_menu_w{állapot}` plate-et rajzolja (a világállapot szerinti fényállapot);
   30 s-onként áttűzés a szomszédos állapotba (`MenuLightState`: 1–5 pingpong, 1,6 s simított
   áttűnés). Csökkentett mozgásnál a kép statikus. Vonat- és daru-réteg nincs: a render
   tartalmazza a szerelvényt, a címkék a vektoros rétegben maradnak.
2. `settings.motion` kapcsoló (`Mozgás: teljes/kevesebb`, EN `Motion: full/reduced`), mentve;
   az 5. sor miatt a beállítások panelje `band` (az üveg nine-patch 2,0 kaput 568 px
   magason már sértené), `MenuScreen.frostedPanel()` horoggal.
3. A szektortérkép a `plates/map/diorama` hátteret rajzolja; a zárolt szektorokon
   `sprites/map/dome_s{N}` búra. A címkék a render-horgonyokból (`design_label` × 0,625,
   y-fordítással), tömör sötét chipen; a 4:3 ([200,1400]) és 20:9 ([−200,1800]) kivágásban
   a `DioramaLayout.chip` befogja őket (teszt 3 képaránnyal). A 9-es chip a 8-as mellé
   parkol, a részletező elől a panelek balra húzódnak.
4. Feloldáskor a búra 0,8 s alatt a saját magasságával emelkedik és elhalványul
   (`DomeRise`), utána `sector_unlock` hang + `UNLOCK` haptika. S2-ben nincs feloldás
   (csak a Rendezőpályaudvar nyitott), ezért az animáció csak gépi teszttel fedett.
5. A részletező `band` (az üveg 540 px szélesen sértené a 2,0 kaput), a módválasztók
   kisméretű címkével (rézgomb-takarás nélkül).
6. Zene: meglévő kötés (S2-23 `MusicWiring`): menü és szektortérkép `startMenu` Szabad
   profillal, belépéskor `startSector` ütemhatáron — új kód nem kellett.

## Következmény

- `MenuDioramaTest` (6 teszt): fény-körforgás, áttűnési ablak, chip-kivágások, búra-adatok,
  0,8 s emelkedés.
- Probe `menu`, `sector-map`, `settings` kontraszt- és stretch-kapuval zöld; a képek az
  S2-12-ben kerülnek a `docs/visual/sprint-2/` alá.
- `SafeAreaTest.sectorCardsStayInsideTheSafeArea` neve elavult (kártyák → chipek), a
  `SafeArea.inside` matekot továbbra is fedi; átnevezése az S2-12 takarítás része lehet.
