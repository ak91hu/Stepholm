# -*- coding: utf-8 -*-
"""Hős-képernyő (példaállapot) a renderelt UI-készletből — a futásidejű kompozitálás referencia-modellje (spec 6.7).

Rétegek alulról: plate → homályosított, tónusozott kivágat a matt üveg alatt → sprite (premultiplikált, kontaktárnyékkal)
→ vektoros szöveg és fókuszgyűrű. A szöveg kontrasztját a tényleges háttéren méri, és a jegyzőkönyvbe írja.

Használat: python3 ui_hero_mock.py <plate.png> <kit mappa> <kimenet.jpg> [hu|en]
A render nem tartalmaz nyelvfüggő feliratot: a zománctábla, a műszer címkéje és minden szöveg vektoros réteg.
"""
import json
import os, sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

S = 1.6                    # px / u (2560 × 1440 vászon a 1600 × 900 u nézethez)
K = 39.0 * S / 100.0       # a @2x sprite (100 px / egység) méretezése a vászonra
import os
_FONT_DIR = os.environ.get('CODEWORLD_FONTS', os.path.join(os.path.dirname(os.path.abspath(__file__)), 'fonts'))
FONT_B = os.path.join(_FONT_DIR, 'Inter-Bold.otf')
FONT_SB = os.path.join(_FONT_DIR, 'Inter-SemiBold.otf')
FONT_R = os.path.join(_FONT_DIR, 'Inter-Regular.otf')
TEXT1, TEXT2, SIGNAL = (244, 241, 234), (205, 199, 188), (242, 178, 51)
ENAMEL, INK = (236, 232, 223), (29, 29, 31)
STR = {
    'hu': dict(plaque='RENDEZŐPÁLYAUDVAR', gauge='TUDÁSSZINT', cap='JÓSLÁS · 13. LÉPÉS', q='A kulcsot (1) a 6-ossal hasonlítjuk. Mi történik?',
               opts=['a 6-os egy hellyel jobbra gördül', 'az 1-es a 4. helyre kerül', 'az 1-es és a 6-os helyet cserél', 'a ciklus véget ér'],
               hud1='ÖSSZEHASONLÍTÁS', hud2='eddig 4, j = 5'),
    'en': dict(plaque='MARSHALLING YARD', gauge='MASTERY', cap='PREDICT · STEP 13', q='The key (1) is compared with the 6. What happens next?',
               opts=['the 6 rolls one place to the right', 'the 1 drops into position 4', 'the 1 and the 6 swap places', 'the loop ends'],
               hud1='COMPARISONS', hud2='4 so far, j = 5'),
}


def u(v):
    return int(round(v * S))


def load(kit, name):
    im = Image.open('%s/%s@2x.png' % (kit, name)).convert('RGBA')
    w, h = im.size
    return im.resize((max(1, round(w * K)), max(1, round(h * K))), Image.BOX)


def over(dst, src, x, y):
    """Premultiplikált forrás a cél fölé: out = src + dst · (1 − α)."""
    d = np.asarray(dst).astype(np.float64) / 255
    s = np.asarray(src).astype(np.float64) / 255
    h, w = s.shape[:2]
    x0, y0 = max(0, x), max(0, y)
    x1, y1 = min(d.shape[1], x + w), min(d.shape[0], y + h)
    ss = s[y0 - y:y1 - y, x0 - x:x1 - x]
    dd = d[y0:y1, x0:x1]
    dd[..., :3] = ss[..., :3] + dd[..., :3] * (1 - ss[..., 3:4])
    d[y0:y1, x0:x1] = dd
    return Image.fromarray(np.round(d * 255).astype(np.uint8), dst.mode)


def nine(src, insets, W, H):
    """NinePatch: a sarkok változatlanok, az élek és a közép nyújtva. insets = (bal, jobb, fent, lent) px."""
    l, r, t, b = insets
    w, h = src.size
    out = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    xs, ys = [0, l, w - r, w], [0, t, h - b, h]
    XS, YS = [0, l, W - r, W], [0, t, H - b, H]
    for i in range(3):
        for j in range(3):
            box = (xs[i], ys[j], xs[i + 1], ys[j + 1])
            if box[2] <= box[0] or box[3] <= box[1]:
                continue
            tw, th = XS[i + 1] - XS[i], YS[j + 1] - YS[j]
            if tw <= 0 or th <= 0:
                continue
            out.paste(src.crop(box).resize((tw, th), Image.BILINEAR), (XS[i], YS[j]))
    return out


