"""Diszpécserközpont (A3): a 1960s dispatch room. The mimic board carries the heap as a 4-level tree of 15 bulb sockets
(position p = heap index 1..15) above a ranking row of 15 card holders (array cells A[1..15]); a dispatcher console stands
out of focus in the foreground. Keys are not lettered in the render: the enamel tags and the call cards are blank, the gdx
layer writes the numbers (vector, spec 9.4). World states (spec 9.3): 1 dark room, one bulb - 2 duty light, half the board
- 3 full board, fluorescent tubes - 4 evening duty, desk lamp - 5 rush hour, every lamp lit.

Plate: dark (unlit) bulbs in every socket, empty card holders. Sprites per world: bulb_p{i} (the lit bulb), glow_p{i}
(additive: its light on the board), card_c{i} (call card in holder i).

Usage (preview): python tools/art/dispatch.py -- --world 3 --out build/art/prev/dispatch_w3.png [--w 800 --h 360 --samples 16] [--demo]
"""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import lib3d as L  # noqa: E402
import scenes2 as S  # noqa: E402
import interior as I  # noqa: E402
import artkit as K  # noqa: E402

N = 15
BOARD_Y = 0.06
BULB_Y = -0.24
CELL_Z = 0.62
CAMERA = dict(loc=(0.0, -15.2, 2.75), target=(0.0, 0, 2.75), lens=35, fstop=5.6, focus=(0, -0.25, 2.8))
WORLDS = {
    1: dict(tubes=(), pendant=True, desk=False, indicators=0.0, status=0.0, gauges=False, exposure=1.6),
    2: dict(tubes=(0, 1), pendant=False, desk=False, indicators=0.5, status=0.25, gauges=False, exposure=0.45),
    3: dict(tubes=(0, 1, 2, 3), pendant=False, desk=False, indicators=0.6, status=0.5, gauges=False, exposure=0.0),
    4: dict(tubes=(), pendant=False, desk=True, indicators=0.4, status=0.3, gauges=True, exposure=1.1),
    5: dict(tubes=(0, 1, 2, 3), pendant=True, desk=True, indicators=1.0, status=1.0, gauges=True, exposure=0.0),
}
TUBES = [(-3.2, -1.6), (3.2, -1.6), (-3.2, -5.2), (3.2, -5.2)]


def exposure(world):
    return WORLDS[world]['exposure']


def tree_pos(i):
    """Board position (x, z) of heap index i (1-based), 4 levels."""
    d = int(math.log2(i))
    k = i - 2 ** d
    span = 8.0 / (2 ** d)
    return -4.0 + span * (k + 0.5), 4.95 - d * 1.08


def cell_x(i):
    return -3.92 + (i - 1) * 0.56


def _lit_pattern(n, frac, seed):
    """Deterministic on/off pattern with about frac of n lamps lit."""
    return [((k * 7 + seed * 3) % 10) < round(frac * 10) for k in range(n)]


