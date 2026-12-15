# -*- coding: utf-8 -*-
"""A Stepholm logója és minden belőle készülő ikon, egyetlen alakzatleírásból (determinisztikus, Pillow).

A jel egy lépcsőzetes vágányvonal két állomással: S kezdőbetű, sín és lépésről lépésre haladó út egyszerre.

Használat: python tools/art/logo.py
Kimenet: web/src/main/webapp/{icon.svg,icon-maskable.svg,favicon.ico,icons/*.png,assets/startup-logo.png},
assets/ui/logo.png, android/src/main/res/{drawable/ic_launcher_foreground.xml}, docs/media/{logo.svg,banner.jpg},
web/src/main/webapp/icons/social.jpg
"""
import os

from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
WEB = os.path.join(ROOT, 'web', 'src', 'main', 'webapp')
FONTS = os.path.join(ROOT, 'tools', 'art', 'fonts')
AMBER, DARK = '#f2b544', '#14110d'
BOX = 512
STROKE, NODE, HOLE, BEND = 50, 46, 19, 40
# az S törtvonala a jobb felső állomástól a bal alsóig
PATH = [(366, 136), (170, 136), (170, 256), (342, 256), (342, 376), (146, 376)]


def bends():
    """A törtvonal szakaszai lekerekített sarkokkal: (kezdőpont, [(sarok előtt, sarok, sarok után)], végpont)."""
    out = []
    for a, b, c in zip(PATH, PATH[1:], PATH[2:]):
        def toward(p, q):
            d = max(abs(q[0] - p[0]), abs(q[1] - p[1]))
            return (p[0] + (q[0] - p[0]) * BEND / d, p[1] + (q[1] - p[1]) * BEND / d)
        out.append((toward(b, a), b, toward(b, c)))
    return PATH[0], out, PATH[-1]


def svg_path():
    start, corners, end = bends()
    s = 'M%g,%g' % start
    for p, q, r in corners:
        s += ' L%g,%g Q%g,%g %g,%g' % (p + q + r)
    return s + ' L%g,%g' % end


def svg(radius, scale=1.0, background=True):
    k = BOX * (1 - scale) / 2
    nodes = ''.join('<circle cx="%g" cy="%g" r="%d" fill="%s"/><circle cx="%g" cy="%g" r="%d" fill="%s"/>'
                    % (x, y, NODE, AMBER, x, y, HOLE, DARK) for x, y in (PATH[0], PATH[-1]))
    return ('<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512" role="img" aria-label="Stepholm">\n'
            + ('  <rect width="512" height="512" rx="%d" fill="%s"/>\n' % (radius, DARK) if background else '')
            + '  <g transform="translate(%g %g) scale(%g)">\n' % (k, k, scale)
            + '    <path d="%s" fill="none" stroke="%s" stroke-width="%d"/>\n' % (svg_path(), AMBER, STROKE)
            + '    %s\n  </g>\n</svg>\n' % nodes)


