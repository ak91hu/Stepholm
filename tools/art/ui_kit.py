# -*- coding: utf-8 -*-
"""Fotoreál UI-anyagkészlet (spec 6.8): fizikai anyagokból renderelt felületelemek, átlátszó háttérrel,
árnyékfogó síkkal (puha kontaktárnyék az alfában), 3× sűrűségen; a 2× és 1× ebből a UI-kapu készíti
(gate/ui_gate.py: területátlagolás lineáris fényben, premultiplikált alfával).

Használat: <bpy-python> ui_kit.py -- --out renders/ui/ui_kit@3x.png [--samples 32] [--w 3600]
Kimenet: a lap PNG-je (RGBA) és <out>.anchors.json: elemenként pixeltéglalap és 9-szelet beszúrás.
"""
import argparse
import json
import math
import os
import sys
import time
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from lib3d import (FONT_ANTON, FONT_INTER_B, area, box, camera, cyl, lint, mat_metal, mat_paper, mat_simple,
                   mat_thin_glass, plane, render, render_setup, render_tiled, reset, rod, sphere, srgb, text, torus,
                   world_color)
from lib3d import _nodes, _noise, _ramp, _mix, _bump

argv = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else []
ap = argparse.ArgumentParser()
ap.add_argument('--out', default='renders/ui/ui_kit@3x.png')
ap.add_argument('--samples', type=int, default=32)
ap.add_argument('--w', type=int, default=3600)
ap.add_argument('--border', default='', help='x0,y0,x1,y1 (0–1) – csak próbarenderhez')
ap.add_argument('--anchors-only', action='store_true',
                help='only rewrite <out>.anchors.json (nine-slice metadata change, same geometry and sheet)')
a = ap.parse_args(argv)
a.out = os.path.abspath(a.out)

SHEET_W, SHEET_H = 24.0, 15.0
reset()
ITEMS = {}


def reg(name, cx, cy, w, h, margin=0.35, nine=None, kind='sprite', state=None):
    ITEMS[name] = dict(cx=cx, cy=cy, w=w, h=h, margin=margin, nine=nine, kind=kind, state=state)


# ---------------------------------------------------------------- anyagok
def mat_frosted(name, tint='#e9f0f3', rough=0.3):
    m, nt, bsdf = _nodes(name)
    bsdf.inputs['Base Color'].default_value = srgb(tint)
    bsdf.inputs['Transmission Weight'].default_value = 1.0
    bsdf.inputs['IOR'].default_value = 1.5
    nz, tc = _noise(nt, 140, 4, 0.5)
    wv = nt.nodes.new('ShaderNodeTexWave'); wv.inputs['Scale'].default_value = 60; wv.inputs['Distortion'].default_value = 14
    wv.inputs['Detail'].default_value = 6
    nt.links.new(tc.outputs['Object'], wv.inputs['Vector'])
    mx = nt.nodes.new('ShaderNodeMath'); mx.operation = 'MAXIMUM'
    nt.links.new(nz.outputs['Fac'], mx.inputs[0]); nt.links.new(wv.outputs['Fac'], mx.inputs[1])
    r = _ramp(nt, mx.outputs[0], 0.55, 0.95, (rough - 0.04, 0, 0, 1), (rough + 0.16, 0, 0, 1))   # mikrokarcok
    sep = nt.nodes.new('ShaderNodeSeparateColor'); nt.links.new(r.outputs[0], sep.inputs[0])
    nt.links.new(sep.outputs[0], bsdf.inputs['Roughness'])
    return m


