"""Rendezőpályaudvar variants for Sprint 2 (A2): the main-menu backdrop (menu camera) and the sorting-variant layout
(the game camera of rail_game, the same main track, plus two elevated sidings L and R with turnouts and buffer stops on a
retaining-wall embankment behind it, and ten stencilled skips 0-9 on the apron in front of it).

The main track, the flatcars and the camera are identical to rail_game: the S1 slot / key / crane sprites composite on
this plate unchanged. railyard.py is imported, never modified (its hash stamps the S1 assets).

Usage (preview): python tools/art/rail_sort.py -- --variant sort|menu --world 3 --out build/art/prev/x.png [--w 800 --h 360 --samples 16]
"""
import math
import os
import random
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import lib3d as L  # noqa: E402
import railyard as R  # noqa: E402
import artkit as K  # noqa: E402

SID_Y = 12.0                 # siding centre line on the embankment
SID_Z = 3.0                  # embankment top (track bed level)
SID_DX = 3.7                 # short container flats
SID_X = {'L': [-16.45 + k * SID_DX for k in range(5)], 'R': [4.05 + k * SID_DX for k in range(5)]}
STOP_X = {'L': SID_X['L'][-1] + 2.35, 'R': SID_X['R'][-1] + 2.35}
WALL_Y = 8.95                # embankment retaining wall face
LEAD_Y = 15.6
POLE_Y2 = 17.6               # floodlight poles on the embankment (behind the sidings)
BIN_Y = -5.6
BIN_X = [-9.9 + k * 2.2 for k in range(10)]
BIN_DIM = dict(lb=1.35, lt=1.95, d=1.45, h=0.75, t=0.035)
MENU_VALUES = [5, 2, 4, 6, 1, 3]
_SENT = {}


def exposure(world):
    return R.WORLDS[world]['exposure']


def light_dir(world):
    el, az = R.WORLDS[world]['sun'][:2]
    e, a = math.radians(el), math.radians(az)
    return (-math.cos(e) * math.sin(a), math.cos(e) * math.cos(a), -math.sin(e))


def _lift(fn, dz):
    import bpy
    before = set(o.name for o in bpy.data.objects)
    out = fn()
    for o in bpy.data.objects:
        if o.name not in before and o.parent is None:
            o.location.z += dz
    return out


def _diag_track(x0, y0, x1, y1, z, mats, name='turnout'):
    """Straight track between two plan points (turnout leg): rails, sleepers and a ballast bed, rotated about z."""
    dx, dy = x1 - x0, y1 - y0
    ln = math.hypot(dx, dy)
    a = math.atan2(dy, dx)
    cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
    nx, ny = -math.sin(a), math.cos(a)
    L.box(name + '_bed', (ln, 3.6, 0.3), (cx, cy, z + 0.12), mats['gravel'], bevel=0.1, rot=(0, 0, a))
    for s in (-0.7175, 0.7175):
        L.box(name + '_rail', (ln, 0.075, 0.16), (cx + nx * s, cy + ny * s, z + 0.47), mats['rail'], bevel=0.012, rot=(0, 0, a))
        L.box(name + '_foot', (ln, 0.15, 0.03), (cx + nx * s, cy + ny * s, z + 0.405), mats['rail'], bevel=0.008, rot=(0, 0, a))
    k = 0
    t = 0.3
    while t < ln:
        px, py = x0 + dx * t / ln, y0 + dy * t / ln
        L.box(name + '_sl%d' % k, (0.24, 2.6, 0.16), (px, py, z + 0.33), mats['wood'], bevel=0.02, rot=(0, 0, a))
        t += 0.62
        k += 1


def _buffer_stop(x, y, z, mats, name):
    """Rail-mounted buffer stop: braced steel frame, beam with two buffers, red-white striped head board."""
    for s in (-0.7175, 0.7175):
        L.box(name + '_post', (0.2, 0.2, 1.15), (x, y + s, z + 0.95), mats['steel_dark'], bevel=0.02)
        L.rod(name + '_brace', (x - 1.6, y + s, z + 0.5), (x - 0.05, y + s, z + 1.4), 0.07, mats['steel_dark'])
        L.cyl(name + '_buf', 0.17, 0.32, (x - 0.24, y + s * 1.18, z + 1.05), mats['rail'], rot=(0, math.pi / 2, 0), verts=24)
    L.box(name + '_beam', (0.32, 2.9, 0.36), (x, y, z + 1.05), mats['red_paint'], bevel=0.03)
    L.box(name + '_board', (0.06, 1.3, 0.5), (x - 0.18, y, z + 1.55), mats['hazard'], bevel=0.01, rot=(0, 0, 0))