def frost(canvas, rect, tint=0.64):
    x, y, w, h = rect
    reg = canvas.crop((x, y, x + w, y + h)).convert('RGB')
    for rad in (6, 12, 20, 28):            # négy menet: a Kawase-szűrő közelítése egymás utáni Gauss-menetekkel
        reg = reg.filter(ImageFilter.GaussianBlur(rad * S / 2))
    a = np.asarray(reg).astype(np.float64) * tint
    a[..., 2] = np.minimum(255, a[..., 2] * 1.04)
    canvas.paste(Image.fromarray(np.uint8(np.clip(a, 0, 255))), (x, y))


def rel_lum(rgb):
    c = np.asarray(rgb, dtype=np.float64) / 255
    c = np.where(c <= 0.04045, c / 12.92, ((c + 0.055) / 1.055) ** 2.4)
    return 0.2126 * c[..., 0] + 0.7152 * c[..., 1] + 0.0722 * c[..., 2]


def text(canvas, draw, xy, s, font, fill, log, shadow=True, alt=None):
    """Szöveg a valódi háttéren mért kontraszttal. alt: második színjelölt – a futásidő a nagyobb kontrasztút választja,
    ha a tervezett szín 4,5 : 1 alatt marad (renderelt tárgyon lévő felirat)."""
    x, y = xy
    bbox = draw.textbbox((x, y), s, font=font)
    bg = np.asarray(canvas.crop(bbox).convert('RGB'))
    Lb = float(np.percentile(rel_lum(bg), 90))                    # a háttér világosabb pontjaihoz mérve (szigorú)
    Lt = float(rel_lum(np.array(fill)))
    if alt is not None:
        c1 = (max(Lt, Lb) + 0.05) / (min(Lt, Lb) + 0.05)
        La = float(rel_lum(np.array(alt)))
        c2 = (max(La, Lb) + 0.05) / (min(La, Lb) + 0.05)
        if c1 < 4.5 and c2 > c1:
            fill, Lt = alt, La
    log.append(dict(text=s, contrast=round((max(Lt, Lb) + 0.05) / (min(Lt, Lb) + 0.05), 2), size_u=round(font.size / S, 1)))
    if shadow:
        draw.text((x, y + max(1, u(1))), s, font=font, fill=(0, 0, 0, 110))
    draw.text((x, y), s, font=font, fill=fill)