def mat_enamel(name, hexcolor, chips=0.0):
    m, nt, bsdf = _nodes(name)
    bsdf.inputs['Roughness'].default_value = 0.16
    bsdf.inputs['Coat Weight'].default_value = 1.0
    bsdf.inputs['Coat Roughness'].default_value = 0.06
    nz, tc = _noise(nt, 18, 10, 0.62)
    if chips > 0:
        cm = _ramp(nt, nz.outputs['Fac'], 0.72 - chips * 0.1, 0.74 - chips * 0.1)
        col = _mix(nt, cm.outputs[0], srgb(hexcolor), srgb('#3b3833'))
        nt.links.new(col, bsdf.inputs['Base Color'])
    else:
        fine = _ramp(nt, nz.outputs['Fac'], 0.2, 0.8, srgb(hexcolor), tuple(min(1, c * 1.08) for c in srgb(hexcolor)[:3]) + (1,))
        nt.links.new(fine.outputs[0], bsdf.inputs['Base Color'])
    nz3, _ = _noise(nt, 45, 6, 0.6)                        # zománc-narancsbőr: 2× sűrűségen 2–3 px-es jegyek
    bn = _bump(nt, nz3.outputs['Fac'], 0.2, 0.008)
    nt.links.new(bn, bsdf.inputs['Normal'])
    nt.links.new(bn, bsdf.inputs['Coat Normal'])          # a lakkréteg is hullámos, nem tükörsima
    return m


def mat_satin(name, hexcolor, rough=0.4, coat=0.0, var=0.06, bump=0.06):
    """Selyemfényű festék/műanyag: finom szín- és érdesség-ingadozás + mikrodombor (nincs tökéletesen sík felület)."""
    m, nt, bsdf = _nodes(name)
    nz, tc = _noise(nt, 50, 8, 0.62)                       # 2× sűrűségen is látható mikrodombor
    nz2, _ = _noise(nt, 9, 4, 0.5)
    c0 = srgb(hexcolor)
    hi = tuple(min(1, c * (1 + var)) for c in c0[:3]) + (1,)
    lo = tuple(c * (1 - var) for c in c0[:3]) + (1,)
    col = _ramp(nt, nz2.outputs['Fac'], 0.3, 0.7, lo, hi)
    nt.links.new(col.outputs[0], bsdf.inputs['Base Color'])
    r = _ramp(nt, nz.outputs['Fac'], 0.35, 0.75, (rough * 0.85, 0, 0, 1), (min(1, rough * 1.2), 0, 0, 1))
    sep = nt.nodes.new('ShaderNodeSeparateColor'); nt.links.new(r.outputs[0], sep.inputs[0])
    nt.links.new(sep.outputs[0], bsdf.inputs['Roughness'])
    if coat:
        bsdf.inputs['Coat Weight'].default_value = coat
        bsdf.inputs['Coat Roughness'].default_value = 0.08
    bn = _bump(nt, nz.outputs['Fac'], min(1.0, bump * 4), 0.01)
    nt.links.new(bn, bsdf.inputs['Normal'])
    if coat:
        nt.links.new(bn, bsdf.inputs['Coat Normal'])
    return m


ALU = mat_metal('brushed_alu', '#c6c9ce', rough=0.26, aniso=0.65, scale=40)
BRASS = mat_metal('brass', '#c3a264', rough=0.2, aniso=0.45, scale=36)   # fine brushed brass, no blotchy tarnish
STEEL = mat_metal('steel', '#9ca1a7', rough=0.34, scale=8)
GLASS = mat_frosted('frosted_glass')
CLEAR = mat_thin_glass('clear_glass', rough=0.02)
PAPER = mat_paper('card', '#efe7d3', fibers=0.22)
ENAMEL_BLUE = mat_enamel('enamel_blue', '#1f3a68', chips=0.35)
ENAMEL_WHITE = mat_enamel('enamel_white', '#ece8df')
CAP = mat_enamel('cap_amber', '#e0a040')
CAP_OFF = mat_satin('cap_disabled', '#8a8780', rough=0.62, var=0.06, bump=0.06)
HOVER = mat_simple('hover_ring', '#ffd08a', rough=0.3, emission='#ffc56a', strength=4.0)
BLACK = mat_satin('black_paint', '#2f3033', rough=0.46, var=0.12, bump=0.08)
BAKELITE = mat_satin('bakelite', '#3a2a20', rough=0.24, coat=0.7, var=0.1)
FLAP = mat_satin('flap_cream', '#e9e2cf', rough=0.34, var=0.05, bump=0.07)
INK = mat_satin('ink', '#1d1d1f', rough=0.5, var=0.1, bump=0.03)
RED = mat_simple('needle_red', '#b8322a', rough=0.38)
RUBBER = mat_satin('rubber', '#2d2d2d', rough=0.78, var=0.08, bump=0.1)
LAMP_ON = mat_simple('lamp_on', '#f2b233', rough=0.2, emission='#ff9f2e', strength=2.2)
LAMP_OFF = mat_enamel('lamp_off', '#6b5a3a')
DIAL = mat_paper('dial', '#ece6d6', fibers=0.06)