def _ground_frame(x, y, z, mats, name):
    """Hand-operated turnout lever with its weighted arm and target disc."""
    L.box(name + '_base', (0.5, 0.35, 0.2), (x, y, z + 0.1), mats['steel_dark'], bevel=0.02)
    L.rod(name + '_lever', (x, y, z + 0.2), (x + 0.35, y - 0.1, z + 0.85), 0.03, mats['steel_dark'])
    L.cyl(name + '_weight', 0.12, 0.1, (x - 0.22, y, z + 0.28), mats['red_paint'], rot=(math.pi / 2, 0, 0), verts=24)
    L.cyl(name + '_post', 0.03, 1.1, (x + 0.3, y + 0.2, z + 0.55), mats['steel_dark'], verts=12)
    L.cyl(name + '_disc', 0.22, 0.03, (x + 0.3, y + 0.17, z + 1.15), mats['red_paint'], rot=(math.pi / 2, 0, 0), verts=32)


def short_flat(x, y, mats, name='sflat'):
    """Two-axle container flat (3.3 m deck for one 10 ft box), modelled at ground level (lifted by the caller)."""
    z = R.DECK_Z
    L.box(name + '_deck', (3.3, 2.5, 0.2), (x, y, z - 0.1), mats['deck_steel'], bevel=0.02)
    for s in (-1, 1):
        L.box(name + '_sill', (3.35, 0.16, 0.32), (x, y + s * 1.18, z - 0.3), mats['steel_dark'], bevel=0.02)
        for dx in (-1.0, 1.0):
            L.cyl(name + '_wheel', 0.42, 0.13, (x + dx, y + s * 0.7175, 0.54), mats['wheel'], rot=(math.pi / 2, 0, 0), verts=40)
            L.box(name + '_axlebox', (0.26, 0.12, 0.26), (x + dx, y + s * 1.02, 0.56), mats['steel_dark'], bevel=0.015)
            L.box(name + '_spring', (0.9, 0.1, 0.12), (x + dx, y + s * 1.02, 0.78), mats['steel_dark'], bevel=0.01)
        L.cyl(name + '_buf', 0.15, 0.25, (x + s * 1.75, y - 0.8, 1.0), mats['rail'], rot=(0, math.pi / 2, 0), verts=20)
        L.cyl(name + '_buf', 0.15, 0.25, (x + s * 1.75, y + 0.8, 1.0), mats['rail'], rot=(0, math.pi / 2, 0), verts=20)
        L.box(name + '_head', (0.12, 2.3, 0.3), (x + s * 1.62, y, 0.98), mats['steel_dark'], bevel=0.02)
    for dx in (-1.35, 1.35):
        for dy in (-1.1, 1.1):
            L.box(name + '_lock', (0.15, 0.15, 0.07), (x + dx, y + dy, z + 0.035), mats['yellow_paint'], bevel=0.01)