def build(world, variant):
    import bpy
    cfg = WORLDS[world]
    _SP.clear()
    L.reset()
    m = I.mats_common()
    panel = L.mat_paint('panel', '#46524b', rust=0.0, dirt=0.35, rough=0.5, scale=7, metallic=0.0, wear=0.35, streaks=0.3)
    cab = L.mat_paint('cabinet', '#5a645e', rust=0.02, dirt=0.45, rough=0.5, scale=5, metallic=0.05, wear=0.5, streaks=0.4)
    m['housing'] = cab
    brass, chrome = m['brass'], L.mat_metal('chrome', '#d8d8d8', 0.12)
    glass = L.mat_thin_glass('bulbglass', '#fff8ee', rough=0.02)
    enamel = L.mat_simple('enamel', '#e9e1cb', rough=0.42, coat=0.2)
    face = L.mat_paper('gface', '#efe8d6', rough=0.6)
    black = L.mat_simple('blackp', '#2a2a2a', rough=0.45)
    bakel = L.mat_simple('bakelite', '#2b2622', rough=0.25, coat=0.7)
    filament_off = L.mat_simple('fil_off', '#6b5a44', rough=0.4, metallic=0.6)
    wall = S.mat_blockwall('blockwall')
    lino = L.mat_apron('lino', base='#6d6a5f', base2='#66635a', slab=(0.6, 0.6), joint=0.006, oil=0.2, cracks=0.0, wet=0.35, scale=3.0)
    ceil = L.mat_concrete('ceiling', '#c9c4b8', scale=1.5, rough=0.9, stains=0.15)
    L.box('wall', (24, 0.3, 8), (0, 0.55, 3.0), wall, bevel=0)
    L.box('skirting', (24, 0.05, 0.15), (0, 0.39, -0.48), cab, bevel=0.005)
    L.box('floor', (24, 18, 0.1), (0, -7, -0.6), lino, bevel=0)
    L.box('ceiling', (24, 18, 0.1), (0, -7, 6.55), ceil, bevel=0)
    for k, (fx, fy) in enumerate(TUBES):
        I.fluorescent(fx, fy, 6.42, k in cfg['tubes'], m, name='tube%d' % k)
    L.rod('conduit', (-12, 0.36, 6.1), (12, 0.36, 6.1), 0.025, L.mat_metal('conduit', '#8d8a84', rough=0.4, rust=0.15))
    # board in its cabinet
    L.box('cab_back', (9.6, 0.4, 6.2), (0, 0.3, 3.0), cab, bevel=0.04)
    L.box('board', (9.0, 0.12, 5.6), (0, BOARD_Y, 3.0), panel, bevel=0.02)
    L.box('frame_t', (9.2, 0.2, 0.12), (0, 0.0, 5.85), brass, bevel=0.02)
    L.box('frame_b', (9.2, 0.2, 0.12), (0, 0.0, 0.15), brass, bevel=0.02)
    for sx in (-4.65, 4.65):
        L.box('frame_s', (0.1, 0.2, 5.8), (sx, 0.0, 3.0), brass, bevel=0.015)
    for k in range(24):
        L.cyl('screw%d' % k, 0.025, 0.01, (-4.4 + (k % 12) * 0.8, -0.005, 5.72 if k < 12 else 0.28), chrome, rot=(math.pi / 2, 0, 0), verts=16)
    L.box('titleplate', (2.6, 0.012, 0.22), (0, -0.002, 5.55), enamel, bevel=0.004)
    status = _lit_pattern(12, cfg['status'], world)
    for k in range(12):
        sx = -4.2 + k * 0.52 if k < 6 else 1.6 + (k - 6) * 0.52
        on = status[k]
        col = '#69e06b' if k % 4 else '#ffb347'
        L.sphere('status%d' % k, 0.045, (sx, -0.03, 5.55), L.mat_simple('st%d' % k, col, emission=col, strength=5 if on else 0.0, rough=0.2), sub=2)
    # heap tree: wires, sockets, dark bulbs, blank tags
    for i in range(1, N + 1):
        for c in (2 * i, 2 * i + 1):
            if c <= N:
                (x0, z0), (x1, z1) = tree_pos(i), tree_pos(c)
                L.rod('wire', (x0, -0.03, z0), (x1, -0.03, z1), 0.02, brass, verts=12)
    for i in range(1, N + 1):
        x, z = tree_pos(i)
        L.cyl('socket%d' % i, 0.29, 0.12, (x, -0.06, z), brass, rot=(math.pi / 2, 0, 0), verts=48, bevel=0.01)
        L.sphere('bulb%d' % i, 0.23, (x, BULB_Y, z), glass, sub=4)
        L.sphere('filoff%d' % i, 0.05, (x, BULB_Y, z), filament_off, sub=2)
        L.box('tagrim%d' % i, (0.56, 0.012, 0.27), (x, -0.075, z - 0.43), brass, bevel=0.006)
        L.box('tag%d' % i, (0.5, 0.012, 0.21), (x, -0.083, z - 0.43), enamel, bevel=0.004)
    # ranking row: brass card holders with a dark slot, index numbers stamped below (numbers only)
    slot = L.mat_simple('holder_slot', '#1f1d1a', rough=0.6)
    stamp = L.mat_simple('stamp', '#f0e6cc', rough=0.5)
    for i in range(1, N + 1):
        x = cell_x(i)
        L.box('cellrim%d' % i, (0.52, 0.03, 0.56), (x, -0.015, CELL_Z), brass, bevel=0.01)
        L.box('cellslot%d' % i, (0.46, 0.03, 0.4), (x, -0.03, CELL_Z + 0.02), slot, bevel=0.006)
        L.text('ci%d' % i, str(i), 0.09, (x, -0.032, CELL_Z - 0.33), font=L.FONT_INTER_SB, mat=stamp, extrude=0.0006)
    # side cabinets: gauges, toggles, indicator lamps (outside the action-safe area)
    ind = _lit_pattern(16, cfg['indicators'], world + 1)
    for side in (-1, 1):
        cx = side * 7.0
        L.box('sidecab%d' % side, (4.2, 0.7, 6.0), (cx, 0.15, 2.4), cab, bevel=0.04)
        gface = L.mat_paper('gface_lit', '#efe8d6', rough=0.6) if not cfg['gauges'] else L.mat_simple('gface_glow', '#efe6cf', emission='#ffe6b0', strength=0.15)
        for r_ in range(3):
            for c_ in range(3):
                S.gauge('g%d%d%d' % (side + 1, r_, c_), cx - 1.2 + c_ * 1.2, 4.6 - r_ * 1.05, -0.2, 0.36, brass, gface, black, glass, angle=((r_ * 3 + c_ * 7 + side) % 9) / 9)
        for k in range(8):
            tx = cx - 1.5 + k * 0.43
            L.box('swplate%d%d' % (side + 1, k), (0.26, 0.02, 0.34), (tx, -0.205, 1.35), chrome, bevel=0.005)
            L.rod('toggle%d%d' % (side + 1, k), (tx, -0.22, 1.35), (tx, -0.38, 1.35 + (0.1 if (k + side) % 3 else -0.1)), 0.018, chrome, verts=10)
            on = ind[(k + (8 if side > 0 else 0))]
            col = '#ffb347' if k % 3 else '#69e06b'
            L.sphere('lamp%d%d' % (side + 1, k), 0.045, (tx, -0.22, 1.72), L.mat_simple('ind%d%d' % (side + 1, k), col, emission=col, strength=4 if on else 0.0), sub=2)
    # dispatcher console in the foreground (out of focus)
    desk = L.mat_wood('desk', '#5b3b24', '#2e1d10', rough=0.35, scale=2.5, weather=0)
    L.box('console', (11, 1.2, 0.9), (0, -3.4, -0.15), cab, bevel=0.03)
    L.box('consoletop', (11.2, 1.4, 0.06), (0, -3.4, 0.33), desk, bevel=0.01)
    L.cyl('phone_base', 0.22, 0.12, (-3.2, -3.3, 0.42), bakel, verts=40, r2=0.18)
    L.cyl('dial', 0.13, 0.02, (-3.2, -3.38, 0.49), chrome, rot=(math.radians(-30), 0, 0), verts=40)
    L.box('handset', (0.5, 0.11, 0.08), (-3.2, -3.2, 0.56), bakel, bevel=0.03)
    L.box('logbook', (0.6, 0.42, 0.04), (2.8, -3.3, 0.38), L.mat_paper('lb', '#e8dcc0'), bevel=0.004, rot=(0, 0, math.radians(-6)))
    L.cyl('mug', 0.07, 0.16, (3.6, -3.1, 0.44), L.mat_simple('mug', '#d9d2c4', rough=0.3, coat=0.4), verts=32)
    I.desk_lamp(1.6, -3.0, 0.36, cfg['desk'], m, name='desklamp', target=(1.4, -3.6, 0.36), energy=60,
                shade=L.mat_simple('greenglass', '#1f5a3a', rough=0.15, coat=0.6))
    I.pendant(-5.4, -2.2, 6.5, 2.3, cfg['pendant'], m, name='pendant', energy=260)
    if cfg['desk']:
        L.area((1.6, -3.4, 1.4), (0, 0, 2.5), 1.0, 40, '#ffd39a')
    L.world_color('#0b0d12', 0.25)
    if world == 1:
        L.area((0, -9, 2.5), (0, 0, 2.5), 6, 90, '#9fb4d8')          # dawn through the doorway behind the camera
    else:
        L.area((0, -9, 2.5), (0, 0, 2.5), 6, 70 if world == 4 else 35, '#ffe6c8')
    c = CAMERA
    L.camera(c['loc'], c['target'], lens=c['lens'], fstop=c['fstop'], focus=c['focus'])
    bpy.context.view_layer.update()
    return dict(world=world, variant=variant, mats=dict(glass=glass, enamel=enamel))


