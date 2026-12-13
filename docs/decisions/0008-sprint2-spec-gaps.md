# 0008 – A 2. sprint tervezésekor talált spec-hézagok és ellentmondások

Dátum: 2026-12-11 · Állapot: elfogadva (tervezési döntés; a végleges megoldást az érintett story rögzíti)

| # | Hézag / ellentmondás | Döntés | Story |
|---|---|---|---|
| 1 | 5.6 szerint az S2-kapuig mind a 47 témalap oktatói elfogadása kell; a D2-sáv és 3.10 csak 3.2–3.3-at (T01–T09) kér | S2-ben T01–T09 tanítási terve kerül jóváhagyásra; a jóváhagyás a felhasználóé | S2-20, S2-30 |
| 2 | 3.6 a tévhitek teljes listáját a 8. fejezet katalógusára bízza, de az a hangkatalógus | a hiányzó tévhit-azonosítókat (MERGE_*, HEAP_*, PART_*, COUNT_*, RADIX_*, BUCKET_*, EFF_*, ASY_*) a story javasolja, mindegyik `BuggyModel` | S2-14, S2-17 |
| 3 | T03 kézi `Misconception` enumot használ, a generált feladatok `BuggyModel`-t | T04–T09 csak `BuggyModel`-opciókat kap; T03 változatlan marad | S2-14 |
| 4 | 3.5 az n₀-t a „12. fejezet, A.1”-re hivatkozza, ilyen táblázat nincs | n₀ = a tankönyvi bemenetméret (T04 8, T05 10, T06 8, T07 8, T08 7, T09 10) | S2-18 |
| 5 | Sok fejezethivatkozás elcsúszott (pl. „4.5” = 3.5, „3.3 kötelező esetek” = 12. fejezet) | a tartalom szerint értelmezzük | – |
| 6 | 5.6 jqwik-et nevez meg, a projekt JUnit `@ParameterizedTest`-et használ | JUnit marad, új függőség nincs | mind |
| 7 | T01/T02-nek nincs végrehajtható algoritmusa | Növekedési verseny-szintek; „Végrehajtás” helyett pontos lépésszám-jóslat | S2-08, S2-17 |
| 8 | T09 előfeltétele T15, ami csak a 4. sprintben jön | a mesterszint-zárolás T09-re a T15 megjelenéséig nem érvényes | S2-18 |
| 9 | A Kiegészítés lépcsőfoknak nincs `Mode` értéke és story-ja | a 2. sprint nem vezeti be; későbbi sprintre kerül | – |
| 10 | A kvízképernyő (S12) egyik sprintben sincs; ≥ 6 vs. ≥ 3 kártya | S2 a kvízmodellt és témánként ≥ 3 kérdést készíti; a képernyő későbbi | S2-10 |
| 11 | `workshop.py` Python `random`-ot használ, 4.4 `SplittableRandom`-ot ír elő | Java generátor; a prototípus bemenetei tesztfixtúraként, arany válaszokkal | S2-F2 |
| 12 | A menütémának nincs recept a 8A-ban | `mus_menu` saját receptje, dokumentált választással | S2-28 |
| 13 | 8A.6 asztalon WAV-stemeket ír, az `assets/audio` csak OGG/MP3-at tartalmaz | asztalon a `build/audio` mesterek; hiányukban néma | S2-23 |
| 14 | A Növekedési verseny „Labor”-ja nem szektor, nincs plate-je | az elmosott Rendezőpályaudvar-plate a háttér | S2-09 |
| 15 | T09 kulcsai [0, 1)-ből, a trace egész számos | a kulcsok századokban tárolt egészek, edényindex ⌊n·k/100⌋ | S2-06 |
| 16 | A mellékvágány- és edényvariáns látványa nincs specifikálva | elrendezés és sprite-készlet a story-ban és a 0007-es döntésben | S2-25, S2-26 |
| 17 | A dioráma kupolái emelkednek (0,8 s), így nem süthetők a plate-be | a kupolák külön sprite-ok | S2-27 |