def sentinel_container(x, y, z, mats, name='sent'):
    """Infinity sentinel: an off-white 10 ft box stencilled with the symbol only (language-neutral)."""
    if 'm' not in _SENT:
        _SENT['m'] = (L.mat_paint('sentbody', '#d8d4c8', rust=0.1, dirt=0.6, rough=0.45, scale=7.0, corrugate=0.9, rib=0.14, axis='X', metallic=0.2, wear=0.55, streaks=0.5),
                      L.mat_paint('sentend', '#d8d4c8', rust=0.1, dirt=0.6, rough=0.45, scale=7.0, corrugate=0.6, rib=0.11, axis='Y', metallic=0.2, wear=0.55, streaks=0.5),
                      L.mat_paint('sentframe', '#cfcabd', rust=0.18, dirt=0.7, rough=0.5, scale=4, metallic=0.25, wear=0.8, streaks=0.3),
                      L.mat_simple('sentink', '#1d1a16', rough=0.6))
    m, mend, frame, ink = _SENT['m']
    W, D, H = 3.0, 2.44, 2.59
    L.box(name, (W - 0.12, D - 0.06, H - 0.12), (x, y, z + H / 2), m, bevel=0.015)
    for sx in (-1, 1):
        L.box(name + 'end', (0.05, D - 0.14, H - 0.2), (x + sx * (W / 2 - 0.03), y, z + H / 2), mend, bevel=0.01)
    for dx in (-W / 2 + 0.08, W / 2 - 0.08):
        for dy in (-D / 2 + 0.08, D / 2 - 0.08):
            L.box(name + 'post', (0.17, 0.17, H), (x + dx, y + dy, z + H / 2), frame, bevel=0.01)
            for zz in (0.09, H - 0.09):
                L.box(name + 'cast', (0.19, 0.19, 0.18), (x + dx, y + dy, z + zz), mats['steel_dark'], bevel=0.015)
    for zz, hh in ((0.07, 0.15), (H - 0.06, 0.13)):
        for sy in (-1, 1):
            L.box(name + 'rail', (W, 0.12, hh), (x, y + sy * (D / 2 - 0.06), z + zz), frame, bevel=0.01)
    for k in range(4):
        L.cyl(name + 'bar', 0.025, H - 0.35, (x + W / 2 + 0.03, y - 0.9 + k * 0.6, z + H / 2), mats['rail'], verts=12)
    L.text(name + 'inf', '∞', 1.9, (x, y - D / 2 - 0.012, z + H * 0.5), font=L.FONT_INTER_B, mat=ink, extrude=0.002)


def skip_bin(x, y, mats, k, name='bin'):
    """Open steel skip (bucket k, stencilled digit) standing on the apron: sloped ends, lifting lugs, rim tube."""
    import bpy
    import bmesh
    d = BIN_DIM
    paint = mats['_skip%d' % (k % 3)]
    lb, lt, dep, h, t = d['lb'], d['lt'], d['d'], d['h'], d['t']
    # open trapezoid shell (sloped ends), solidified inwards, bevelled edges
    me = bpy.data.meshes.new(name + '_shell')
    bm = bmesh.new()
    v = [bm.verts.new(p) for p in ((-lb / 2, -dep / 2, 0), (lb / 2, -dep / 2, 0), (lb / 2, dep / 2, 0), (-lb / 2, dep / 2, 0),
                                  (-lt / 2, -dep / 2, h), (lt / 2, -dep / 2, h), (lt / 2, dep / 2, h), (-lt / 2, dep / 2, h))]
    for f in ((0, 3, 2, 1), (0, 1, 5, 4), (1, 2, 6, 5), (2, 3, 7, 6), (3, 0, 4, 7)):
        bm.faces.new([v[i] for i in f])
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    bm.to_mesh(me)
    bm.free()
    me.materials.append(paint)
    ob = L.link(bpy.data.objects.new(name + '_shell', me))
    ob.location = (x, y, 0.1)
    sm = ob.modifiers.new('solid', 'SOLIDIFY')
    sm.thickness = t
    sm.offset = -1.0
    bv = ob.modifiers.new('bevel', 'BEVEL')
    bv.width = 0.008
    bv.segments = 2
    bv.limit_method = 'ANGLE'
    for sy in (-1, 1):
        L.rod(name + '_rim', (x - lt / 2, y + sy * dep / 2, 0.1 + h), (x + lt / 2, y + sy * dep / 2, 0.1 + h), 0.03, paint, verts=10)
        for sx in (-1, 1):
            L.cyl(name + '_lug', 0.06, 0.1, (x + sx * (lb / 2 + 0.1), y + sy * (dep / 2 + 0.05), 0.1 + h * 0.7), mats['steel_dark'], rot=(math.pi / 2, 0, 0), verts=16)
        for sx in (-0.45, 0.45):
            L.box(name + '_rib', (0.06, 0.05, h * 0.9), (x + sx, y + sy * (dep / 2 + 0.02), 0.1 + h * 0.47), paint, bevel=0.01)
    for sx in (-1, 1):
        L.rod(name + '_rimE', (x + sx * lt / 2, y - dep / 2, 0.1 + h), (x + sx * lt / 2, y + dep / 2, 0.1 + h), 0.03, paint, verts=10)
    for sx in (-0.5, 0.5):
        L.box(name + '_skid', (0.12, dep + 0.1, 0.1), (x + sx, y, 0.05), mats['steel_dark'], bevel=0.01)
    L.text(name + '_digit', str(k), 0.5, (x, y - dep / 2 - 0.012, 0.1 + h * 0.5), font=L.FONT_ANTON, mat=mats['stencil_white'], extrude=0.0015)


