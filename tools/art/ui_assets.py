# -*- coding: utf-8 -*-
"""UI kit packaging (S1-19): libGDX texture atlases per density, the Scene2D skin and the design tokens.

Usage: python tools/art/ui_assets.py [assets/ui]
Input : <ui>/kit/<element>@{1,2,3}x.png (premultiplied, from gate/ui_gate.py) and <ui>/kit/ui_kit.json
Output: <ui>/kit/ui_kit@{n}x.atlas + ui_kit@{n}x.png   (one page per density, nine-slice splits, pma: true)
        <ui>/skin.json                                 (libGDX Skin JSON; drawables = atlas regions)
        <ui>/tokens.json                               (spec 9.5 design tokens)
Plain Python 3.11 + Pillow; deterministic (fixed packing order, no timestamps).
"""
import json
import os
import sys

from PIL import Image

TOKENS = {
    "color": {
        "bg.depth": "#0E1116", "panel.base": "#1A1E24", "panel.tint": [0.62, 0.74],
        "text.1": "#F4F1EA", "text.2": "#C6C0B4", "text.cap": "#9C968A",
        "signal": "#F2B233", "key": "#7AA7FF",
        "ok": "#3FBF7F", "bad": "#E5484D", "info": "#4FB0C6"
    },
    "radius": {"button": 16, "panel": 22, "chip": 18, "card": 16},
    "size": {"button.h": {"tagas": 64, "kozepes": 56, "kompakt": 52},
             "touch.min.dp": 48, "grid": 8,
             "button.pad.x": 30, "icon.button": 64, "icon": 28, "chip.h": 36,
             "toggle": [64, 36], "slider.track": 6, "slider.knob": 28, "focus.ring": 3},
    "motion": {"step.ms": 650, "panel.ms": [220, 160], "ease": [0.2, 0, 0, 1], "metric.pop.ms": 120, "metric.pop.scale": 1.15},
    "glass": {"kawase.passes": 4, "tint.dark": 0.64, "tint.light": 0.48},
    "font": {"ui": "Inter", "code": "JetBrains Mono", "display": "Anton"}
}


def hex_color(h):
    h = h.lstrip('#')
    return dict(r=round(int(h[0:2], 16) / 255, 4), g=round(int(h[2:4], 16) / 255, 4), b=round(int(h[4:6], 16) / 255, 4), a=1)


def pack(sizes, page_w):
    """Shelf packer, tallest first; 2 px gutter. Returns positions and page size (power of two)."""
    order = sorted(sizes, key=lambda k: (-sizes[k][1], k))
    x = y = shelf = 0
    pos = {}
    for k in order:
        w, h = sizes[k]
        if x + w > page_w:
            x, y, shelf = 0, y + shelf + 2, 0
        pos[k] = (x, y)
        x += w + 2
        shelf = max(shelf, h)
    ph = 1
    while ph < y + shelf:
        ph *= 2
    return pos, ph


def build(ui_dir):
    kit = os.path.join(ui_dir, 'kit')
    meta = json.load(open(os.path.join(kit, 'ui_kit.json'), encoding='utf-8'))
    pages = {}
    for d in (1, 2, 3):
        ims = {k: Image.open(os.path.join(kit, '%s@%dx.png' % (k, d))).convert('RGBA') for k in sorted(meta)}
        sizes = {k: im.size for k, im in ims.items()}
        area = sum(w * h for w, h in sizes.values())
        pw = 256
        while pw * pw < area * 1.4 or pw < max(w for w, _ in sizes.values()):
            pw *= 2
        pos, ph = pack(sizes, pw)
        page = Image.new('RGBA', (pw, ph), (0, 0, 0, 0))
        lines = ['', 'ui_kit@%dx.png' % d, 'size: %d, %d' % (pw, ph), 'format: RGBA8888', 'filter: MipMapLinearLinear, Linear', 'repeat: none', 'pma: true']
        for k in sorted(meta):
            x, y = pos[k]
            page.paste(ims[k], (x, y))
            w, h = sizes[k]
            lines += [k, '  rotate: false', '  xy: %d, %d' % (x, y), '  size: %d, %d' % (w, h)]
            n1 = meta[k].get('nine_px_1x')
            if n1:
                s = w / meta[k]['size_1x'][0]
                l, r, t, b = [max(1, int(round(v * s))) for v in n1]
                lines.append('  split: %d, %d, %d, %d' % (l, r, t, b))
            lines += ['  orig: %d, %d' % (w, h), '  offset: 0, 0', '  index: -1']
        page.save(os.path.join(kit, 'ui_kit@%dx.png' % d), optimize=True)
        with open(os.path.join(kit, 'ui_kit@%dx.atlas' % d), 'w', encoding='utf-8', newline='\n') as f:
            f.write('\n'.join(lines) + '\n')
        pages[d] = (pw, ph)
    col = {k.replace('.', '_'): hex_color(v) for k, v in TOKENS['color'].items() if isinstance(v, str)}
    skin = {
        "com.badlogic.gdx.graphics.Color": col,
        "com.badlogic.gdx.scenes.scene2d.ui.Button$ButtonStyle": {
            "default": {"up": "btn_normal", "over": "btn_hover", "down": "btn_pressed", "disabled": "btn_disabled"},
            "toggle": {"up": "toggle_off", "checked": "toggle_on", "down": "toggle_on"}
        },
        "com.badlogic.gdx.scenes.scene2d.ui.TextButton$TextButtonStyle": {
            "default": {"up": "btn_normal", "over": "btn_hover", "down": "btn_pressed", "disabled": "btn_disabled",
                        "font": "body", "fontColor": "text_1", "disabledFontColor": "text_cap"}
        },
        "com.badlogic.gdx.scenes.scene2d.ui.Label$LabelStyle": {
            "default": {"font": "body", "fontColor": "text_1"},
            "caption": {"font": "small", "fontColor": "text_2"},
            "heading": {"font": "heading", "fontColor": "text_1"},
            "title": {"font": "title", "fontColor": "signal"},
            "code": {"font": "mono", "fontColor": "text_1"}
        },
        "com.badlogic.gdx.scenes.scene2d.ui.Window$WindowStyle": {
            "glass": {"background": "panel_glass", "titleFont": "title", "titleFontColor": "text_1"},
            "card": {"background": "panel_card", "titleFont": "body", "titleFontColor": "bg_depth"}
        }
    }
    with open(os.path.join(ui_dir, 'skin.json'), 'w', encoding='utf-8', newline='\n') as f:
        json.dump(skin, f, indent=1)
    with open(os.path.join(ui_dir, 'tokens.json'), 'w', encoding='utf-8', newline='\n') as f:
        json.dump(TOKENS, f, indent=1, ensure_ascii=False)
    print('UI_ASSETS atlases', json.dumps(pages), 'elements', len(meta))


if __name__ == '__main__':
    build(sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__)))), 'assets', 'ui'))
