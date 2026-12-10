# assets/ui – renderelt UI-anyagkészlet (spec 9.4–9.5)

Generált fájlok, kézzel ne szerkeszd. Előállítás (bpy 5.0.1, Python 3.11):

```
python tools/art/ui_kit.py -- --out build/ui/ui_kit@3x.png --w 3600 --samples 32   # 3× render + .anchors.json
python tools/art/gate/ui_gate.py build/ui/ui_kit@3x.png assets/ui/kit              # szeletelés 3×/2×/1×, UI-kapu
python tools/art/ui_assets.py assets/ui                                             # atlaszok, skin.json, tokens.json
```

## Fájlok

| Fájl | Tartalom |
|---|---|
| `kit/<elem>@<n>x.png` (n = 1, 2, 3) | elemenként egy sprite, **premultiplikált alfa** (sRGB-ben szorozva), kontaktárnyék az alfában; a 2× és 1× lineáris fényben, területátlagolással készül a 3× renderből |
| `kit/ui_kit.json` | elem → `kind` (`sprite` / `9slice`), `state`, `size_1x` [w, h], `nine_px_1x` [bal, jobb, fent, lent] vagy `null` (1× px = tervezési u), `content_px_1x` [bal, jobb, fent, lent]: az átlátszatlan tárgy (alfa > 0,9) távolsága a sprite szélétől — a peremen csak a kontaktárnyék van, ezért a futásidő ennyivel nagyobbra rajzolja a sprite-ot a layout-téglalapnál |
| `kit/ui_gate.json` | a UI-kapu mérései (texel : pixel, premultiplikált tárolás, 9-szelet, mikrorészlet) |
| `kit/ui_kit@<n>x.atlas` + `kit/ui_kit@<n>x.png` | libGDX `TextureAtlas` sűrűségenként (egy lap, `pma: true`); a 9-szelet elemek régióján `split` van, így a `Skin` NinePatch-ként adja őket |
| `skin.json` | libGDX Skin JSON; a drawable-nevek az atlasz régiói (= az elemnevek) |
| `tokens.json` | design-tokenek (spec 9.5): `color`, `radius`, `size`, `motion`, `glass`, `font` |

Elemek (14): `panel_glass`, `panel_card`, `plaque_sector` (9-szelet); `flap_4`, `flap_7_mid`; `btn_normal`, `btn_hover`,
`btn_pressed`, `btn_disabled`; `toggle_off`, `toggle_on`; `gauge_level`; `fader_volume` (9-szelet, vízszintes
használatra: a felső/alsó beszúrás a lemez peremét rögzíti, függőlegesen csak a középső sín sávja nyúlna, ezért
alapmagasságon rajzolandó); `lamps_level`. A fókuszgyűrű és minden szöveg vektoros réteg (nincs a renderben).

## Betöltés (libGDX 1.14)

```java
int n = UiKit.density(Gdx.graphics.getBackBufferHeight());            // ceil(h / 900), 1..3
TextureAtlas atlas = new TextureAtlas(Gdx.files.internal("ui/kit/ui_kit@" + n + "x.atlas"));
Skin skin = new Skin();
skin.addRegions(atlas);                                               // az atlaszt a UiKit birtokolja
for (String f : List.of("small", "body", "heading", "title", "mono")) // a skin.json ezekre hivatkozik
    skin.add(f, font(f), BitmapFont.class);
skin.setScale(1f / n);                                                // a régiók n× pixelben vannak; 1 u = 1× px
skin.load(Gdx.files.internal("ui/skin.json"));
batch.setBlendFunction(GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA);     // premultiplikált keverés
```

A `skin.setScale` a `load` előtt kell, hogy a NinePatch-ek sarkai tervezési egységben (1× px) mérjenek.
A NinePatch közepe legfeljebb 2,0×-re nyújtható (spec 9.4); nagyobb felülethez nagyobb alapméretű render kell.

## skin.json séma

Szabványos libGDX Skin JSON (osztálynév → stílusnév → mezők):

| Osztály | Stílus | Mezők |
|---|---|---|
| `com.badlogic.gdx.graphics.Color` | `bg_depth`, `panel_base`, `text_1`, `text_2`, `text_cap`, `signal`, `key`, `ok`, `bad`, `info` | `r`, `g`, `b`, `a` (0–1; a tokenekből) |
| `…ui.Button$ButtonStyle` | `default` | `up` = `btn_normal`, `over` = `btn_hover`, `down` = `btn_pressed`, `disabled` = `btn_disabled` |
| | `toggle` | `up` = `toggle_off`, `checked` = `toggle_on`, `down` = `toggle_on` |
| `…ui.TextButton$TextButtonStyle` | `default` | a gomb-drawable-ök + `font` = `body`, `fontColor` = `text_1`, `disabledFontColor` = `text_cap` |
| `…ui.Label$LabelStyle` | `default`, `caption`, `heading`, `title`, `code` | `font` (`body` / `small` / `heading` / `title` / `mono`), `fontColor` |
| `…ui.Window$WindowStyle` | `glass`, `card` | `background` = `panel_glass` / `panel_card` (NinePatch), `titleFont`, `titleFontColor` |

A `FrostedPanel` a `panel_glass` alá a plate homályosított kivágatát rajzolja (Kawase, 4 menet; tónus
`tokens.glass.tint.dark` / `tint.light`); a matt üveg sprite-ja ezen fekszik.