def cargo(x, y, k, level, mats, name='cargo'):
    """Fill of skip k at level 1-4: cardboard parcels and jute sacks heaped inside (deterministic per bin and level)."""
    rnd = random.Random(1000 + k * 17 + level)
    layers = {1: [4, 3], 2: [5, 4, 3], 3: [5, 5, 4, 3], 4: [5, 5, 5, 4, 3]}[level]
    d = BIN_DIM
    zf = 0.1 + d['t']
    layer_h = 0.24
    for layer, per in enumerate(layers):
        z = zf + layer * layer_h
        half = d['lb'] / 2 + (d['lt'] - d['lb']) / 2 * min(1.0, (z - zf + 0.13) / d['h']) - 0.28 - 0.08 * max(0, layer - 2)
        for j in range(per):
            px = x + (-half + (j + 0.5) * 2 * half / per) + rnd.uniform(-0.05, 0.05)
            # low fills lie against the back wall, where the camera sees over the front rim
            py = y + (0.22 if level == 1 else 0.0) + rnd.uniform(-0.3, 0.3) * (1.0 if layer < 3 else 0.5) * (0.5 if level == 1 else 1.0)
            if rnd.random() < 0.55:
                sz = (rnd.uniform(0.34, 0.46), rnd.uniform(0.28, 0.4), rnd.uniform(0.22, 0.3))
                L.box(name + '_parcel', sz, (px, py, z + sz[2] / 2), mats['_carton%d' % rnd.randrange(3)], bevel=0.01,
                      rot=(rnd.uniform(-0.06, 0.06), rnd.uniform(-0.06, 0.06), rnd.uniform(-0.4, 0.4)))
            else:
                ob = L.box(name + '_sack', (0.5, 0.33, 0.24), (px, py, z + 0.12), mats['_sack'], bevel=0.09, seg=3,
                           rot=(rnd.uniform(-0.12, 0.12), rnd.uniform(-0.12, 0.12), rnd.uniform(-0.6, 0.6)))
                ob.modifiers['bevel'].limit_method = 'NONE'
    return zf + len(layers) * layer_h


def _cargo_mats(mats):
    import scenes2 as S
    if '_sack' not in mats:
        mats['_sack'] = L.mat_paint('jute', '#8c7a55', rust=0.0, dirt=0.5, rough=0.95, scale=40, metallic=0.0, wear=0.0, streaks=0.0, fade=0.1)
        for i, c in enumerate(('#a5865c', '#8f7350', '#b39a72')):
            mats['_carton%d' % i] = S.mat_boxboard('carton%d' % i, c)