def main(plate, kit, out, lang='hu'):
    T = STR[lang]
    meta = json.load(open(kit + '/ui_kit.json'))
    im = Image.open(plate).convert('RGB')
    W, H = im.size
    x0 = (W - 2560) // 2
    canvas = im.crop((x0, 0, x0 + 2560, 1440)).convert('RGBA')
    log = []
    # kérdéspanel: matt üveg, NinePatch (nyújtás ≤ 2,0×)
    px, py, pw, ph = u(500), u(700), u(600), u(186)
    glass = load(kit, 'panel_glass')
    ins = [round(v * 2 * K) for v in meta['panel_glass']['nine_px_1x']]
    marg = round(0.35 * 100 * K)
    stretch = max((pw + 2 * marg) / glass.size[0], (ph + 2 * marg) / glass.size[1])
    frost(canvas, (px + u(6), py + u(6), pw - u(12), ph - u(12)))
    canvas = over(canvas, nine(glass, ins, pw + 2 * marg, ph + 2 * marg), px - marg, py - marg)
    # HUD: zománctábla, lapozós számláló, műszer, lámpasor
    pq = load(kit, 'plaque_sector')
    canvas = over(canvas, pq, u(14), u(6))
    hx, hy, hw, hh = u(292), u(10), u(250), u(104)            # kis füstüveg panel a HUD-számláló mögött
    frost(canvas, (hx + u(4), hy + u(4), hw - u(8), hh - u(8)), tint=0.48)   # világos fal előtt sötétebb füstüveg
    canvas = over(canvas, nine(glass, ins, hw + 2 * marg, hh + 2 * marg), hx - marg, hy - marg)
    fl = load(kit, 'flap_4').resize((round(load(kit, 'flap_4').size[0] * 0.78), round(load(kit, 'flap_4').size[1] * 0.78)), Image.BOX)
    canvas = over(canvas, fl, hx + u(2), hy + u(2))
    gz = load(kit, 'gauge_level')
    canvas = over(canvas, gz, u(1600 - 12) - gz.size[0], u(2))
    lm = load(kit, 'lamps_level')
    canvas = over(canvas, lm, u(1600 - 22) - lm.size[0] - gz.size[0], u(16))
    # válaszgombok (A = fókuszban: rámutatás-állapot + vektoros fókuszgyűrű)
    opts = [('A', T['opts'][0], 'btn_hover'), ('B', T['opts'][1], 'btn_normal'), ('C', T['opts'][2], 'btn_normal'), ('D', T['opts'][3], 'btn_normal')]
    bt = load(kit, 'btn_normal')
    pos = []
    for k, (lab, s, spr) in enumerate(opts):
        cx = px + u(24) + (k % 2) * u(300)
        cy = py + u(80) + (k // 2) * u(54)
        b0 = load(kit, spr)
        b = b0.resize((round(b0.size[0] * 0.72), round(b0.size[1] * 0.72)), Image.BOX)     # 46 u-s válaszgomb
        canvas = over(canvas, b, cx - b.size[0] // 2 + u(16), cy - b.size[1] // 2 + u(14))
        pos.append((cx + u(16), cy + u(14), lab, s))
    d = ImageDraw.Draw(canvas, 'RGBA')
    f_title = ImageFont.truetype(FONT_B, u(19))
    f_q = ImageFont.truetype(FONT_SB, u(17))
    f_opt = ImageFont.truetype(FONT_SB, u(14))
    f_lab = ImageFont.truetype(FONT_B, u(13))
    f_cap = ImageFont.truetype(FONT_SB, u(11))
    text(canvas, d, (px + u(26), py + u(18)), T['cap'], f_cap, SIGNAL, log)
    text(canvas, d, (px + u(26), py + u(34)), T['q'], f_q, TEXT1, log)
    # zománctábla és műszer: vektoros felirat a renderelt tárgyon
    f_pl = ImageFont.truetype(FONT_B, u(17))
    pb = d.textbbox((0, 0), T['plaque'], font=f_pl)
    pcx, pcy = u(14) + pq.size[0] / 2, u(6) + pq.size[1] / 2
    text(canvas, d, (pcx - (pb[2] - pb[0]) / 2, pcy - (pb[3] - pb[1]) / 2 - pb[1]), T['plaque'], f_pl, ENAMEL, log, shadow=False)
    f_g = ImageFont.truetype(FONT_SB, u(6.5))
    gb = d.textbbox((0, 0), T['gauge'], font=f_g)
    gcx, gcy = u(1600 - 12) - gz.size[0] / 2, u(2) + gz.size[1] / 2
    text(canvas, d, (gcx - (gb[2] - gb[0]) / 2, gcy + gz.size[1] * 0.12), T['gauge'], f_g, INK, log, shadow=False, alt=ENAMEL)
    for (cx, cy, lab, s) in pos:
        tb = d.textbbox((0, 0), lab, font=f_lab)
        d.text((cx - (tb[2] - tb[0]) / 2, cy - (tb[3] - tb[1]) / 2 - tb[1]), lab, font=f_lab, fill=(40, 26, 8))
        text(canvas, d, (cx + u(32), cy - u(10)), s, f_opt, TEXT1, log)
    fx, fy, _, _ = pos[0]
    r = u(19)
    d.ellipse((fx - r, fy - r, fx + r, fy + r), outline=SIGNAL, width=u(3))
    f_big = ImageFont.truetype(FONT_SB, u(14))
    text(canvas, d, (hx + u(92), hy + u(30)), T['hud1'], f_cap, TEXT1, log)
    text(canvas, d, (hx + u(92), hy + u(48)), T['hud2'], f_big, TEXT1, log)
    canvas.convert('RGB').save(out, quality=90)
    rep = dict(stretch_panel=round(stretch, 2), texts=log, min_contrast=min(t['contrast'] for t in log))
    json.dump(rep, open(out + '.json', 'w'), ensure_ascii=False, indent=1)
    print(json.dumps(rep, ensure_ascii=False)[:600])


if __name__ == '__main__':
    main(sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4] if len(sys.argv) > 4 else 'hu')
