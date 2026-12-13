# 0010 – Egyetlen, folytatható teljes render a 2–4. sprint látványához (A2, A3, A4)

**Kérés.** A felhasználó a 2., 3. és 4. sprint minden renderelt assetjét egyetlen hosszú, teljes minőségű futásban kéri
(a gépen 6 GB RAM, csak CPU-s Cycles; a futást ő indítja külön PowerShell-ablakban). Következmények a sprint-protokollra:
az S2, S3 és S4 sprint-kapuja (A-sáv) csak e render után zárható; a `sprint/3` ág a `sprint/2`-ből ágazik el még a
`main`-be olvasztás előtt (az S3/S4 jelenet-szkriptjei már a `sprint/2` ágon vannak), a képek a render végén kerülnek
a megfelelő sprint commitjaiba.

**Belépési pont.** `tools/art/build_all.py` (régió-nyilvántartás: `tools/art/sectors.py`, közös pipeline:
`tools/art/artkit.py`). Minden plate-csík, plate és sprite elkészülte után megmarad (`build/art/<dir>/tiles`,
`build/art/state`, `assets/...`); újraindításkor a kész tételeket kihagyja, ha a jelenet-szkriptek hash-e és a
renderbeállítás egyezik. Szektor-világonként külön gyermekfolyamat (a memória a jobok között felszabadul), időbélyeges
sorok és ETA, tételenkénti idő a `build/art/times.json` `items` kulcsában. A végén sprite-indexek, `assets/manifest.json`
(az S1 sín- és UI-bejegyzések változatlan fájlnál érintetlenek) és a kapu (`tools/art/gate/gate_s2s4.py` →
`docs/art/gate-S2.md`, `gate-S3.md`, `gate-S4.md`).

## Eltérések a story-któl (S2-25, S2-26, S2-27)

1. **Egy közös rendezés-variáns plate (`rail_sort_w{1..5}`) a külön `rail_sidings_*` és `rail_buckets_*` helyett.**
   A mellékvágányok (L, R) a fővágány mögötti, támfalas töltésen futnak (3 m-rel magasabban, így a fővágány konténerei
   nem takarják őket), a tíz edény (0–9 stencilű konténeres gyűjtőteknő) a fővágány előtti betonon áll – egy képen fér
   el mindkettő a 16:9 akció-biztos területen. Megtakarítás: 5 pályaudvar-plate ≈ 3,8 h. A kamera, a fővágány és a
   kocsik azonosak a `rail_game`-mel, így az S1 `slot*`, `key*`, `crane*` sprite-jai erre a plate-re is ráillenek.
2. **`tools/art/rail_sort.py --variant sort|menu` a `railyard.py --layout ...` helyett, és `build_all.py` a
   `build_rail.py --variant ...` helyett.** A `railyard.py` és a `build_rail.py` hash-e bélyegzi az S1 assetjeit a
   manifestben; ezeket nem módosítjuk, a variánsok importálják őket.
3. **Edények:** az üres edény (0. töltöttség) a plate része; sprite-ok csak a `bin{0..9}_f{1..4}` töltetek
   (kartondobozok és jutazsákok, edényenként és fokonként determinisztikus elrendezés).

## Sprite-készletek (adatvezérelt: `sectors.sprite_specs`; új tétel felvétele csak az újat rendereli)

