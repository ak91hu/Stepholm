"""Postahivatal (A4): a sorting office. The hash table is the walnut pigeonhole wall's lowest row: 13 compartments with
stamped brass number plates 0-12 (m <= 13; unused compartments get a cover sprite). Below every compartment hangs a brass
clip strip: separate chaining hangs the chain's letters there (3 visible links; longer chains get a vector badge). The new
letter waits on the marble counter. Keys are never lettered in the render: envelopes are blank, the gdx layer writes them.
World states (spec 9.3): 1 shutter down, dawn light - 2 opening, first letters - 3 full pigeonhole wall - 4 evening
closing, green lamp - 5 holiday rush, parcel heaps.

Sprites per world: letter_c{i}, chain_c{i}_d{1..3}, deleted_c{i} (open-addressing DELETED marker), cover_c{i}, letter_counter.
Usage (preview): python tools/art/postoffice.py -- --world 3 --out build/art/prev/post_w3.png [--w 800 --h 360 --samples 16] [--demo]
"""
import math
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import lib3d as L  # noqa: E402
import scenes2 as S  # noqa: E402
import interior as I  # noqa: E402
import artkit as K  # noqa: E402

M = 13
CW, CH, CD = 0.36, 0.32, 0.42
ROW_Z = 1.35                    # bottom of the data row
DECOR_Z = (1.77, 2.19, 2.61)    # bottoms of the decorative rows above
CHAIN_Z = (1.06, 0.81, 0.56)    # hanging letter centres, depth 1..3
FACE_Y = -CD / 2
COUNTER = dict(y=-2.45, z=0.95, d=0.8)
CAMERA = dict(loc=(0.0, -6.6, 2.62), target=(0.0, 0.0, 1.66), lens=40, fstop=5.6, focus=(0, -0.25, 1.5))
WORLDS = {
    1: dict(shutter=True, decor=0.55, ceiling=False, green=False, sun='dawn', parcels=False, exposure=1.2),
    2: dict(shutter=False, decor=0.2, ceiling=False, green=False, sun='morning', parcels=False, exposure=0.35),
    3: dict(shutter=False, decor=1.0, ceiling=True, green=False, sun='day', parcels=False, exposure=0.0),
    4: dict(shutter=False, decor=0.8, ceiling=False, green=True, sun='dusk', parcels=False, exposure=0.8),
    5: dict(shutter=False, decor=1.0, ceiling=True, green=True, sun='night', parcels=True, exposure=0.1),
}
WALL_W = M * CW + 0.08


def exposure(world):
    return WORLDS[world]['exposure']


def comp_x(i):
    return -WALL_W / 2 + 0.04 + (i + 0.5) * CW


def envelope(x, y, z, mats, name, rot=(0, 0, 0), w=0.26, h=0.17, seal=False):
    """Envelope with a flap seam and a stamp (paper, no lettering); faces -y when rot is identity."""
    L.box(name, (w, 0.004, h), (x, y, z), mats['paper'], bevel=0.0015, rot=rot)
    ca, sa = math.cos(rot[0]), math.sin(rot[0])
    L.box(name + '_flap', (w * 0.96, 0.001, 0.004), (x, y - 0.0025 * ca, z + h * 0.18 * ca), mats['seam'], bevel=0, rot=rot)
    L.box(name + '_stamp', (0.035, 0.002, 0.042), (x + w / 2 - 0.035, y - 0.003 * ca, z + h / 2 - 0.035), mats['stamp'], bevel=0.0005, rot=rot)
    if seal:
        L.cyl(name + '_seal', 0.018, 0.006, (x, y + 0.004, z + h * 0.18), mats['wax'], rot=(math.pi / 2, 0, 0), verts=20)


