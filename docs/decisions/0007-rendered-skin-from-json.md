# 0007 – A UI-skin a renderelt készletből, `assets/ui/skin.json`-ból töltődik

**Ellentmondás.** A spec „Tudatos kihagyások” része (spec.md:818) és az S1-10 2. elfogadási kritériuma szerint a
Scene2D skin programból épül, Pixmap-ból generált drawable-ökkel, külső skin-fájl nélkül. A v3.3-as felületszabály
(spec 9.4–9.5, spec.md:1132 és 1137; CLAUDE.md „Hang, felület, azonosítás” 4.; S1-19) szerint viszont a kezelőszervek
renderelt tárgyak: a skin a panelek és gombok helyén a készlet NinePatch-sprite-jaira hivatkozik, és a skin JSON a
tokenfájlból (`assets/ui/tokens.json`) generálódik.

**Döntés.** A későbbi, v3.3-as szabály az irányadó. A `SkinFactory` a `assets/ui/skin.json`-t tölti be a
`ui_kit@<n>x.atlas` régiói fölé (a 9-szelet régiók `split` értékkel NinePatch-ek); a JSON a `tools/art/ui_assets.py`
kimenete, kézzel nem szerkesztjük. Pixmap-ból generált drawable a skinben nincs; vektoros réteg csak a szöveg és a
fókuszgyűrű.

**Mit nem érint.** A spec.md:818 eredeti célja – nincs külső, harmadik féltől származó skin (pl. VisUI) és így
verziókompatibilitási függőség – továbbra is teljesül: a `skin.json` a saját pipeline-unk generált kimenete,
szabványos libGDX Skin JSON-formátumban.

**Következmény.** Az S1-10 2. kritériuma a v3.3-as formában értendő: „Scene2D `Skin` a renderelt UI-készletből
(`assets/ui/skin.json` + atlasz), programból generált drawable nélkül”.