def anchors(ctx, w, h):
    out = dict(plate='dispatch_w%d' % ctx['world'], world=ctx['world'], size=[w, h], design_view=K.view_meta(w, h))
    tree = []
    for i in range(1, N + 1):
        x, z = tree_pos(i)
        (bx, by), (tx, ty) = K.project([(x, BULB_Y, z), (x, -0.09, z - 0.43)])
        parent = None if i == 1 else K.pt(K.project([(tree_pos(i // 2)[0], BULB_Y, tree_pos(i // 2)[1])])[0])
        tree.append(dict(index=i, bulb=K.pt((bx, by)), tag=K.pt((tx, ty)), parent=parent, design_bulb=K.design((bx, by), w, h)))
    cells = []
    for i in range(1, N + 1):
        x = cell_x(i)
        (cx, cy), (bx, by), (tx, ty), (lx, ly) = K.project([(x, -0.06, CELL_Z + 0.02), (x, -0.06, CELL_Z - 0.26), (x, -0.06, CELL_Z + 0.3), (x, -0.04, CELL_Z - 0.33)])
        cells.append(dict(slot=i, base=K.pt((bx, by)), top=K.pt((tx, ty)), index_label=K.pt((lx, ly)), card=K.pt((cx, cy)), design_base=K.design((bx, by), w, h)))
    out['tree'] = tree
    out['slots'] = cells
    out['title_plate'] = K.pt(K.project([(0, -0.01, 5.55)])[0])
    return out


_SP = {}


def add_sprite(ctx, spec):
    if 'm' not in _SP:
        _SP['m'] = dict(fil=L.mat_simple('fil_on', '#ffd59a', emission='#ffb45a', strength=40),
                        card=L.mat_paper('callcard', '#f1e9d6', rough=0.8),
                        rule=L.mat_simple('cardrule', '#b9584a', rough=0.6))
    sm = _SP['m']
    if spec['kind'] == 'bulb':
        x, z = tree_pos(spec['pos'])
        L.sphere('litbulb%d' % spec['pos'], 0.232, (x, BULB_Y, z), ctx['mats']['glass'], sub=4)
        L.sphere('fil%d' % spec['pos'], 0.06, (x, BULB_Y, z), sm['fil'], sub=3)
        c = (x, BULB_Y, z)
        return dict(points=K.box_points(c, (0.26, 0.26, 0.26)), centre=c, mode='shadow')
    if spec['kind'] == 'glow':
        x, z = tree_pos(spec['pos'])
        lt = L.point((x, BULB_Y - 0.05, z), 6.0, '#ffb46a', 0.06)
        lt.visible_camera = False
        c = (x, -0.05, z)
        return dict(points=K.box_points(c, (1.0, 0.1, 0.85)), centre=c, mode='emission')
    if spec['kind'] == 'card':
        x = cell_x(spec['pos'])
        L.box('card%d' % spec['pos'], (0.42, 0.006, 0.34), (x, -0.05, CELL_Z + 0.04), sm['card'], bevel=0.002)
        L.box('cardrule%d' % spec['pos'], (0.36, 0.002, 0.012), (x, -0.054, CELL_Z + 0.17), sm['rule'], bevel=0)
        c = (x, -0.05, CELL_Z + 0.04)
        return dict(points=K.box_points(c, (0.23, 0.03, 0.2)), centre=c, mode='shadow', anchors={'number': (x, -0.055, CELL_Z + 0.02)})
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
        for p in range(1, 11):
            add_sprite(ctx, dict(kind='bulb', pos=p))
            add_sprite(ctx, dict(kind='glow', pos=p))
            add_sprite(ctx, dict(kind='card', pos=p))
    L.render_setup(a.w, a.h, a.samples, exposure=exposure(a.world))
    L.plate_camera()
    t = time.time()
    L.render_with_mask(a.out)
    print('RENDER_SECONDS', round(time.time() - t, 1))