def png(size, radius=112, scale=1.0, background=True):
    """Raszter a négyszeres méretből kicsinyítve."""
    n = max(size * 4, 1024)
    f = n / BOX
    im = Image.new('RGBA', (n, n), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    if background:
        d.rounded_rectangle((0, 0, n - 1, n - 1), radius * f, fill=DARK)
    k = BOX * (1 - scale) / 2

    def at(p):
        return ((p[0] * scale + k) * f, (p[1] * scale + k) * f)

    def dot(p, r, colour):
        x, y = at(p)
        r *= scale * f
        d.ellipse((x - r, y - r, x + r, y + r), fill=colour)

    start, corners, end = bends()
    pts = [start]
    for p, q, r in corners:
        for i in range(33):
            t = i / 32
            pts.append(tuple((1 - t) ** 2 * p[j] + 2 * t * (1 - t) * q[j] + t * t * r[j] for j in (0, 1)))
    pts.append(end)
    for a, b in zip(pts, pts[1:]):
        steps = max(1, int(max(abs(a[0] - b[0]), abs(a[1] - b[1])) * scale * f / 2))
        for i in range(steps + 1):
            dot((a[0] + (b[0] - a[0]) * i / steps, a[1] + (b[1] - a[1]) * i / steps), STROKE / 2, AMBER)
    for p in (start, end):
        dot(p, NODE, AMBER)
        dot(p, HOLE, DARK)
    return im.resize((size, size), Image.LANCZOS)


def android():
    """Az adaptív ikon előtere: 108 dp vászon, a jel a középső 66 dp-s biztonsági körben."""
    scale = 0.6
    k = BOX * (1 - scale) / 2

    def circle(p, r, colour):
        x, y = p
        return ('        <path android:fillColor="%s" android:pathData="M%g,%ga%d,%d 0,1 0,%d 0a%d,%d 0,1 0,-%d 0z" />\n'
                % (colour, x - r, y, r, r, 2 * r, r, r, 2 * r))
    return ('<?xml version="1.0" encoding="utf-8"?>\n<!-- tools/art/logo.py -->\n'
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            '    android:width="108dp"\n    android:height="108dp"\n'
            '    android:viewportWidth="512"\n    android:viewportHeight="512">\n'
            '    <group android:scaleX="%g" android:scaleY="%g" android:translateX="%g" android:translateY="%g">\n'
            '        <path android:strokeColor="%s" android:strokeWidth="%d" android:pathData="%s" />\n'
            % (scale, scale, k, k, AMBER.upper(), STROKE, svg_path())
            + ''.join(circle(p, NODE, AMBER.upper()) + circle(p, HOLE, DARK.upper()) for p in (PATH[0], PATH[-1]))
            + '    </group>\n</vector>\n')


def banner(w, h, plate, logo, title, tag, crop_y, right):
    """A README és a közösségi előnézet képe: valódi háttérrender, rajta a jel és a név."""
    src = Image.open(os.path.join(ROOT, 'assets', 'plates', plate)).convert('RGB')
    sh = int(src.width * h / w)
    top = int((src.height - sh) * crop_y)
    im = src.crop((0, top, src.width, top + sh)).resize((w, h), Image.LANCZOS)
    d = ImageDraw.Draw(im)
    big = ImageFont.truetype(os.path.join(FONTS, 'Anton-Regular.ttf'), title)
    small = ImageFont.truetype(os.path.join(FONTS, 'Inter-SemiBold.otf'), tag)
    lines = ('Algorithms, one step at a time', 'Algoritmusok lépésről lépésre')
    x = w - right - logo
    y = int(h * 0.12)
    im.paste(png(logo), (w - right - logo, y), png(logo))
    d.text((x - logo * 0.25, y + logo / 2), 'STEPHOLM', font=big, fill='#f7eedd', anchor='rm')
    for i, line in enumerate(lines):
        d.text((w - right, y + logo + tag * (0.9 + 1.5 * i)), line, font=small, fill=AMBER if i == 0 else '#d8ccb6', anchor='ra')
    return im


def write(path, text):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        f.write(text)


def main():
    media = os.path.join(ROOT, 'docs', 'media')
    icons = os.path.join(WEB, 'icons')
    for d in (media, icons):
        os.makedirs(d, exist_ok=True)
    write(os.path.join(WEB, 'icon.svg'), svg(112))
    write(os.path.join(WEB, 'icon-maskable.svg'), svg(0, 0.8))
    write(os.path.join(media, 'logo.svg'), svg(112))
    write(os.path.join(ROOT, 'android', 'src', 'main', 'res', 'drawable', 'ic_launcher_foreground.xml'), android())
    for size in (192, 512):
        png(size).save(os.path.join(icons, 'icon-%d.png' % size), optimize=True)
        png(size, 0, 0.8).save(os.path.join(icons, 'maskable-%d.png' % size), optimize=True)
    png(180, 0, 0.9).convert('RGB').save(os.path.join(icons, 'apple-touch-icon.png'), optimize=True)
    sizes = (16, 32, 48)
    frames = [png(s) for s in sizes]
    frames[-1].save(os.path.join(WEB, 'favicon.ico'), sizes=[(s, s) for s in sizes], append_images=frames[:-1])
    png(64).save(os.path.join(WEB, 'assets', 'startup-logo.png'), optimize=True)
    png(256).save(os.path.join(ROOT, 'assets', 'ui', 'logo.png'), optimize=True)
    night = 'rail/rail_menu_w5_high.jpg'
    banner(1600, 640, night, 112, 104, 30, 0.55, 70).save(os.path.join(media, 'banner.jpg'), quality=88, optimize=True)
    banner(1200, 630, night, 92, 84, 26, 0.5, 50).save(os.path.join(icons, 'social.jpg'), quality=85, optimize=True)


if __name__ == '__main__':
    main()