def background_sort(mats, world):
    """rail_game background without the wagons on track 7.5, plus the siding embankment (poles moved on top of it)."""
    import scenes2 as S
    w = R.WORLDS[world]
    L.box('ground', (220, 60, 0.1), (0, 13, -0.06), mats['ground'], bevel=0)
    yard = L.mat_apron('yard', base='#6e6b65', base2='#5f5c57', slab=(6.0, 6.0), oil=0.8, cracks=0.9, wet=min(1.0, w['wet'] + 0.1), scale=1.3)
    L.box('yard', (60, 9.2, 0.1), (13, 21.4, -0.04), yard, bevel=0)
    R.track(-40, 40, 6.2, mats, rocks=500, seed=8)
    R.warehouse(mats, mats['lamp_small'])
    L.box('fence_wall', (R.WH_X0 + 120, 0.25, 2.2), (R.WH_X0 - 60, 33.0, 1.1), mats['concrete'], bevel=0.02)
    # embankment: board-formed retaining wall with coping, gravel top, rear slope
    wall = S.mat_formed_concrete('retaining', '#8d887e')
    L.box('emb_wall', (90, 0.5, SID_Z + 0.2), (0, WALL_Y + 0.25, (SID_Z + 0.2) / 2 - 0.1), wall, bevel=0.02)
    L.box('emb_coping', (90, 0.7, 0.18), (0, WALL_Y + 0.3, SID_Z + 0.05), mats['concrete'], bevel=0.03)
    L.extrude_x('emb_fill', [(WALL_Y + 0.5, -0.1), (21.5, -0.1), (19.0, SID_Z), (WALL_Y + 0.5, SID_Z)], -45, 45, mats['ground'])
    for k in range(30):
        L.box('emb_drain%d' % k, (0.12, 0.08, 0.12), (-43 + k * 3.0, WALL_Y - 0.01, 0.6), mats['steel_dark'], bevel=0.02)
    _lift(lambda: R.track(-30, STOP_X['L'] + 0.4, SID_Y, mats, rocks=700, seed=31), SID_Z)
    _lift(lambda: R.track(SID_X['R'][0] - 2.6, STOP_X['R'] + 0.4, SID_Y, mats, rocks=700, seed=32), SID_Z)
    _lift(lambda: R.track(-45, 45, LEAD_Y, mats, sleepers=True, rocks=0, seed=33), SID_Z)
    _diag_track(-31.5, LEAD_Y, -27.0, SID_Y, SID_Z, mats, 'turnoutL')
    _diag_track(SID_X['R'][0] - 6.4, LEAD_Y, SID_X['R'][0] - 2.4, SID_Y, SID_Z, mats, 'turnoutR')
    _ground_frame(-29.0, LEAD_Y - 2.1, SID_Z, mats, 'leverL')
    _ground_frame(SID_X['R'][0] - 4.6, LEAD_Y - 2.4, SID_Z, mats, 'leverR')
    for side in 'LR':
        _buffer_stop(STOP_X[side], SID_Y, SID_Z, mats, 'stop' + side)
        for i, x in enumerate(SID_X[side]):
            _lift(lambda x=x, side=side, i=i: short_flat(x, SID_Y, mats, 'sflat%s%d' % (side, i)), SID_Z)
    for k, px in enumerate(R.POLE_X):
        _lift(lambda px=px, k=k: R.floodlight_pole(px, POLE_Y2, 14.0, mats, mats['lamp_glow'], heads=2, prefix='pole%d' % k), SID_Z)
    rnd = random.Random(41)
    pts = []
    for i in range(260):
        pts.append((rnd.uniform(-40, 40), rnd.uniform(WALL_Y + 0.75, 9.6), SID_Z, rnd.uniform(0.8, 2.0)))
    for i in range(200):
        pts.append((rnd.uniform(-40, 40), WALL_Y - 0.15 - rnd.uniform(0, 0.25), 0.0, rnd.uniform(0.9, 2.2)))
    R.grass(mats, pts, 9)


def bins(mats):
    import scenes2 as S
    for i, c in enumerate(('#c38f1d', '#3f6b8a', '#7c3a2a')):
        mats['_skip%d' % i] = L.mat_paint('skip%d' % i, c, rust=0.25, dirt=0.6, rough=0.55, scale=5, metallic=0.25, wear=0.85, streaks=0.6, fade=0.18)
    _cargo_mats(mats)
    for k, x in enumerate(BIN_X):
        skip_bin(x, BIN_Y, mats, k, 'bin%d' % k)


def lights_sort(world):
    w = R.WORLDS[world]
    el, az, strength, colour = w['sun']
    L.sky(strength=w['sky'], elev=el if w['tod'] != 'night' else -4, rot=180 - az)
    L.sun(el, az, strength=strength, angle={1: 2.0, 4: 1.5, 5: 0.5}.get(world, 1.2), color=colour)
    if w['flood'] >= 7:
        e = 5200 if world == 4 else 6500
        for px in R.POLE_X:
            L.spot((px, POLE_Y2 - 0.6, SID_Z + 13.4), (px * 0.85, 2.0, 0), e, angle=80, blend=0.7, color='#ffb066', radius=0.3)
        L.spot((R.WALL_FLOOD[0], R.WALL_FLOOD[1] - 0.4, R.WALL_FLOOD[2] - 0.1), (R.WALL_FLOOD[0], 12.0, SID_Z), e * 0.7, angle=75, blend=0.7, color='#ffc68a', radius=0.25)
        for i in range(1, 7):
            L.point((R.slot_x(i, 6), -2.6, 0.35), 18, '#ffd29a', 0.05)
        for x in BIN_X[::3]:
            L.point((x, BIN_Y - 1.4, 2.6), 25, '#ffd29a', 0.08)
    if w['flood'] >= 17:
        for mx in R.MAST_X:
            L.spot((mx, R.MAST_Y - 0.6, R.MAST_H - 0.6), (mx * 0.9, R.MAST_Y - 25, 0), 22000, angle=85, blend=0.7, color='#ffc68a', radius=0.4)


