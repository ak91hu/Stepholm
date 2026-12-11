# -*- coding: utf-8 -*-
"""UI-anyagkapu (spec 6.6): a renderelt UI-készlet lapjából sprite-ok @3x/@2x/@1x sűrűségben, ellenőrzéssel.

Használat: python3 gate/ui_gate.py renders/ui/ui_kit@3x.png <kimeneti mappa>
- a lap mellett lévő .anchors.json adja az elemek téglalapját és 9-szelet beszúrásait (3× pixelben)
- lekicsinyítés lineáris fényben, premultiplikált alfával, területátlagolással (box; nincs túllövés, nincs glória)
- ellenőrzés: linter (a render naplójából), texelsűrűség a referencia-eszközökön, alfa-perem, 9-szelet geometria, mikrorészlet
Kimenet: <mappa>/<elem>@<n>x.png (premultiplikált), ui_kit.json (atlasz-leíró), ui_gate.json (eredmény)
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image

BU_TO_U = 39.0          # 1 render-egység = 39 u (a 64 u-s gomb pereme 1,64 egység)
PX_PER_BU_1X = 50.0     # 1× sűrűség: 50 px / egység
DEVICES = [             # (név, a játéknézet magassága fekvő helyzetben, px)
    ('Galaxy A21s', 720), ('Galaxy A35 5G', 1080), ('Galaxy Tab S10 FE', 1440),
    ('asztali 1080p', 1080), ('asztali 1440p', 1440), ('asztali 4K', 2160)]


def srgb_to_lin(c):
    return np.where(c <= 0.04045, c / 12.92, ((c + 0.055) / 1.055) ** 2.4)


def lin_to_srgb(c):
    c = np.clip(c, 0, 1)
    return np.where(c <= 0.0031308, c * 12.92, 1.055 * c ** (1 / 2.4) - 0.055)


def downscale(rgba, factor):
    """Lineáris fényben, premultiplikálva, területátlagolással; kimenet premultiplikált sRGB (8 bit)."""
    a = rgba[..., 3:4]
    lin = srgb_to_lin(rgba[..., :3]) * a
    h, w = rgba.shape[:2]
    nw, nh = max(1, round(w / factor)), max(1, round(h / factor))
    chans = []
    for ch in range(4):
        src = lin[..., ch] if ch < 3 else a[..., 0]
        im = Image.fromarray(src.astype(np.float32), mode="F").resize((nw, nh), Image.BOX)
        chans.append(np.clip(np.asarray(im), 0, None))
    out = np.stack(chans, axis=-1)
    out[..., 3] = np.clip(out[..., 3], 0, 1)
    out[..., :3] = np.minimum(out[..., :3], out[..., 3:4])        # premultiplikált: szín ≤ alfa
    return out


def to_png(prem_lin, path):
    a = prem_lin[..., 3:4]
    straight = np.where(a > 1e-6, prem_lin[..., :3] / np.maximum(a, 1e-6), 0)
    rgb = lin_to_srgb(straight) * a                                 # premultiplikált sRGB tárolás
    arr = np.concatenate([rgb, a], axis=-1)
    Image.fromarray(np.round(arr * 255).astype(np.uint8), 'RGBA').save(path, optimize=True)


def premul_file_ok(path):
    """The written PNG is premultiplied: RGB <= A (±1 LSB), and un-premultiply -> premultiply in 8 bit gives the
    stored value back (±1 LSB)."""
    px = np.asarray(Image.open(path).convert('RGBA')).astype(np.int32)
    rgb, a = px[..., :3], px[..., 3:4]
    if (rgb > a + 1).any():
        return False
    straight = np.where(a > 0, np.minimum(255, np.round(rgb * 255.0 / np.maximum(a, 1))), 0)
    back = np.round(straight * a / 255.0)
    return bool((np.abs(back - rgb) <= 1).all())


def lapvar(rgb, alpha):
    L = 0.2126 * rgb[..., 0] + 0.7152 * rgb[..., 1] + 0.0722 * rgb[..., 2]
    L = L * 255
    lap = -4 * L[1:-1, 1:-1] + L[:-2, 1:-1] + L[2:, 1:-1] + L[1:-1, :-2] + L[1:-1, 2:]
    m = alpha[1:-1, 1:-1] > 0.98
    if m.sum() < 400:
        return 0.0
    return float(np.median(np.abs(lap[m]) ** 2))


def main(sheet, outdir):
    os.makedirs(outdir, exist_ok=True)
    meta = json.load(open(sheet + '.anchors.json'))
    im = np.asarray(Image.open(sheet).convert('RGBA')).astype(np.float64) / 255.0
    ppu3 = meta['px_per_unit']
    res = dict(sheet=os.path.basename(sheet), sheet_px=meta['sheet'], lint=meta['lint'], px_per_unit_3x=ppu3, items={}, devices=[])
    atlas = {}
    for name, it in meta['items'].items():
        x, y, w, h = it['rect']
        crop = im[y:y + h, x:x + w]
        rec = dict(kind=it['kind'], state=it['state'], size3x=[w, h])
        base = dict()
        for n, f in ((3, 1.0), (2, 1.5), (1, 3.0)):
            pre = downscale(crop, f) if f != 1.0 else np.concatenate([srgb_to_lin(crop[..., :3]) * crop[..., 3:4], crop[..., 3:4]], axis=-1)
            to_png(pre, os.path.join(outdir, '%s@%dx.png' % (name, n)))
            base[n] = pre
        # alfa-perem: premultiplikált tárolás (a futásidejű bilineáris szűrés így nem ad sötét/világos peremet);
        # átlátszó pixel nem hordozhat színt
        a2 = base[2][..., 3]
        st = base[2][..., :3] / np.maximum(base[2][..., 3:4], 1e-6)
        png = np.asarray(Image.open(os.path.join(outdir, '%s@2x.png' % name))).astype(int)
        rec['color_in_transparent'] = int(((png[..., 3] == 0) & (png[..., :3].sum(axis=-1) > 0)).sum())
        rec['premul_ok'] = all(premul_file_ok(os.path.join(outdir, '%s@%dx.png' % (name, n))) for n in (1, 2, 3))
        # mikrorészlet 2×-en, átlátszatlan területen (sRGB-ben mérve)
        s2 = lin_to_srgb(st)
        rec['lapvar_med_2x'] = round(lapvar(s2, a2), 1)
        if it['nine']:
            l, r_, t, b = it['nine']
            ok = l + r_ < w * 0.9 and t + b < h * 0.9
            rec['nine_3x'] = it['nine']
            rec['nine_ok'] = bool(ok)
            rec['nine_1x'] = [int(round(v / 3)) for v in it['nine']]
        # insets of the opaque object (alpha > 0.9) inside the sprite: the transparent rim holds only the contact
        # shadow, so the runtime draws the sprite that much larger than the layout rectangle
        ys, xs = np.nonzero(crop[..., 3] > 0.9)
        content = [int(round(v / 3)) for v in (xs.min(), w - 1 - xs.max(), ys.min(), h - 1 - ys.max())]
        atlas[name] = dict(kind=it['kind'], state=it['state'], nine_px_1x=rec.get('nine_1x'), size_1x=[int(round(w / 3)), int(round(h / 3))],
                           content_px_1x=content)
        res['items'][name] = rec
    for dev, hpx in DEVICES:
        s = hpx / 900.0
        bucket = min(3, max(1, math.ceil(s - 1e-9)))
        need = BU_TO_U * s
        have = PX_PER_BU_1X * bucket
        res['devices'].append(dict(device=dev, view_h=hpx, scale=round(s, 3), bucket=bucket, texel_ratio=round(have / need, 2)))
    # kontroll: lapos, vektoros panel (egyszínű lekerekített téglalap, függőleges színátmenettel) – a mikrorészlet-mérés nullpontja
    hh, ww = 360, 600
    yy, xx = np.mgrid[0:hh, 0:ww]
    flat = np.zeros((hh, ww, 4)); flat[..., 3] = 1.0
    g = 0.18 + 0.06 * yy / hh
    flat[..., 0], flat[..., 1], flat[..., 2] = g, g * 1.05, g * 1.12
    res['control_flat_lapvar'] = round(lapvar(flat[..., :3], flat[..., 3]), 2)
    checks = dict(
        lint_ok=len(meta['lint']) == 0,
        texel_ok=all(d['texel_ratio'] >= 1.0 for d in res['devices']),
        edge_ok=all(v['color_in_transparent'] == 0 for v in res['items'].values()),
        premul_ok=all(v['premul_ok'] for v in res['items'].values()),
        nine_ok=all(v.get('nine_ok', True) for v in res['items'].values()),
        micro_ok=all(v['lapvar_med_2x'] >= 2.0 for v in res['items'].values()),
    )
    res['checks'] = checks
    res['ok'] = all(checks.values())
    json.dump(atlas, open(os.path.join(outdir, 'ui_kit.json'), 'w'), indent=1, ensure_ascii=False)
    json.dump(res, open(os.path.join(outdir, 'ui_gate.json'), 'w'), indent=1, ensure_ascii=False)
    print(json.dumps(checks))
    print('UI GATE', 'PASSED' if res['ok'] else 'FAILED', len(res['items']))
    return 0 if res['ok'] else 1


if __name__ == '__main__':
    sys.exit(main(sys.argv[1], sys.argv[2]))
