# 0034 – Nyelvi átdolgozás, lakatok, logó, az 5–9. szektor hangja

Dátum: 2026-12-14. Forrás: a felhasználó kérése. Ahol a spec mást mond, ez a döntés az irányadó.

1. **Tankönyv.** Az alkalmazás szövegei nem említenek tankönyvet, kiadást vagy fejezetet. A kvízkérdések `chapter` mezője
   és a „Forrás” sor megszűnt, az érintett szintcímek a feladatról szólnak.
2. **Magyar szaknyelv.** Egységes alakok: csúcs (nem csomópont), résztömb (nem szakasz), pivot (nem záróelem), kitöltési
   tényező, kipróbálási sorozat, hasító táblázat. A pszeudokód kulcsszavai egységesek: `és`, `vagy`, `return`, `error`.
   A PREDICT mód magyar neve **Előrejelzés** (a spec 3.10 szerint Jóslás volt); a helyes válasz visszajelzése „Helyes:”.
   Új formázó: `{n, hu:Art}` a mondat eleji névelőhöz („A 7.”, „Az 5.”), az „A(z)” alak megszűnt.
3. **Kvíz.** A T10-Q3, T16-Q3, T17-Q1, T17-Q3, T21-Q1 és T22-Q1 mindkét nyelven önmagában is érthető kérdés lett; a
   helyes válaszok nem változtak. A `QuizBankTest` a T20-Q2-nél az „alsó bitek” kifejezést keresi a „csapda” helyett.
4. **Lakatok.** Ami nincs kész, lakattal látszik: az 5–9. szektor a témáival, a Feladatműhely hiányzó feladatai, a
   Próbavizsga és a Mesterpróba. A szektorok és a feladatok maguktól kinyílnak, amikor a tartalmuk elkészül.
5. **Logó.** Lépcsőzetes „S” vágányvonal két állomással. Minden ikon a `tools/art/logo.py` kimenete.
6. **Hang.** Az 5–9. szektor teljes készlete (öt réteg, öt állapot, négy jelzés, három diegetikus hang, három
   ambiens) a `tools/audio` szintéziséből, a hangkapu változatlan küszöbeivel.
7. **Erdő, Végrehajtás és Kihívás.** A végigjátszó próba megmutatta, hogy az Erdő (T23–T30) pályái érintéssel nem
   játszhatók végig. A Végrehajtás mód választógombjait (← / →, javító eset 1–3) a játék kezelte, csak a próba nem
   ismerte, ezért az most a gombokat nyomja meg; egy fa-csúcsra koppintás eddig a még nem létező vödrökre esett, ez
   javítva. A Kihívás mód képernyője nem tud fát megjeleníteni, ezért az Erdő pályái addig a Megfigyelés, Előrejelzés
   és Végrehajtás módot kínálják, amíg a Kihívás fa-nézete el nem készül.