def build(world, variant):
    """variant 'menu': railyard menu camera with the S02 container set; 'sort': the sorting-variant layout."""
    import bpy
    if variant == 'menu':
        mats = R.build(MENU_VALUES, cam='menu', world=world)
        return dict(world=world, variant=variant, mats=mats)
    R._CMATS.clear()
    _SENT.clear()
    L.reset()
    mats = R.materials(world)
    R.hazard_stripes()
    R.track(-30, 30, 0, mats, rocks=3600, seed=3)
    for i in range(1, 7):
        R.flatcar(R.slot_x(i, 6), 0, mats)
    background_sort(mats, world)
    R.foreground(mats, world)
    bins(mats)
    R.far_yard(mats, world)
    if R.WORLDS[world]['tod'] == 'night':
        R.wet_ground(mats)
    R.haze(world, 'game')
    R.clouds(world)
    lights_sort(world)
    c = R.CAMERA_GAME
    L.camera(c['loc'], c['target'], lens=c['lens'], fstop=c['fstop'], focus=c['focus'])
    bpy.context.view_layer.update()
    return dict(world=world, variant=variant, mats=mats)


# ---------------------------------------------------------------- anchors

def _slot_entry(i, x, y, z_deck, w, h, label_y, label_z=0.55, key=None):
    (bx, by), (tx, ty), (ix, iy) = K.project([(x, y - 1.25, z_deck), (x, y - 1.25, z_deck + 2.59), (x, label_y, label_z)])
    e = dict(slot=i, base=K.pt((bx, by)), top=K.pt((tx, ty)), index_label=K.pt((ix, iy)), design_base=K.design((bx, by), w, h))
    if key:
        e[key[0]] = key[1]
    return e


def anchors(ctx, w, h):
    name = ('rail_menu_w%d' if ctx['variant'] == 'menu' else 'rail_sort_w%d') % ctx['world']
    out = dict(plate=name, world=ctx['world'], size=[w, h], design_view=K.view_meta(w, h))
    if ctx['variant'] == 'menu':
        cs = []
        for i in range(1, 7):
            x = R.slot_x(i, 6)
            (cx, cy), = K.project([(x, 0, R.DECK_Z + 1.3)])
            cs.append(dict(slot=i, value=MENU_VALUES[i - 1], centre=K.pt((cx, cy)), design=K.design((cx, cy), w, h)))
        out['containers'] = cs
        out['panel_area'] = dict(design=[0, 0, 640, 900], note='left darkened panel column of S02 (design units, y down)')
        out['slots'] = []
        return out
    out['slots'] = [_slot_entry(i, R.slot_x(i, 6), 0, R.DECK_Z, w, h, -2.2) for i in range(1, 7)]
    (kx, ky), = K.project([(R.slot_x(3, 6), -1.25, 5.05)])
    out['key'] = dict(slot=3, base=K.pt((kx, ky)), slot_dx_px=round(out['slots'][1]['base'][0] - out['slots'][0]['base'][0], 1))
    zs = SID_Z + R.DECK_Z
    out['sidings'] = {side: [_slot_entry(i + 1, x, SID_Y, zs, w, h, SID_Y - 1.6, SID_Z + 0.35) for i, x in enumerate(SID_X[side])] for side in 'LR'}
    out['buffer_stops'] = {side: K.pt(K.project([(STOP_X[side], SID_Y, SID_Z + 1.3)])[0]) for side in 'LR'}
    out['turnouts'] = {'L': K.pt(K.project([(-29.0, 13.8, SID_Z + 0.5)])[0]), 'R': K.pt(K.project([(SID_X['R'][0] - 4.4, 13.8, SID_Z + 0.5)])[0])}
    d = BIN_DIM
    bl = []
    for k, x in enumerate(BIN_X):
        (ox, oy), (lx, ly), (bx, by) = K.project([(x, BIN_Y, 0.1 + d['h']), (x, BIN_Y - d['d'] / 2 - 0.05, 0.1 + d['h'] * 0.5), (x, BIN_Y - d['d'] / 2, 0.0)])
        fills = [K.pt(K.project([(x, BIN_Y, 0.1 + d['t'] + 0.24 * n)])[0]) for n in (2, 3, 4, 5)]
        bl.append(dict(bin=k, opening=K.pt((ox, oy)), digit=K.pt((lx, ly)), base=K.pt((bx, by)), fill_points=fills, design_opening=K.design((ox, oy), w, h)))
    out['bins'] = bl
    return out


