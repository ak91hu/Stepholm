# 0036 – Nyugodt háttérzene, lágy jelzések, számtáblák a konténereken

Dátum: 2026-12-17 · Állapot: elfogadva (a felhasználó kérése)

## Kérés
„Ellenőrizd, hogy az alakzatokon lévő szöveg olvasható legyen! A hanghatásokat is ellenőrizd, és legyen egy lágy,
mindfulness for learning stílusú zene halk hangerőn a háttérben! A beállításokban ez is legyen kikapcsolható!”

## Szöveg az alakzatokon
Mérés (VisualProbe, alkonyi fényállapot `@w1`): a vektoros szövegek mind ≥ 4,5 : 1, de a konténerekre **festett**
számokat a kontrasztkapu nem méri. Ezek alkonyatkor a sárga (4-es, sötét festék), a türkiz és a zöld konténeren
alig olvashatók; a vödrök 0–9 festett számai sem.

- Minden konténer (vágány, mellékvágány, daru, mozgás és csere közben is) sötét számtáblát kap a festett szám fölött,
  vektoros számmal. A tábla helye a renderekből mért festés-középpont (`LayeredCompositor` `*_STENCIL_*` táblái),
  így a festett szám nem lóg ki alóla. A 9-nél nagyobb értékek és a törtek eddig is ilyen táblát kaptak.
- A vödrök számai ugyanígy táblát kapnak; a gyakorlópályán és a Kihívásban is megjelennek (eddig csak a pályán).
- Az absztrakt tömbsáv egy betűméretet használ a legszélesebb értékhez, margóval (a kétjegyű számok nem érnek a cellafalhoz).
- A fa-nézet forgatás-felirata lejjebb került, nem ér a panel keretéhez.

## Hanghatások (spec 8.2)
Ellenőrzés: a 26 UI-jel kattanásmentes, a csúcsok −8 … −14 dBFS között, egymáshoz illő szinten. Két gond volt:
1. A négyszög- és fűrészhullámú jelek (kattintás, vissza, hiba, hibás jóslás, szintvége-fanfár) éles, „8 bites”
   hangzásúak; a nyugodt zene mellett zavarók, a hibás jóslás berregése büntetőnek hat (vö. 8A: nincs büntető jelzés).
2. A `budget_warning` (Kihívás, a keret 80%-a) nem szólt sehol.

Eltérés a spec 8.2-től: minden SQUARE és SAW szegmens TRIANGLE lett; frekvencia, hossz, burkoló, vibrato és hangerő
változatlan. A `budget_warning` a Kihívásban egyszer megszólal, amikor a súlyozott költség eléri a keret 80%-át.

## Zene (spec 8A.3–8A.4)
A szektorzenék és a menütéma hangszerelése nyugodt, tanulást kísérő stílusú lett (`tools/audio/music.py`):
nincs lábdob, seprű és shaker; az L1 pulzus lassú arpeggio (4/4-ben félhangok, 6/8-ban ütésenként egy hang),
az L2 dallam ritka és hosszú hangú, az L3 ritmusréteg helyén puha mélyhang és két ütemenként egy lélegzetszerű
zajhullám; hosszabb terem (T60 2,6 s), több zengetés. A tempó, a metrum, a 32 ütemes hurok és a zenei motor
ütemrácsa változatlan, így a `music_profiles.json` és a MusicDirector is. A hangkapu (−18 LUFS, ≤ −1 dBTP, varrat,
állapotlépcsők) minden szektorra zöld. Mérés (Diszpécserközpont, 5. állapot): hangindítás 3,0 → 0,8 / s,
4 kHz feletti energia 9,6% → 2,2%.

## Halk szint és kapcsoló
- `Services.MUSIC_LEVEL = 0,45`: a zenebusz a hangerő 45%-án szól (kb. −7 dB a hanghatások alatt).
- Beállítások → „Háttérzene: be/ki” (`settings.music`), alapból be; a mentési kódba is bekerül. Kikapcsolva csak a zene
  (és vele a zenei jelzések) hallgat el; a hanghatások és a helyszín ambiense a hangerőt követik
  (`MusicEngine.setAmbienceVolume`, a weben külön gain-csomópont).