def screw(x, y, z, r=0.09):
    cyl('screw', r, 0.05, (x, y, z), STEEL, verts=24, bevel=0.015)
    box('slot', (r * 1.6, r * 0.28, 0.02), (x, y, z + 0.022), BLACK, bevel=0.004, rot=(0, 0, 0.6))


# ---------------------------------------------------------------- 1. matt üveg panel (9-szelet)
def glass_panel(cx, cy, w, h):
    fw, fz = 0.2, 0.16
    for (dx, dy, sx, sy) in ((0, h / 2 - fw / 2, w, fw), (0, -h / 2 + fw / 2, w, fw), (-w / 2 + fw / 2, 0, fw, h - 2 * fw), (w / 2 - fw / 2, 0, fw, h - 2 * fw)):
        box('frame', (sx, sy, fz), (cx + dx, cy + dy, fz / 2), ALU, bevel=0.035, seg=3)
    g = box('glass', (w - 2 * fw + 0.04, h - 2 * fw + 0.04, 0.08), (cx, cy, 0.06), GLASS, bevel=0.012)
    g.visible_shadow = False          # az üveg nem vet tömör árnyékot; a játékban a plate homályosított képe látszik át
    for sx in (-1, 1):
        for sy in (-1, 1):
            screw(cx + sx * (w / 2 - fw / 2), cy + sy * (h / 2 - fw / 2), fz + 0.01)
    reg('panel_glass', cx, cy, w, h, nine=[fw + 0.18] * 4, kind='9slice')


# ---------------------------------------------------------------- 2. papírkártya csipesszel
def paper_card(cx, cy, w, h):
    box('card', (w, h, 0.012), (cx, cy, 0.008), PAPER, bevel=0.004)
    box('card2', (w * 0.98, h * 0.98, 0.012), (cx + 0.05, cy - 0.06, 0.003), PAPER, bevel=0.004, rot=(0, 0, 0.012))
    # the binder clip sits in the top-left corner patch, so nine-slice stretching never distorts it
    kx = cx - w / 2 + 0.62
    box('clip_back', (0.8, 0.5, 0.05), (kx, cy + h / 2 - 0.12, 0.05), BLACK, bevel=0.02)
    box('clip_front', (0.8, 0.38, 0.04), (kx, cy + h / 2 - 0.15, 0.1), BLACK, bevel=0.02, rot=(-0.12, 0, 0))
    for sx in (-1, 1):
        rod('clip_wire', (kx + sx * 0.28, cy + h / 2 + 0.05, 0.14), (kx + sx * 0.2, cy + h / 2 - 0.45, 0.15), 0.025, STEEL)
    for i in range(5):
        box('rule', (w * 0.78, 0.012, 0.002), (cx, cy + h / 2 - 0.9 - i * 0.48, 0.016), mat_simple('rule%d' % i, '#9fb3c8', rough=0.8), bevel=0)
    reg('panel_card', cx, cy, w + 0.2, h + 0.4, nine=[1.15, 0.4, 0.62, 0.4], kind='9slice')