# ---------------------------------------------------------------- sprites

def fog(ctx, plate_png):
    world = ctx['world']
    return R.WORLDS[world]['haze'], K.sample_plate_colour(plate_png, (-110.0, 250.0, 8.6))


def add_sprite(ctx, spec):
    """Create the objects of one sprite (hidden by the caller); return crop points, centre and render mode."""
    mats = ctx['mats']
    world = ctx['world']
    ld = light_dir(world)
    sun_shadow = world in (2, 3)
    if spec['kind'] in ('siding', 'sentinel'):
        x = SID_X[spec['side']][spec['pos'] - 1]
        z = SID_Z + R.DECK_Z
        if spec['kind'] == 'siding':
            R.container(x, SID_Y, z, spec['value'], mats, name='sp_%s%d_%d_' % (spec['side'], spec['pos'], spec['value']))
        else:
            sentinel_container(x, SID_Y, z, mats, name='sp_%s%d_inf_' % (spec['side'], spec['pos']))
        c, half = (x, SID_Y, z + 1.295), (1.65, 1.42, 1.42)
        extra = K.shadow_points(c, (1.5, 1.22, 1.295), ld, z) if sun_shadow else []
        return dict(points=K.box_points(c, half, extra), centre=c, mode='shadow')
    if spec['kind'] == 'fill':
        x = BIN_X[spec['bin']]
        top = cargo(x, BIN_Y, spec['bin'], spec['level'], mats, name='sp_bin%d_f%d_' % (spec['bin'], spec['level']))
        hz = max(BIN_DIM['h'], top) / 2 + 0.05
        c = (x, BIN_Y, 0.1 + hz)
        return dict(points=K.box_points(c, (BIN_DIM['lt'] / 2 + 0.1, BIN_DIM['d'] / 2 + 0.1, hz + 0.1)), centre=c, mode='shadow')
    raise ValueError(spec)


if __name__ == '__main__':
    import argparse
    import time
    ap = argparse.ArgumentParser()
    ap.add_argument('--variant', default='sort')
    ap.add_argument('--world', type=int, default=3)
    ap.add_argument('--out', required=True)
    ap.add_argument('--w', type=int, default=800)
    ap.add_argument('--h', type=int, default=360)
    ap.add_argument('--samples', type=int, default=16)
    ap.add_argument('--demo', action='store_true', help='also place a few sprite objects (composition check)')
    a = ap.parse_args(sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else sys.argv[1:])
    ctx = build(a.world, a.variant)
    if a.demo and a.variant == 'sort':
        for i, v in enumerate((2, 7, 4), start=1):
            add_sprite(ctx, dict(kind='siding', side='L', pos=i, value=v))
        add_sprite(ctx, dict(kind='sentinel', side='L', pos=4))
        add_sprite(ctx, dict(kind='siding', side='R', pos=1, value=5))
        add_sprite(ctx, dict(kind='sentinel', side='R', pos=2))
        for b, f in ((0, 1), (3, 2), (6, 4), (9, 3)):
            add_sprite(ctx, dict(kind='fill', bin=b, level=f))
    L.render_setup(a.w, a.h, a.samples, exposure=exposure(a.world))
    L.plate_camera()
    t = time.time()
    L.render_with_mask(a.out)
    print('RENDER_SECONDS', round(time.time() - t, 1))