| Szektor | Sprite-ok világonként | Indoklás |
|---|---|---|
| Rendezőpályaudvar-variáns | `sid{L,R}{1..5}_v{1..8}` (80), `sid{L,R}{1..5}_inf` (10), `bin{0..9}_f{1..4}` (40) | L és R legfeljebb 4 elem + ∞ őrszem: 5 hely vágányonként; az őrszem n₁+1-nél áll, ezért minden helyen kell. A leszámláló B tömbje az L1–L5, R1–R5 sort egy 10 cellás tömbként használja; hosszabb tömböt a gdx `PlateLayout` skáláz. |
| Szektortérkép | `dome_s{2..9}` (8, világ nélkül) | Az 1. szektor sosem zárolt; a búra külön sprite, hogy feloldáskor felemelkedhessen (S03). |
| Diszpécserközpont | `bulb_p{1..15}`, `glow_p{1..15}` (additív fénypassz), `card_c{1..15}` | 4 szintes fa = 15 foglalat, 15 cellás rangsor (T11 n ≤ 15, T12 n ≤ 15). A kulcsok vektoros feliratok az üres zománctáblákon és hívókártyákon. A glow a lámpa fénye a táblán, csak a saját fényével renderelve (emissziós passz, spec 13). |
| Raktárváros | `sentinel_b0`, `crate_b{1..12}` | 12 memóriacella (T14 kapacitás ≤ 12, T16 m ≤ 12, T17 ≤ 12 csúcs) + őrszem-hely; a mutatók (next, prev, gyerek, testvér) a gdx vektoros nyilai a horog-horgonyok között. |
| Postahivatal | `letter_counter`, `letter_c{0..12}`, `chain_c{0..12}_d{1..3}`, `deleted_c{0..12}`, `cover_c{0..12}` | m ≤ 13 (T19: 5–13, T21: 7–13). Láncolásnál a rekesz levele a lánc feje, alatta 3 függő láncszem; hosszabb láncnál vektoros „+n” jelvény. A törölt-jelölő (nyílt címzés) és a nem használt rekesz fedele külön sprite. |

Világállapotok: a beltéri szektorok mind az 5 világban saját sprite-ot kapnak (a fény jellege állapotonként más). A
rendezés-variánsnál a 2. (reggel) világ a 3. (nappal) sprite-jait használja (spec 13: „a sprite-ok közösek, ha a fény
engedi”; a nap iránya azonos, a magassága 8° és 16°): 520 sprite 650 helyett.

## Spec-kétértelműségek és döntések

- **Kulcsok a renderben:** a pályaudvar konténerein a szám stencil marad (S1-gyel azonos), a többi szektorban a kulcs
  vektoros réteg (üres tábla / boríték / címke + horgony a sprite JSON-jában) – így tetszőleges kulcs megjeleníthető,
  és a renderben nincs nyelvfüggő felirat. Rekesz- és cellaindexek (0–12, 1–15, 0–9) számként a renderben vannak.
- **Kapacitások a generátoroknak (algo/content):** kupac ≤ 15 elem (T10 beszúrás-sorozat ezen belül marad); az
  edényrendezés fizikai nézete 10 edény (T09 n = 11–12 esetén a további edények csak a vektoros edénynézetben); a
  memória ≤ 12 cella; a hasítótábla m ≤ 13.
- **Főmenü:** a spec 13.1 menükamerája (S1-ével azonos); a konténersor a kép bal felén van, a bal oldali sötétített
  panelterület (`panel_area`) és a konténerek tervezési koordinátái az anchors-JSON-ban – a gdx dönti el a panelek
  áttetszőségét.
- **Dioráma:** a kamerát hátrébb húztuk, hogy mind a 9 címkehorgony a 4:3 kivágásban is a képen belül legyen; a
  modellasztal köré szoba került (vakolt fal, lambéria, parketta), hogy a háttér ne üres sötét legyen.
- **Raktárváros, 1. állapot:** a „por a fénysávban” egy magas ablakon beeső napfény-sáv térfogati porral (égbolt-réteg:
  a sprite-okon és a maszkon nem szerepel).

## Becsült renderidő

A becslés az S1 mért idejeiből (pályaudvar-plate 1630–2090 s, 1. világ talajköddel 6204 s, sprite ≈ 52 s) és a
próbarenderekből (pixel × minta arányban skálázva) készült; a tényleges idő a `docs/art/gate-S*.md` táblázataiba kerül.
Részletek a futtatási útmutatóban (`build_all.py -- --plan` kiírja a hátralévő jobokat és az ETA-t).