# ---------------------------------------------------------------- 3. zománctábla (szektorfelirat)
def plaque(cx, cy, w, h):
    box('plaque', (w, h, 0.06), (cx, cy, 0.03), ENAMEL_BLUE, bevel=0.12, seg=4)
    box('rim', (w - 0.22, h - 0.22, 0.01), (cx, cy, 0.064), ENAMEL_WHITE, bevel=0.06, seg=3)
    box('inner', (w - 0.34, h - 0.34, 0.012), (cx, cy, 0.068), ENAMEL_BLUE, bevel=0.05, seg=3)
    # a felirat nyelvfüggő, ezért nem része a rendernek: futásidőben vektoros (MSDF) réteg kerül a zománcmezőre
    for sx in (-1, 1):
        sphere('rivet', 0.07, (cx + sx * (w / 2 - 0.11), cy, 0.07), BRASS)
    # the 0.6-unit middle band (plain blue enamel) gives the plaque room to grow to the 100 u HUD sign height
    reg('plaque_sector', cx, cy, w, h, nine=[0.3, 0.3, 0.45, 0.45], kind='9slice')


# ---------------------------------------------------------------- 4. gombok négy állapotban
def button(cx, cy, state):
    cyl('bezel', 0.82, 0.14, (cx, cy, 0.07), BRASS, verts=64, bevel=0.04, seg=3)
    cyl('well', 0.66, 0.1, (cx, cy, 0.1), BLACK, verts=64, bevel=0.01)
    hz = {'normal': 0.2, 'hover': 0.2, 'pressed': 0.13, 'disabled': 0.2}[state]
    cyl('cap', 0.58, hz, (cx, cy, hz / 2 + 0.04), CAP_OFF if state == 'disabled' else CAP, verts=64, bevel=0.07, seg=4)
    if state == 'hover':
        torus('led', 0.62, 0.025, (cx, cy, 0.15), HOVER)
    reg('btn_' + state, cx, cy, 1.7, 1.7, margin=0.3, kind='sprite', state=state)


# ---------------------------------------------------------------- 5. kapcsoló (be/ki)
def toggle(cx, cy, on):
    box('tplate', (1.4, 2.2, 0.05), (cx, cy, 0.025), BRASS, bevel=0.06, seg=3)
    for sy in (-1, 1):
        screw(cx, cy + sy * 0.85, 0.06, 0.07)
    cyl('tnut', 0.28, 0.12, (cx, cy, 0.1), STEEL, verts=6, bevel=0.02)
    ang = 0.45 if on else -0.45
    L = 0.75
    tip = (cx, cy + math.sin(ang) * L, 0.14 + math.cos(ang) * L * 0.55)
    rod('lever', (cx, cy, 0.14), tip, 0.07, STEEL)
    sphere('knob', 0.17, tip, BAKELITE)
    for sy, lab in ((1, 'I'), (-1, 'O')):          # IEC 60417 be/ki jel: nyelvsemleges
        text('tlab', lab, 0.2, (cx + 0.48, cy + sy * 0.55, 0.055), rot=(0, 0, 0), font=FONT_INTER_B, mat=INK, extrude=0.002)
    reg('toggle_' + ('on' if on else 'off'), cx, cy, 1.6, 2.4, margin=0.3, state='on' if on else 'off')


# ---------------------------------------------------------------- 6. lapozós számjegy (Solari)
def flap(cx, cy, digit, mid=False):
    box('housing', (1.5, 2.1, 0.2), (cx, cy, 0.1), BLACK, bevel=0.05, seg=3)
    box('upper', (1.22, 0.86, 0.03), (cx, cy + 0.46, 0.22), FLAP, bevel=0.03)
    box('lower', (1.22, 0.86, 0.03), (cx, cy - 0.46, 0.22), FLAP, bevel=0.03)
    t = text('digit', digit, 1.55, (cx, cy - 0.02, 0.24), rot=(0, 0, 0), font=FONT_ANTON, mat=INK, extrude=0.001)
    box('split', (1.26, 0.03, 0.03), (cx, cy, 0.245), BLACK, bevel=0)
    for sx in (-1, 1):
        cyl('hinge', 0.05, 0.08, (cx + sx * 0.64, cy, 0.23), STEEL, rot=(0, math.pi / 2, 0), verts=16)
    if mid:
        box('falling', (1.22, 0.86, 0.02), (cx, cy + 0.3, 0.5), FLAP, bevel=0.03, rot=(-1.05, 0, 0))
    reg('flap_' + digit + ('_mid' if mid else ''), cx, cy, 1.6, 2.2, margin=0.3)


