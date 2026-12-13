# 0018 – Tanítási terv T01–T09 oktatói jóváhagyásra (S2-20)

Dátum: 2026-12-12 · Story: S2-20 (content-author) · Állapot: Jóváhagyva (felhasználó, 2026-12-12)

## Kontextus

A spec 3.10/5.6 szerint a szakmai átvétel témánként átvételi lapon történik, és az S2 kapu feltétele a
jóváhagyott tanítási terv. A terv a 12. fejezet T01–T09 sorait önti ellenőrizhető formába: eljárásnevek
és jelölés (C. függelék, HU/EN), számított arany eredmények (tesztosztály + tesztnév, nem kézzel írt
szám), mérhető cél, központi invariáns, előfeltétel, kötelező esetek `CaseId`-kkal, mesterszint,
minden tévhit HU/EN szöveggel és modell-azonosítóval, szintlista. Források: S2-10 (kvízbank,
`quiz_{hu,en}.json`, `QuizBankTest` arany-számítások), S2-11 (LevelCatalog T01–T09, misconceptions
JSON, pszeudokódok), S2-14 (SortingBuggyModels + 0014 döntés), S2-15/16/17 (generátor-esetek, CaseId-k;
0012, 0015, 0016).

**A végső jóváhagyás a felhasználóé.** Sem az implementáló, sem az orchestrátor nem hagyhatja jóvá a
tervet; a jóváhagyást csak a felhasználó kifejezett szava rögzítheti (dátummal). Addig az állapot
„Jóváhagyásra vár”. A kapu (S2-30) ezt a sort olvassa.

## Átvett tartalom

| Fájl | Tartalom |
|---|---|
| `docs/review/T01.md` … `docs/review/T09.md` | Átvételi lap témánként; alul „Eltérés / megjegyzés” és „Jóváhagyás” mező, üresen |
| `docs/review/teaching-plan-S2.md` | 3.2 elvek megvalósulása T01–T09-en; 3.3 lépcső + tudásszint-feltételek; n₀-táblázat; Q1–Q4 nyitott kérdések javaslattal; D1–D3 talált eltérések |

Ellenőrizve: `forbiddenTerms` zöld a `docs/review/` alatt (a jóváhagyó szerep megnevezése „oktatói
jóváhagyás”); minden számhoz tesztosztály + tesztnév tartozik; a tévhit-szövegek a
`misconceptions_{hu,en}.json`-ból, illetve a kvízbankból származnak, önálló HU/EN megfogalmazásban.

## Nyitott kérdések (javaslattal, részletesen a teaching-plan-S2.md 3. rovatában)

1. A 3. tudásszint T01/T02-re (nincs végrehajtható algoritmus) — javaslat: 3. szint = Jóslás ≥ 90% a
   tankönyvi versenyen/párokon + 3 kvízkérdés indoklással.
2. A T09 T15-ös előfeltétele (T15 csak S4-ben) — javaslat: S2-ben a T03 3. szintje a mechanikai
   előfeltétel (az edényekben beszúró rendezés fut), T15 formálisan S4-től.
3. A Kiegészítés lépcsőfok hiánya (nincs Complete-mód) — javaslat: S3-as story, a lapok e nélkül is érvényesek.
4. n₀ témánként (6, 2, 6, 8, 10, 8, 8, 7, 10) — javaslat: a terv táblázata kanonizálja.

## Talált eltérések (javítási tételek)

- D1: T01/T02 generált-csali szövegek hiányoznak (`buggy.EFF_*`, `buggy.ASY_*` title/explain) — 7 tétel + kapu-teszt.
- D2: T03-L1 EXECUTE-hiány a katalógusban (vagy a 3. szint T03-értelmezésének rögzítése).
- D3: reviewer-mezők „függőben” a kvízbankban és a tévhit-tárban — az aláírás feltétele az átnézés.

## Érvényesítés

- `./gradlew check` zöld (köztük `forbiddenTerms`, `forbiddenBrands`, hunspell-kapuk, `QuizBankTest`,
  `SortingLevelsTest`, generátor-tesztek).
- A jóváhagyás után: az állapot „Állapot: Jóváhagyva (<dátum>)”, külön commitban.
