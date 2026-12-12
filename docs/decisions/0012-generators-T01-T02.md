# 0012 – T01/T02 feladatgenerátorok és tévhit-modellek

Dátum: 2026-12-12 · Állapot: elfogadva (S2-17; a T03–T09 modellek az S2-14 saját bejegyzésébe kerülnek)

## Modell-azonosítók (S2-14-nek átadva)

T01 (`codeworld.learn.EfficiencyModels`): `EFF_SHIFTS_ONLY` (összehasonlítás helyett az
eltolásokat számolja), `EFF_ALWAYS_WORST` (mindig n(n−1)/2), `EFF_OFF_BY_ONE` (mindig eggyel
többet mond; a legjobb eseten ez n-et jelent n−1 helyett).

T02 (`codeworld.learn.AsymptoticModels`): `ASY_LOGBASE` (nagyobb log-alap = gyorsabb növekedés),
`ASY_CONSTFACTOR` (azonos osztályban a nagyobb konstans = gyorsabb), `ASY_NEAREXP` (n·lg n
megelőzi n^p-t, 1 < p < 2), `ASY_LOWERTERM` (az összegről a legkisebb tag dönt).

Mindegyik `BuggyModel`: futtatható (`topic`, `misconceptionId`, `explanationKey` =
`buggy.<ID>.explain`, az S2-11 írja a szöveget hozzá). A cím- és magyarázatkulcsok a
`codeworld.learn` csomagban keletkeznek, ezért az i18n-kapu azokat az S2-11 bejegyzése után kéri.

## Döntések

| # | Döntés | Indoklás |
|---|---|---|
| 1 | T01 n₀ = 6 (az arany bemenet mérete) | a 12. fejezet T01-sora n-tartományt ad, n₀-t nem; az 0008/4 logika szerint a tankönyvi bemenet mérete |
| 2 | T02 n₀ = 2 (párméret), b = fok + esettípus + 0,5·új-eset | a T02-nek nincs tömbmérete; a pár fix 2 függvény, a nehézség az esettípusból és az újdonságból jön |
| 3 | `EFF_OFF_BY_ONE` általánosítva: igaz + 1 | a legjobb esetre vett n-et adja (n−1 + 1), másutt is pontosan egy csali |
| 4 | T01 feladatonként 2 kérdés (összehasonlítás, eltolás), `DecisionKind.EFF_COUNT` | a legrosszabb eseten az összehasonlítás = eltolás, így egy kérdésből nem jönne ki 2 csali |
| 5 | T02 referencia-trace = a helyes ítéletek hordozója (`ASYMPTOTIC-ORDER`, üres tömb) | a T02-nek nincs tömb-végrehajtása; a referencia az `AsymptoticOrder`, a trace a döntésekkel párhuzamos ítélet-jegyzetek |
| 6 | Új `DecisionKind`-ok: `EFF_COUNT`, `ASY_ORDER` (0/1/2 = lassabb/azonos/gyorsabb), `ASY_CLAIM` (0/1 = hamis/igaz) | a generált T01/T02-kérdések index-alapúak (`Task` javadoc), nem a trace-be ágyazott érték-alapúak |
| 7 | Tankönyvi kizárás: T01 `{5,2,4,6,1,3}`, T02 `(½n²−3n, n²)` | T02-pár sablonból nem is állhat elő (nincs negatív konstans); a kizárás csak kettős ellenőrzés |
| 8 | Tartalékbank: T01 3 rendezett/fordított/vegyes tömb, T02 esetenként 1 rögzített állításpár | mindegyik kézzel ellenőrizve: ≥ 2 csali minden megengedett állítás-darabszámnál |