# ---------------------------------------------------------------- 7. műszer (tudásszint 0–5)
def gauge(cx, cy, value):
    torus('gbezel', 1.92, 0.12, (cx, cy, 0.12), BRASS)
    cyl('gbody', 1.9, 0.18, (cx, cy, 0.09), BLACK, verts=96, bevel=0.03)
    cyl('gface', 1.78, 0.02, (cx, cy, 0.19), DIAL, verts=96)
    a0, a1 = math.radians(220), math.radians(-40)
    for i in range(26):
        a = a0 + (a1 - a0) * i / 25
        major = i % 5 == 0
        r1, r2 = 1.55, (1.3 if major else 1.42)
        x1, y1 = cx + r1 * math.cos(a), cy + r1 * math.sin(a)
        x2, y2 = cx + r2 * math.cos(a), cy + r2 * math.sin(a)
        box('tick', (math.hypot(x2 - x1, y2 - y1), 0.035 if major else 0.018, 0.004), ((x1 + x2) / 2, (y1 + y2) / 2, 0.202), INK, bevel=0, rot=(0, 0, a))
        if major:
            text('gnum', str(i // 5), 0.24, (cx + 1.1 * math.cos(a), cy + 1.1 * math.sin(a), 0.203), rot=(0, 0, 0), font=FONT_INTER_B, mat=INK, extrude=0.001)
    # a műszer címkéje nyelvfüggő: futásidejű vektoros felirat a számlap alsó mezőjén
    av = a0 + (a1 - a0) * value / 5
    L = 1.45
    box('needle', (L, 0.045, 0.01), (cx + L / 2 * math.cos(av) - 0.2 * math.cos(av), cy + L / 2 * math.sin(av) - 0.2 * math.sin(av), 0.23), RED, bevel=0, rot=(0, 0, av))
    cyl('hub', 0.11, 0.05, (cx, cy, 0.235), BRASS, verts=32, bevel=0.01)
    cyl('gglass', 1.8, 0.02, (cx, cy, 0.29), CLEAR, verts=96)
    reg('gauge_level', cx, cy, 4.1, 4.1, margin=0.3)


# ---------------------------------------------------------------- 8. tolószabályzó (hangerő)
def fader(cx, cy, w, pos):
    box('fplate', (w, 1.0, 0.05), (cx, cy, 0.025), ALU, bevel=0.06, seg=3)
    box('fslot', (w - 0.8, 0.12, 0.02), (cx, cy, 0.055), BLACK, bevel=0.01)
    for i in range(11):
        x = cx - (w - 0.8) / 2 + (w - 0.8) * i / 10
        box('fmark', (0.02, 0.16 if i % 5 == 0 else 0.09, 0.003), (x, cy + 0.32, 0.052), INK, bevel=0)
    kx = cx - (w - 0.8) / 2 + (w - 0.8) * pos
    box('fknob', (0.42, 0.78, 0.26), (kx, cy, 0.18), RUBBER, bevel=0.08, seg=4)
    for i in range(5):
        box('fridge', (0.03, 0.7, 0.02), (kx - 0.12 + i * 0.06, cy, 0.32), RUBBER, bevel=0.008)
    box('fline', (0.03, 0.74, 0.01), (kx, cy, 0.315), mat_simple('fline', '#f2b233', rough=0.4), bevel=0)
    for sx in (-1, 1):
        screw(cx + sx * (w / 2 - 0.25), cy, 0.06, 0.07)
    # horizontal-only: the top/bottom insets keep the plate rims fixed; the 0.2-unit centre band (the slot) is the
    # only vertically stretchable row, and the skin draws the fader at its base height
    reg('fader_volume', cx, cy, w, 1.0, margin=0.3, nine=[0.5, 0.5, 0.4, 0.4], kind='9slice')


# ---------------------------------------------------------------- 9. tudásszint-lámpasor (3 / 5 ég)
def lamps(cx, cy, n_on):
    box('lstrip', (6.2, 1.0, 0.06), (cx, cy, 0.03), BRASS, bevel=0.07, seg=3)
    for i in range(5):
        x = cx - 2.3 + i * 1.15
        cyl('lbez', 0.36, 0.1, (x, cy, 0.09), STEEL, verts=48, bevel=0.02)
        sphere('lamp', 0.27, (x, cy, 0.1), LAMP_ON if i < n_on else LAMP_OFF)
    reg('lamps_level', cx, cy, 6.3, 1.1, margin=0.3)


glass_panel(-7.4, 3.9, 7.4, 4.8)
paper_card(1.3, 3.9, 6.0, 4.2)            # wide enough for the 530 u misconception card at ≤ 2.0× stretch
plaque(8.3, 5.5, 6.2, 1.5)
flap(6.9, 2.9, '4')
flap(9.0, 2.9, '7', mid=True)
for i, s in enumerate(('normal', 'hover', 'pressed', 'disabled')):
    button(-10.2 + i * 2.2, -1.6, s)
toggle(-0.4, -1.6, False)
toggle(1.6, -1.6, True)
gauge(7.6, -1.9, 3.4)
fader(-6.6, -5.7, 8.0, 0.62)
lamps(2.6, -5.7, 3)

# árnyékfogó sík és stúdiófény (bal felső kulcs, jobb oldali derítés, felső csúcsfény a fémekhez)
catcher = plane('catcher', 60, 40, (0, 0, -0.001))
catcher.is_shadow_catcher = True
catcher.visible_transmission = False   # az üvegen át a háttér (átlátszó film) látszik, nem az árnyékfogó
area((-14, 11, 16), (0, 0, 0), 9, 2600, '#fff4e4')
area((16, -4, 10), (0, 0, 0), 12, 700, '#e6eeff')
area((0, 2, 22), (0, 0, 0), 30, 500, '#ffffff', size_y=6)
world_color('#202224', 0.6)
camera((0, 0, 30), (0, 0, 0), ortho=SHEET_W)

H = int(round(a.w * SHEET_H / SHEET_W))
sc = render_setup(a.w, H, samples=a.samples, look='AgX - Medium High Contrast')
sc.render.film_transparent = True
sc.cycles.film_transparent_glass = True
sc.cycles.film_transparent_roughness = 0.5
sc.render.image_settings.color_mode = 'RGBA'
if a.border:
    b0 = [float(v) for v in a.border.split(',')]
    sc.render.use_border = True; sc.render.use_crop_to_border = False
    sc.render.border_min_x, sc.render.border_min_y, sc.render.border_max_x, sc.render.border_max_y = b0
issues, nl = lint()
print('LINT', json.dumps(issues), 'lights', nl)
os.makedirs(os.path.dirname(os.path.abspath(a.out)), exist_ok=True)
t0 = time.time()
if a.anchors_only:
    assert os.path.exists(a.out), a.out
elif a.border:
    render(a.out)
else:
    render_tiled(a.out, tiles=8)       # narrow strips: OpenImageDenoise runs out of memory on the full 3600 px sheet
print('BEAUTY_SECONDS', round(time.time() - t0, 1))
ppu = a.w / SHEET_W
anchors = {}
for k, v in ITEMS.items():
    m = v['margin']
    x0 = (v['cx'] - v['w'] / 2 - m + SHEET_W / 2) * ppu
    y0 = (SHEET_H / 2 - (v['cy'] + v['h'] / 2 + m)) * ppu
    anchors[k] = dict(rect=[int(round(x0)), int(round(y0)), int(round((v['w'] + 2 * m) * ppu)), int(round((v['h'] + 2 * m) * ppu))],
                      kind=v['kind'], state=v['state'],
                      nine=[int(round((n + m) * ppu)) for n in v['nine']] if v['nine'] else None)
json.dump(dict(px_per_unit=ppu, density='3x', sheet=[a.w, H], lint=issues, items=anchors), open(a.out + '.anchors.json', 'w'), indent=1)
print('ANCHORS', len(anchors))
