# 0011 – Menütéma (mus_menu): receptválasztás

Dátum: 2026-12-11 · Story: S2-28 · Állapot: elfogadva

## Helyzet

A spec 8A.4 a menühöz és a szektortérképhez (Szabad módprofil: minden feloldott réteg) zenét rendel,
de a 8A.3-mal szemben a menütémára nem ad receptet (hangnem, tempó, metrum, hangszerelés).
A 0008-as döntés 12. pontja ezt a story-ra bízta.

## Döntés

`tools/audio/music.py`: `MENU_MUSIC` recept, 16 ütem (A A B A, 4 + 4 + 4 + 4):

| Paraméter | Választás | Indok |
|---|---|---|
| Hangnem | F dúr (MIDI-alap 53, ión) | a 9 szektor egyike sem F-alapú, így a menü egyik szektorral sem keverhető; a dúr nyugodt, semleges fogadtatás |
| Tempó | 76 BPM | a szektorok közül a leglassabb 66 BPM (Archívum); 76-tal a menü nyugodt, de nem elalvós; 16 ütem ≈ 50,5 s hurok |
| Metrum | 4/4 | a menü nem játékhelyszín, a 6/8-os Erdő-metrumot nem másoljuk; a 4/4-es ütemrácsot a `MusicDirector` változtatás nélkül játssza le |
| L0 | pad + mélyhang (`pad_cut=1000`) | a legsötétebb szektor-szűrés (Trezor: 900) közeli értéke, meleg, visszafogott alap |
| L1 | FM-zongora osztinátó | a pengetett húr (KS) helyett: kevésbé ritmikus, kevésbé „játékos” lüktetés |
| L2 | vibrafon-dallam | a szektorok közös dallamhangszere, tehát hangzásában a játékhoz tartozik; ritka, kéttütemes motívumok |
| L3 | shaker + basszus, lábdob és seprű nélkül (`nokit`) | ütő nélküli kíséret: a menüben nincs akció, a lábdob lüktetése indokolatlan lenne |
| L4 | vonós + csillogás | a teljesség a Szabad profilban (minden feloldott réteg) is számít |

Nincs ének, beszéd, narráció (8A.2 tiltja). Minden modell a 8A.3 szintézis-magból való;
külső hangfájl nincs (8A.1). A varrat nélküli hurkot a meglévő `render_stems` adja
(lecsengés-hajtogatás, tail folding); a `Score` általánosítása (`section_bars`, `nokit`)
a 9 szektor kimenetét bitre nem változtatja (a szektor-konfigurációk nem használják az új ágakat,
a `form`-ismétlés képlete 32 ütemes formára azonos).

## Következmény

- Kimenet: `mus_menu` (5. állapot-keverék, I = −18 LUFS ± 0,5, a hangkapu zenei szabályaival),
  `assets/audio/android/mus_menu.ogg` + `assets/audio/web/mus_menu.mp3`, tétel a `provenance.json`-ban.
- `core`: `music_profiles.json` `menu`-bejegyzése (hurokhossz, ütemrács), `MusicData.menuTheme()`,
  `MusicDirector` téma-alapú konstruktora, teszt a jelzések ütemre igazítására.
- Lejátszás a felületen nem része (S2-29).