def build(world, variant):
    import bpy
    cfg = WORLDS[world]
    _SP.clear()
    L.reset()
    rnd = random.Random(11)
    m = I.mats_common()
    walnut = L.mat_wood('walnut', '#6a4429', '#2c1a0f', rough=0.38, scale=3, weather=0.0)
    oak = L.mat_wood('oak', '#9b7346', '#5a3e22', rough=0.5, scale=2, weather=0.05)
    m.update(dict(
        walnut=walnut, oak=oak, brass=L.mat_metal('brass', '#c9a05a', rough=0.22),
        paper=L.mat_paper('envpaper', '#efe6d2'), paper2=L.mat_paper('envpaper2', '#e6d8bc'),
        seam=L.mat_simple('seam', '#cbbd9f', rough=0.8), stamp=L.mat_simple('stampred', '#a33a2c', rough=0.6),
        wax=L.mat_simple('wax', '#8e1b1b', rough=0.35, coat=0.4),
        engr=L.mat_simple('engr', '#3b2a12', rough=0.4),
    ))
    wall = S.mat_plaster('plaster', '#cbbca3')
    floor = L.mat_wood('floor', '#7a5a3a', '#3e2b19', rough=0.45, scale=1.4)
    marble = L.mat_concrete('marble', '#d9d4cb', scale=1.2, rough=0.25, stains=0.1)
    L.box('wall', (12, 0.2, 6), (0, 0.45, 3), wall, bevel=0)
    L.box('wainscot', (12, 0.05, 1.0), (0, 0.33, 0.5), oak, bevel=0.004)
    L.box('floor', (12, 10, 0.1), (0, -3, -0.05), floor, bevel=0)
    L.box('ceiling', (12, 10, 0.1), (0, -3, 4.2), S.mat_plaster('ceilplaster', '#d8cfbf'), bevel=0)
    L.box('cornice_wall', (12, 0.12, 0.14), (0, 0.32, 4.08), oak, bevel=0.01)
    # pigeonhole cabinet
    top_z = DECOR_Z[-1] + CH + 0.1
    L.box('cab_back', (WALL_W, 0.03, top_z - 0.3), (0, CD / 2, (top_z + 0.3) / 2), walnut, bevel=0.005)
    L.box('cab_lower', (WALL_W + 0.12, 0.08, ROW_Z - 0.25), (0, CD / 2 - 0.08, (ROW_Z + 0.25) / 2), walnut, bevel=0.01)
    L.box('cab_plinth', (WALL_W + 0.16, CD + 0.06, 0.25), (0, 0, 0.125), walnut, bevel=0.015)
    rows = [ROW_Z] + list(DECOR_Z)
    for r, z in enumerate(rows):
        L.box('shelf%d' % r, (WALL_W, CD, 0.025), (0, 0, z - 0.0125), walnut, bevel=0.004)
    L.box('top', (WALL_W + 0.16, CD + 0.1, 0.06), (0, 0, top_z + 0.03), walnut, bevel=0.015)
    L.box('cornice', (WALL_W + 0.24, CD + 0.16, 0.08), (0, 0, top_z + 0.1), walnut, bevel=0.02)
    for i in range(M + 1):
        L.box('div%d' % i, (0.02, CD, top_z - ROW_Z), (-WALL_W / 2 + 0.04 + i * CW, 0, (top_z + ROW_Z) / 2), walnut, bevel=0.003)
    for sx in (-1, 1):
        L.box('cab_side', (0.06, CD + 0.04, top_z - 0.25), (sx * (WALL_W / 2 + 0.03), 0, (top_z + 0.25) / 2), walnut, bevel=0.01)
    for i in range(M):
        x = comp_x(i)
        L.box('plate%d' % i, (0.13, 0.008, 0.06), (x, FACE_Y - 0.004, ROW_Z - 0.045), m['brass'], bevel=0.004)
        L.text('pn%d' % i, str(i), 0.045, (x, FACE_Y - 0.0095, ROW_Z - 0.045), font=L.FONT_INTER_B, mat=m['engr'], extrude=0.0005)
        L.box('clipstrip%d' % i, (0.025, 0.012, 0.78), (x, CD / 2 - 0.13, 0.86), m['brass'], bevel=0.003)
        for d, z in enumerate(CHAIN_Z):
            L.box('clip%d_%d' % (i, d), (0.05, 0.02, 0.03), (x, CD / 2 - 0.145, z + 0.095), m['brass'], bevel=0.004)
        # decorative rows: old letters (fill by world state)
        for r, z in enumerate(DECOR_Z):
            k = int(rnd.random() < cfg['decor']) + int(rnd.random() < cfg['decor'] * 0.6)
            for e in range(k):
                envelope(x + rnd.uniform(-0.03, 0.03), 0.04 + e * 0.05, z + 0.1, m, 'old%d_%d_%d' % (i, r, e),
                         rot=(math.radians(-8 - rnd.uniform(0, 6)), 0, math.radians(rnd.uniform(-3, 3))), w=0.25, h=0.17)
    # counter with stamp, ink pad, ledger, scale, banker's lamp
    cy, cz, cd = COUNTER['y'], COUNTER['z'], COUNTER['d']
    L.box('counter', (WALL_W + 2.2, cd, 0.06), (0, cy, cz + 0.03), marble, bevel=0.01)
    L.box('counter_body', (WALL_W + 2.1, cd - 0.1, cz), (0, cy + 0.02, cz / 2), oak, bevel=0.01)
    for k in range(9):
        L.box('counter_panel%d' % k, (0.62, 0.02, cz - 0.3), (-2.9 + k * 0.725, cy - cd / 2 + 0.03, cz / 2), oak, bevel=0.01)
    L.cyl('stamp_h', 0.035, 0.12, (-0.75, cy + 0.05, cz + 0.12), oak, verts=24)
    L.cyl('stamp_b', 0.05, 0.03, (-0.75, cy + 0.05, cz + 0.075), m['brass'], verts=32)
    L.cyl('ink_pad', 0.11, 0.025, (-1.05, cy, cz + 0.075), L.mat_metal('tin', '#6b6f72', 0.4), verts=40)
    L.box('ledger', (0.42, 0.3, 0.035), (-1.9, cy - 0.05, cz + 0.08), L.mat_simple('leather', '#5a2a1a', rough=0.6), bevel=0.006, rot=(0, 0, math.radians(8)))
    L.box('scale_base', (0.3, 0.22, 0.05), (1.3, cy + 0.05, cz + 0.085), m['brass'], bevel=0.01)
    L.cyl('scale_pan', 0.13, 0.01, (1.3, cy + 0.05, cz + 0.2), m['brass'], verts=40)
    L.rod('scale_post', (1.3, cy + 0.05, cz + 0.11), (1.3, cy + 0.05, cz + 0.2), 0.012, m['brass'])
    I.desk_lamp(2.1, cy + 0.15, cz + 0.06, cfg['green'], m, name='greenlamp', target=(1.5, cy - 0.1, cz), energy=40,
                shade=L.mat_simple('greenglass', '#1f5a3a', rough=0.15, coat=0.6))
    # side window with roller shutter (left wall), daylight through it
    L.box('sidewall', (0.2, 10, 6), (-5.2, -3, 3), wall, bevel=0)
    L.box('window_frame', (0.12, 1.8, 2.2), (-5.08, -1.2, 2.1), oak, bevel=0.01)
    glass = L.mat_thin_glass('winglass', '#f4f8ff', rough=0.02)
    L.box('window_glass', (0.02, 1.6, 2.0), (-5.05, -1.2, 2.1), glass, bevel=0)
    if cfg['shutter']:
        for k in range(22):
            L.box('slat%d' % k, (0.03, 1.7, 0.08), (-4.98, -1.2, 1.08 + k * 0.093), L.mat_paint('shutter', '#8a8f86', rust=0.1, dirt=0.4, scale=6, wear=0.4), bevel=0.01)
    else:
        L.box('shutter_box', (0.25, 1.9, 0.3), (-4.95, -1.2, 3.3), L.mat_paint('shutter', '#8a8f86', rust=0.1, dirt=0.4, scale=6, wear=0.4), bevel=0.02)
    sun = {'dawn': ((-12, -4, 2.8), '#ffb88a', 2200), 'morning': ((-12, -4, 4.0), '#ffd6a8', 5200), 'day': ((-12, -3, 5.5), '#ffe8c8', 4200),
           'dusk': ((-12, -3, 2.4), '#ff8a4a', 900), 'night': ((-12, -3, 3.0), '#a9c1ff', 120)}[cfg['sun']]
    L.spot(sun[0], (0.5, -0.2, 1.4), sun[2], angle=14, blend=0.3, color=sun[1], radius=0.15)
    L.area((-5.3, -1.2, 2.1), (2, -1.2, 1.5), 1.6, {'dawn': 40, 'morning': 140, 'day': 160, 'dusk': 30, 'night': 8}[cfg['sun']],
           {'dawn': '#c8b4c8', 'morning': '#dfe9ff', 'day': '#dfe9ff', 'dusk': '#a07a8a', 'night': '#5a6a9a'}[cfg['sun']], size_y=2.0)
    for k, x in enumerate((-2.2, 0.0, 2.2)):
        L.rod('globe_rod%d' % k, (x, -1.0, 4.15), (x, -1.0, 3.5), 0.012, m['brass'])
        L.sphere('globe%d' % k, 0.2, (x, -1.0, 3.35), I.mat_glow('globe_on%d' % k, '#ffe2b0', 4) if cfg['ceiling'] else L.mat_simple('globe_off%d' % k, '#e8e2d6', rough=0.2, sss=0.3), sub=3)
        if cfg['ceiling']:
            L.point((x, -1.0, 3.3), 160, '#ffe2b8', 0.2)
    if cfg['parcels']:
        prnd = random.Random(23)
        for side in (-1, 1):
            for k in range(14):
                sz = (prnd.uniform(0.3, 0.55), prnd.uniform(0.25, 0.45), prnd.uniform(0.2, 0.4))
                L.box('parcel', sz, (side * prnd.uniform(3.0, 4.4), prnd.uniform(-1.6, -0.5), sz[2] / 2 + (k // 5) * 0.32),
                      S.mat_boxboard('pc%d' % (k % 3), ('#a5865c', '#8f7350', '#b39a72')[k % 3]), bevel=0.01, rot=(0, 0, prnd.uniform(-0.5, 0.5)))
        for k in range(5):
            sz = (0.35, 0.28, 0.22)
            L.box('cparcel', sz, (-2.6 + k * 0.12 * (1 if k % 2 else -1), cy - 0.05, cz + 0.06 + 0.11 + k * 0.21), S.mat_boxboard('cpc', '#a5865c'), bevel=0.01,
                  rot=(0, 0, 0.2 * (k % 3 - 1)))
    L.world_color('#20242c', 0.12)
    L.area((0, -5.5, 3.0), (0, 0, 1.6), 3, 60 if world in (2, 3, 5) else 20, '#ffe0b8')
    c = CAMERA
    L.camera(c['loc'], c['target'], lens=c['lens'], fstop=c['fstop'], focus=c['focus'])
    bpy.context.view_layer.update()
    return dict(world=world, variant=variant, mats=m)


def anchors(ctx, w, h):
    out = dict(plate='post_w%d' % ctx['world'], world=ctx['world'], size=[w, h], design_view=K.view_meta(w, h))
    slots = []
    for i in range(M):
        x = comp_x(i)
        p = K.project([(x, FACE_Y, ROW_Z), (x, FACE_Y, ROW_Z + CH), (x, FACE_Y - 0.01, ROW_Z - 0.045), (x, FACE_Y, ROW_Z + CH / 2)]
                      + [(x, CD / 2 - 0.15, z) for z in CHAIN_Z])
        slots.append(dict(slot=i, base=K.pt(p[0]), top=K.pt(p[1]), index_label=K.pt(p[2]), opening=K.pt(p[3]),
                          chain=[K.pt(q) for q in p[4:]], design_base=K.design(p[0], w, h)))
    out['slots'] = slots
    out['counter_letter'] = K.pt(K.project([(0.35, COUNTER['y'], COUNTER['z'] + 0.07)])[0])
    return out


_SP = {}


def add_sprite(ctx, spec):
    m = ctx['mats']
    if 'm' not in _SP:
        _SP['m'] = dict(tomb=L.mat_simple('tomb', '#3a3632', rough=0.5), tombband=L.mat_simple('tombband', '#b3352b', rough=0.5),
                        cover=L.mat_wood('coverwood', '#7a5233', '#3a2414', rough=0.4, scale=3, weather=0.0))
    sm = _SP['m']
    k = spec['kind']
    if k == 'counter':
        x, y, z = 0.35, COUNTER['y'], COUNTER['z'] + 0.064
        envelope(x, y, z, m, 'sp_counter', rot=(-math.pi / 2, 0, math.radians(-12)), w=0.3, h=0.2, seal=False)
        L.cyl('sp_counter_seal', 0.022, 0.006, (x + 0.08, y + 0.03, z + 0.004), m['wax'], verts=20)
        c = (x, y, z)
        return dict(points=K.box_points(c, (0.2, 0.16, 0.03)), centre=c, mode='shadow', anchors={'number': (x, y, z + 0.003)})
    i = spec['comp']
    x = comp_x(i)
    if k == 'letter':
        z = ROW_Z + 0.12
        envelope(x, -0.03, z, m, 'sp_l%d' % i, rot=(math.radians(-9), 0, math.radians(1.5)), w=0.27, h=0.19)
        c = (x, -0.03, z)
        return dict(points=K.box_points(c, (0.17, 0.2, 0.15)), centre=c, mode='shadow', anchors={'number': (x, -0.06, z)})
    if k == 'chain':
        d = spec['depth']
        z = CHAIN_Z[d - 1]
        yz = CD / 2 - 0.16
        envelope(x, yz, z, m, 'sp_c%d_%d' % (i, d), w=0.24, h=0.16)
        ztop = (ROW_Z - 0.08) if d == 1 else CHAIN_Z[d - 2] - 0.08
        for kk in range(3):
            za = ztop - kk * (ztop - z - 0.08) / 3
            L.torus('sp_c%d_%d_link%d' % (i, d, kk), 0.012, 0.0025, (x + 0.07, yz - 0.004, za - 0.02), m['brass'], rot=(0, math.pi / 2 * (kk % 2), 0))
        c = (x, yz, (z + ztop) / 2)
        return dict(points=K.box_points(c, (0.15, 0.03, (ztop - z) / 2 + 0.1)), centre=c, mode='shadow', anchors={'number': (x, yz - 0.004, z)})
    if k == 'deleted':
        z = ROW_Z + 0.1
        L.box('sp_d%d' % i, (0.25, 0.01, 0.17), (x, -0.06, z), sm['tomb'], bevel=0.004, rot=(math.radians(-6), 0, 0))
        L.box('sp_d%d_band' % i, (0.3, 0.012, 0.035), (x, -0.066, z), sm['tombband'], bevel=0.002, rot=(math.radians(-6), math.radians(32), 0))
        c = (x, -0.06, z)
        return dict(points=K.box_points(c, (0.17, 0.05, 0.12)), centre=c, mode='shadow')
    if k == 'cover':
        z = ROW_Z + CH / 2
        L.box('sp_cv%d' % i, (CW - 0.025, 0.018, CH - 0.01), (x, FACE_Y - 0.01, z), sm['cover'], bevel=0.004)
        L.cyl('sp_cv%d_knob' % i, 0.012, 0.02, (x, FACE_Y - 0.025, z), m['brass'], rot=(math.pi / 2, 0, 0), verts=16)
        c = (x, FACE_Y - 0.01, z)
        return dict(points=K.box_points(c, (CW / 2, 0.03, CH / 2)), centre=c, mode='shadow')
    raise ValueError(spec)


def fog(ctx, plate_png):
    return None


if __name__ == '__main__':
    import argparse
    import time
    ap = argparse.ArgumentParser()
    ap.add_argument('--world', type=int, default=3)
    ap.add_argument('--out', required=True)
    ap.add_argument('--w', type=int, default=800)
    ap.add_argument('--h', type=int, default=360)
    ap.add_argument('--samples', type=int, default=16)
    ap.add_argument('--demo', action='store_true')
    a = ap.parse_args(sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else sys.argv[1:])
    _SP.clear()
    ctx = build(a.world, 'game')
    if a.demo:
        add_sprite(ctx, dict(kind='counter'))
        for i in (0, 4, 5, 6, 7, 9):
            add_sprite(ctx, dict(kind='letter', comp=i))
        for d in (1, 2, 3):
            add_sprite(ctx, dict(kind='chain', comp=4, depth=d))
        add_sprite(ctx, dict(kind='chain', comp=9, depth=1))
        add_sprite(ctx, dict(kind='deleted', comp=2))
        for i in (11, 12):
            add_sprite(ctx, dict(kind='cover', comp=i))
    L.render_setup(a.w, a.h, a.samples, exposure=exposure(a.world))
    L.plate_camera()
    t = time.time()
    L.render_with_mask(a.out)
    print('RENDER_SECONDS', round(time.time() - t, 1))
