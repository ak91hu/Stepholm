# 0014 – Hibás modellek T04–T09: végleges lista és indoklás (S2-14)

Dátum: 2026-12-12 · Story: S2-14 (algo-engineer) · Állapot: elfogadva (implementálva)

## Kontextus

A 3.6 a tévhitek teljes listáját a 8. fejezet katalógusára bízza, de ott nincs ilyen katalógus
(0008/2. sor). A story 14 azonosítót javasol T04–T09-re; ez a bejegyzés rögzíti a végleges
listát, az egyes modellek pontos jelentését és azt, hogy a teszt milyen eltérési pontot vár el
tőlük. A T03 `Misconception`-enumja és opciói változatlanok maradnak (0008/3. sor).

## Végleges lista

Mind a 14 modell `codeworld.learn.BuggyModel` a `SortingBuggyModels`-ban, ugyanazon a
trace-magon (`TracedIntArray`, `TracedAuxArray`, `TraceRecorder`), mint a referencia.
Csak a tévhitről szóló egy lépést változtatják meg; a pszeudokód-sorokra hivatkozó
magyarázószöveget az S2-11 írja a `buggy.<ID>.explain` / `buggy.<ID>.title` kulcsokra
(a `titleKey` alapértelmezett taggal bővült az interfészen).

| Azonosító | Téma | Hibás változat | Eltérési pont (buggy-lépés az első eltérésnél) |
|---|---|---|---|
| MERGE_TIE_RIGHT | T04 | egyenlőségnél R-ből vesz (`<` a `≤` helyett, 13. sor) | `Copy` R→A (azonos érték, másik vágány) |
| MERGE_NOSENTINEL | T04 | nincs ∞ őrszem: a tömbök pontos méretűek, az egyik vágány kiürülésekor a MERGE megáll | `Alloc` (L/R őrszem-hely nélkül) |
| HEAP_SMALLCHILD | T05 | csere a kisebb gyerekkel (amikor csere jár, a kisebbikkel) | `Swap` (rossz cél) |
| HEAP_NOREC | T05 | egy csere után nem süllyeszt tovább (elmarad a rekurzió) | `Return` (a rekurzív hívás helyett) |
| HEAP_BUILDUP | T05 | BUILD-ciklus 1-től (gyökértől) lefelé haladva | `Call` (HEAPIFY(0, …) a HEAPIFY(n/2−1, …) helyett) |
| PART_PIVOTSIDE | T06 | A[j] = x nem lép be az alsó oldalra (csak `<`) | `SetRegister` (J a következő j-vel, I-írás helyett) |
| PART_IFIRST | T06 | i ← p a p − 1 helyett | `SetRegister` (I = p az I = p−1 helyett) |
| PART_NOFINALSWAP | T06 | az utolsó A[i+1] ↔ A[r] csere elmarad | `Return` (a záró csere helyett) |
| COUNT_FORWARD | T07 | B-be előrefelé ír (nem stabil) | `Read` (A[0] az A[n−1] helyett; az állapot-csali az első `Copy`) |
| COUNT_NOCUMUL | T07 | kumulálás nélkül, nyers számlálók szerint helyez | `Read` (a kumuláló `ReadAt` helyett; az állapot-csali az első `Copy`) |
| RADIX_MSD | T08 | menetek a legnagyobb helyiértéktől lefelé | `SetRegister` (PASS = d a PASS = 1 helyett) |
| RADIX_UNSTABLE | T08 | a jegy-menet előrefelé ír (nem stabil) | `Read` (mint COUNT_FORWARD; az állapot-csali az első `Copy`) |
| BUCKET_NOSORT | T09 | az edények összefűzése rendezés nélkül | `Copy` (összefűzés az edényrendezés `LoadAt` lépése helyett) |
| BUCKET_FIXEDINDEX | T09 | ⌊10·A[i]⌋ edényindex, ezért 10 edény n helyett | `AllocBuckets(10)` |

## Indoklások

1. **MERGE_NOSENTINEL megfogalmazása.** Őrszem-hely nélküli L/R mellett a kiürült vágány
   olvasása címtúllépés lenne, ezért a modell megáll — pontosan a tévhit („az egyik vágány
   kiürülésekor megáll"). Az első eltérés így mindig az `Alloc` (hossz n1/n2 az n1+1/n2+1
   helyett), nem egy későbbi, bemenetfüggő lépés.
2. **PART_IFIRST lezárása.** i ← p mellett i elérheti r-et; az A[r+1] címzés és a q = r+1
   szerinti rekurzió nem ábrázolható. A modell ilyenkor kihagyja a záró cserét, és a
   levágott q = r pozícióval folytatja (a pivot a helyén marad). Az első eltérés ettől
   függetlenül mindig a beállító `SetRegister`.
3. **COUNT_FORWARD / COUNT_NOCUMUL / RADIX_UNSTABLE tűje.** Az első lépés-eltérés egy
   olvasás (`Read`), mert a bejárás sorrendje tér el; az állapot először az első `Copy`-nál
   válik ketté. A teszt a lépés-tűt (`Read`) és az állapot-csalit (az első eltérő `Copy`)
   külön ellenőrzi.
4. **MERGE_TIE_RIGHT stabilitás-csapda.** Egyenlő kulcsoknál a két `Copy` utóállapota
   azonos (az érték egyezik), ezért NEXT_STEP-csalinak alkalmatlan; a csali a MERGE_SOURCE
   válasz (FROM_R), amelyet a teszt a valódi buggy-lépés vágányából olvas ki.
5. **Miért nincs `Misconception`-bővítés.** Az `I18nBundleTest` a `Misconception.values()`
   alapján követeli meg a szövegeket; a szövegeket az S2-11 írja, másik szálon. Az új
   modellek kulcsait (`buggy.<ID>.*`) a tesztcsomag nem iterálja, így a kapu zöld marad.
6. **Miért nincs `PredictionSet`-bővítés.** A `PredictionSet.Option` `Misconception`-típusú;
   a T04–T09 csalik `Choice`-ként (lépés + modellazonosító) és vágány-válaszként állnak elő
   a valódi lépésekből. A T03 kézi `Misconception`-opciói változatlanok. A generátorok
   (S2-15, S2-16) a `SortingBuggyModels.forTopic` + `firstDifference` párosra építhetnek;
   a szintek (S2-11) a `Choice`-csaliket és a MERGE_SOURCE-válaszokat használják.
7. **Lefedettség.** A 12. fejezet tartományaiból vett mintavételezéssel (T04: n = 6–16,
   értékek 1–4 a döntetlenekért; T06: értékek 1–3 a pivot-egyezésekért; T09: n ∈ {8, 9, 11,
   12}, mert n = 10-nél a FIXEDINDEX azonos) mind a 14 modell 1000-ből 1000 seeden eltér —
   a megkövetelt modellenkénti ≥ 90% helyett 100%.

## Érvényesítés

`SortingBuggyModelsTest`: modellenként ≥ 1 eltérés 12. fejezetbeli bemeneten; témánként
1000 seeden ≥ 2 modell ≥ 90%-ban (mérve: 100%); eltérési lépéstípus = fenti táblázat;
csalik = valódi buggy-lépések (állapot-csali vagy vágány-válasz); az S2-01
`StepJudge.judgeExecute` minden modell minden eltérő játékoslépésére a modell saját
`buggy.<ID>.explain` kulcsát adja (témánkénti teszt a teljes topiklistával).
