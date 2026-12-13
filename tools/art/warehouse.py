"""Raktárváros (A4): a storage hall. The memory of the list / pointer view is a row of floor bays 0-12 (bay 0 = the
sentinel bay with hatched marking, bays 1-12 = memory cells / array slots), each with an empty Euro pallet; a node is a crate
on its pallet. Pointers (next, prev, child, sibling) are vector arrows of the gdx layer between the hook anchors; keys go on
the blank label plate (vector). Racks of stock behind, a forklift parked at the side.
World states (spec 9.3): 1 closed hall, dust in a sun shaft - 2 skylight daylight, few crates - 3 full racks, forklift -
4 evening shift, yellow lamps - 5 night loading, flashing beacons.

Sprites per world: crate_b{1..12}, sentinel_b0.
Usage (preview): python tools/art/warehouse.py -- --world 3 --out build/art/prev/warehouse_w3.png [--w 800 --h 360 --samples 16] [--demo]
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

BAYS = 13
BAY_DX = 1.6
BAY_Y = 0.0
PAL = dict(w=1.0, d=1.2, h=0.144)
CRATE = dict(w=0.9, d=1.0, h=0.82)
RACK_Y = 6.4
CAMERA = dict(loc=(0.0, -16.0, 4.5), target=(0.0, 3.0, 2.4), lens=28, fstop=8, focus=(0, -0.3, 0.6))
WORLDS = {
    1: dict(stock=0.7, highbay=False, sodium=False, skylight=0.0, beam=True, forklift=False, beacons=False, exposure=1.6),
    2: dict(stock=0.25, highbay=False, sodium=False, skylight=1.0, beam=False, forklift=False, beacons=False, exposure=0.3),
    3: dict(stock=1.0, highbay=True, sodium=False, skylight=0.6, beam=False, forklift=True, beacons=False, exposure=0.0),
    4: dict(stock=1.0, highbay=True, sodium=True, skylight=0.0, beam=False, forklift=True, beacons=False, exposure=0.4),
    5: dict(stock=1.0, highbay=True, sodium=False, skylight=0.0, beam=False, forklift=True, beacons=True, exposure=0.2),
}


def exposure(world):
    return WORLDS[world]['exposure']


def bay_x(b):
    return (b - (BAYS - 1) / 2) * BAY_DX


def pallet(x, y, mat, name, z=0.0):
    w, d, h = PAL['w'], PAL['d'], PAL['h']
    for k in range(5):
        L.box(name + '_top%d' % k, (0.1 + 0.045 * (k in (0, 4)), d, 0.022), (x - w / 2 + 0.07 + k * (w - 0.14) / 4, y, z + h - 0.011), mat, bevel=0.004)
    for sx in (-1, 0, 1):
        L.box(name + '_str%d' % sx, (0.1, d, 0.022), (x + sx * (w / 2 - 0.05), y, z + h - 0.033), mat, bevel=0.004)
        for sy in (-1, 0, 1):
            L.box(name + '_blk', (0.1, 0.14, 0.078), (x + sx * (w / 2 - 0.05), y + sy * (d / 2 - 0.07), z + 0.061), mat, bevel=0.006)
        L.box(name + '_bot%d' % sx, (0.1, d, 0.022), (x + sx * (w / 2 - 0.05), y, z + 0.011), mat, bevel=0.004)


def crate(x, y, z, mats, name, sentinel=False):
    """Slatted wooden crate (or the black steel sentinel box) with a blank label plate and two pointer hooks."""
    w, d, h = CRATE['w'], CRATE['d'], CRATE['h']
    body = mats['sentinel'] if sentinel else mats['crate']
    frame = mats['band'] if sentinel else mats['crate_frame']
    L.box(name + '_body', (w - 0.04, d - 0.04, h - 0.04), (x, y, z + h / 2), body, bevel=0.012)
    if not sentinel:
        for k in range(4):
            L.box(name + '_slat%d' % k, (w, 0.025, 0.12), (x, y - d / 2 - 0.004, z + 0.1 + k * 0.205), frame, bevel=0.006)
        for sx in (-1, 1):
            L.box(name + '_batten', (0.08, 0.035, h), (x + sx * (w / 2 - 0.04), y - d / 2 - 0.012, z + h / 2), frame, bevel=0.006)
            L.box(name + '_battenS', (0.035, d, 0.08), (x + sx * (w / 2 + 0.002), y, z + h - 0.06), frame, bevel=0.006)
    else:
        L.box(name + '_band', (w + 0.01, d + 0.01, 0.12), (x, y, z + h * 0.62), frame, bevel=0.01)
    L.box(name + '_plate', (0.42, 0.008, 0.26), (x, y - d / 2 - 0.03, z + h * 0.42), mats['label'], bevel=0.004)
    for sx, nm in ((1, 'next'), (-1, 'prev')):
        L.torus(name + '_hook' + nm, 0.055, 0.012, (x + sx * 0.3, y - d / 2 - 0.035, z + h - 0.09), mats['hook'], rot=(math.pi / 2, 0, 0))
    return dict(next=(x + 0.3, y - d / 2 - 0.035, z + h - 0.09), prev=(x - 0.3, y - d / 2 - 0.035, z + h - 0.09),
                key=(x, y - d / 2 - 0.035, z + h * 0.42))


def forklift(x, y, rot, mats, beacon_on, name='fork'):
    import bpy
    before = set(o.name for o in bpy.data.objects)
    yel = mats['fork_paint']
    L.box(name + '_body', (1.1, 2.0, 0.9), (0, 0.2, 0.75), yel, bevel=0.06)
    L.box(name + '_cw', (1.12, 0.45, 0.8), (0, 1.25, 0.85), mats['fork_dark'], bevel=0.08)
    L.box(name + '_seat', (0.5, 0.5, 0.15), (0, 0.5, 1.35), mats['fork_dark'], bevel=0.05)
    for sx in (-0.5, 0.5):
        for sy in (-0.45, 1.05):
            L.cyl(name + '_wheel', 0.3 if sy < 0 else 0.25, 0.22, (sx * 1.05, sy, 0.3 if sy < 0 else 0.25), mats['rubber'], rot=(0, math.pi / 2, 0), verts=32)
        L.rod(name + '_guard', (sx, -0.25, 1.2), (sx, -0.25, 2.2), 0.03, mats['fork_dark'])
        L.rod(name + '_guardB', (sx, 1.0, 1.2), (sx, 1.0, 2.2), 0.03, mats['fork_dark'])
        L.box(name + '_mast', (0.09, 0.12, 2.6), (sx * 0.9, -0.95, 1.35), mats['fork_dark'], bevel=0.01)
        L.box(name + '_tine', (0.12, 1.1, 0.05), (sx * 0.6, -1.6, 0.1), mats['fork_dark'], bevel=0.01)
    L.box(name + '_roof', (1.05, 1.35, 0.05), (0, 0.38, 2.22), mats['fork_dark'], bevel=0.01)
    L.box(name + '_carriage', (1.0, 0.08, 0.5), (0, -1.05, 0.35), mats['fork_dark'], bevel=0.01)
    L.rod(name + '_wheelc', (0, -0.05, 1.3), (0, -0.25, 1.55), 0.015, mats['fork_dark'])
    I.beacon(0.35, 0.9, 2.25, beacon_on, mats, name=name + '_beacon')
    for o in bpy.data.objects:
        if o.name not in before and o.parent is None:
            px, py = o.location.x, o.location.y
            c, s = math.cos(rot), math.sin(rot)
            o.location.x, o.location.y = x + c * px - s * py, y + s * px + c * py
            if o.rotation_mode == 'QUATERNION':
                from mathutils import Quaternion
                o.rotation_quaternion = Quaternion((0, 0, 1), rot) @ o.rotation_quaternion
            else:
                o.rotation_euler.z += rot


def rack_bay(x0, x1, y, mats, stock, rnd, name):
    for xx in (x0, x1):
        for dy in (-0.55, 0.55):
            L.box(name + '_post', (0.09, 0.09, 6.4), (xx, y + dy, 3.2), mats['rack'], bevel=0.01)
        for k in range(8):
            L.rod(name + '_brace', (xx, y - 0.55, 0.2 + k * 0.8), (xx, y + 0.55, 0.6 + k * 0.8), 0.015, mats['rack'], verts=6)
    for z in (1.7, 3.4, 5.1):
        for dy in (-0.55, 0.55):
            L.box(name + '_beam', (x1 - x0, 0.06, 0.14), ((x0 + x1) / 2, y + dy, z), mats['beam'], bevel=0.01)
    levels = (0.0, 1.77, 3.47, 5.17)
    for zl in levels:
        z = zl + (0.07 if zl > 0 else 0.0)
        for k in range(2):
            if rnd.random() > stock:
                continue
            px = x0 + (x1 - x0) * (0.27 + 0.46 * k)
            pallet(px, y, mats['pallet'], name + '_pal', z=z)
            hh = rnd.uniform(0.7, 1.25)
            kind = rnd.random()
            if kind < 0.45:
                L.box(name + '_wrap', (0.98, 1.15, hh), (px, y, z + 0.144 + hh / 2), mats['wrap%d' % rnd.randrange(3)], bevel=0.05)
            elif kind < 0.8:
                for j in range(4):
                    L.box(name + '_ctn', (0.47, 0.57, hh / 2 - 0.01), (px + (j % 2 - 0.5) * 0.49, y + (j // 2 - 0.5) * 0.0, z + 0.144 + (j // 2 + 0.5) * hh / 2),
                          mats['carton%d' % rnd.randrange(3)], bevel=0.01)
            else:
                L.cyl(name + '_drum', 0.3, 0.88, (px - 0.2, y, z + 0.144 + 0.44), mats['drum'], verts=32)
                L.cyl(name + '_drum', 0.3, 0.88, (px + 0.25, y + 0.1, z + 0.144 + 0.44), mats['drum'], verts=32)
    return levels


def build(world, variant):
    import bpy
    cfg = WORLDS[world]
    _SP.clear()
    L.reset()
    rnd = random.Random(77)
    m = I.mats_common()
    m.update(dict(
        floor=L.mat_apron('hallfloor', base='#8a877f', base2='#827f78', slab=(6.0, 6.0), joint=0.008, oil=0.35, cracks=0.4, wet=0.0, scale=1.6),
        line=L.mat_paint('lineyel', '#d9a91e', rust=0.0, dirt=0.5, rough=0.6, scale=12, metallic=0.0, wear=0.9, streaks=0.0),
        linew=L.mat_paint('linewht', '#d8d6cf', rust=0.0, dirt=0.5, rough=0.6, scale=12, metallic=0.0, wear=0.9, streaks=0.0),
        crate=L.mat_wood('crate', '#b08a5a', '#6a4d2c', rough=0.75, scale=3, weather=0.15),
        crate_frame=L.mat_wood('crateframe', '#9c7a4f', '#5e4428', rough=0.8, scale=3, weather=0.25),
        pallet=L.mat_wood('pallet', '#9a7a52', '#5a4128', rough=0.85, scale=2, weather=0.35),
        sentinel=L.mat_paint('sentinel', '#1f1f1f', rust=0.15, dirt=0.4, rough=0.45, scale=8, metallic=0.3, wear=0.7),
        band=L.mat_paint('band', '#d9a91e', rust=0.1, dirt=0.4, rough=0.5, scale=8, metallic=0.2, wear=0.8),
        label=L.mat_paper('label', '#f2efe6'),
        hook=L.mat_metal('hook', '#9aa0a4', 0.35, rust=0.2),
        rack=L.mat_paint('rack', '#2e5f9e', rust=0.03, dirt=0.4, scale=8, wear=0.6),
        beam=L.mat_paint('beam', '#e0741f', rust=0.03, dirt=0.4, scale=8, wear=0.7),
        drum=L.mat_paint('drum', '#2f5d8c', rust=0.25, dirt=0.5, scale=4, metallic=0.4, wear=0.8),
        fork_paint=L.mat_paint('forkpaint', '#e2a91b', rust=0.05, dirt=0.55, rough=0.4, scale=5, metallic=0.2, wear=0.7, streaks=0.5),
        fork_dark=L.mat_paint('forkdark', '#2b2d2f', rust=0.1, dirt=0.5, scale=5, metallic=0.4, wear=0.6),
        rubber=L.mat_simple('rubber', '#1e1e1e', rough=0.8),
        clad=L.mat_paint('clad', '#9aa3a6', rust=0.05, dirt=0.55, rough=0.5, corrugate=0.8, rib=0.2, axis='X', scale=1.2, wear=0.3, streaks=0.8),
        blockwall=S.mat_blockwall('wallblock', '#b5ae9f'),
        roof=L.mat_paint('roof', '#6d7377', rust=0.1, dirt=0.5, corrugate=0.6, rib=0.25, axis='Y', scale=1, wear=0.2),
        steel=L.mat_paint('steel', '#3a3d40', rust=0.15, dirt=0.4, rough=0.55, metallic=0.4, scale=5, wear=0.6),
        glazing=L.mat_thin_glass('glazing', '#e8f0f4', rough=0.05),
    ))
    for i, c in enumerate(('#cbbfa6', '#9db0b8', '#c7b88f')):
        m['wrap%d' % i] = L.mat_paint('wrap%d' % i, c, rust=0, dirt=0.3, rough=0.25, scale=3, corrugate=0.08, rib=0.05, axis='Z', metallic=0, wear=0.0, streaks=0.2)
    for i, c in enumerate(('#a5865c', '#8f7350', '#b39a72')):
        m['carton%d' % i] = S.mat_boxboard('carton%d' % i, c)
    # hall shell
    L.box('floor', (44, 34, 0.1), (0, 2, -0.05), m['floor'], bevel=0)
    L.box('backwall_low', (44, 0.3, 2.4), (0, 9.6, 1.2), m['blockwall'], bevel=0)
    L.box('backwall', (44, 0.2, 7.2), (0, 9.6, 6.0), m['clad'], bevel=0)
    for sx in (-1, 1):
        L.box('sidewall', (0.3, 34, 9.6), (sx * 18.0, 2, 4.8), m['blockwall'], bevel=0)
    L.box('roof', (44, 34, 0.2), (0, 2, 9.7), m['roof'], bevel=0)
    for k in range(-3, 4):
        L.box('truss', (0.3, 30, 0.5), (k * 5.5, 2, 9.3), m['steel'], bevel=0.02)
    for k in range(-3, 4):
        L.box('column', (0.35, 0.35, 9.6), (k * 5.5, 9.25, 4.8), m['steel'], bevel=0.02)
    # high windows on the back wall (sun shaft source in world 1)
    for k in range(8):
        L.box('win', (2.2, 0.08, 1.0), (-15.4 + k * 4.4, 9.48, 8.2), m['glazing'], bevel=0.005)
    # racks behind the bay row
    rnd_stock = random.Random(5)
    for k in range(6):
        x0 = -12.6 + k * 4.2
        rack_bay(x0, x0 + 4.2, RACK_Y, m, cfg['stock'], rnd_stock, 'rack%d' % k)
    # floor bay row: painted outlines, numbers, the hatched sentinel bay, empty pallets
    for b in range(BAYS):
        x = bay_x(b)
        for sx in (-1, 1):
            L.box('bayline', (0.06, 1.7, 0.004), (x + sx * BAY_DX / 2, BAY_Y + 0.1, 0.002), m['line'], bevel=0)
        L.box('bayfront', (BAY_DX - 0.1, 0.06, 0.004), (x, BAY_Y - 0.78, 0.002), m['line'], bevel=0)
        L.text('bayno%d' % b, str(b), 0.5, (x, BAY_Y - 1.25, 0.006), rot=(0, 0, 0), font=L.FONT_ANTON, mat=m['linew'], extrude=0.0005)
        if b == 0:
            for k in range(6):
                L.box('hatch%d' % k, (0.09, 1.9, 0.004), (x - 0.62 + k * 0.25, BAY_Y + 0.1, 0.003), m['line'], bevel=0, rot=(0, 0, 0.6))
        pallet(x, BAY_Y, m['pallet'], 'bay%d_pal' % b)
    L.box('aisle_l', (44, 0.1, 0.004), (0, -2.4, 0.002), m['line'], bevel=0)
    L.box('aisle_r', (44, 0.1, 0.004), (0, 3.2, 0.002), m['line'], bevel=0)
    # side props: forklift, stretch-wrapped pallets, a cage of empties (outside the action-safe area)
    if cfg['forklift']:
        forklift(12.4, -0.9, math.radians(-25), m, cfg['beacons'], 'fork')
    for k in range(3):
        pallet(-12.4 + k * 0.2, 1.6 - k * 1.4, m['pallet'], 'side_pal%d' % k)
        L.box('side_wrap%d' % k, (0.98, 1.15, 1.1), (-12.4 + k * 0.2, 1.6 - k * 1.4, 0.144 + 0.55), m['wrap%d' % k], bevel=0.05)
    for k in range(6):
        L.box('stackpal%d' % k, (1.0, 1.2, 0.144), (-12.6, -3.0, 0.072 + k * 0.146), m['pallet'], bevel=0.01, rot=(0, 0, rnd.uniform(-0.04, 0.04)))
    # lighting
    for k in range(-2, 3):
        for y in (-1.0, 5.0):
            I.highbay(k * 6.0, y, 8.2, cfg['highbay'], m, name='hb%d_%d' % (k, int(y)), energy=1100 if not cfg['sodium'] else 900,
                      colour='#ffb35a' if cfg['sodium'] else '#f4f1ea')
    if cfg['skylight'] > 0:
        for k in range(-2, 3):
            L.area((k * 6.5, 2.0, 9.55), (k * 6.5, 2.0, 0), 3.0, 900 * cfg['skylight'], '#dfe8ff', size_y=1.6)
            L.box('skylight%d' % k, (3.0, 1.6, 0.05), (k * 6.5, 2.0, 9.62), L.mat_simple('sky%d' % k, '#dfe8ff', emission='#dfe8ff', strength=3 * cfg['skylight']), bevel=0)
    if cfg['beam']:
        L.spot((-8.4, 14.15, 12.3), (-3.0, 0.5, 0.0), 60000, angle=5, blend=0.15, color='#ffd9a8', radius=0.05)
        I.dust_beam((-6.6, 9.6, 8.2), (-3.0, 0.5, 0.0), 0.6, 0.05, 'dustbeam')
        for k in range(8):
            L.area((-15.4 + k * 4.4, 9.2, 8.2), (-15.4 + k * 4.4, 0, 0), 2.0, 70, '#aebfd8', size_y=1.0)
        L.area((0, -14, 6), (0, 2, 1), 8, 60, '#7f8fa8')
    if cfg['beacons']:
        I.beacon(16.2, 6.5, 4.2, True, m, name='dockbeacon')
        L.spot((16.5, -2.0, 5.5), (10.0, 2.0, 0), 1800, angle=60, blend=0.6, color='#cfe0ff', radius=0.2)
    L.world_color('#1a1c20', 0.2)
    L.area((0, -16, 4.0), (0, 0, 1.0), 10, 120 if world in (2, 3) else 50, '#ffe9cf')
    c = CAMERA
    L.camera(c['loc'], c['target'], lens=c['lens'], fstop=c['fstop'], focus=c['focus'])
    bpy.context.view_layer.update()
    return dict(world=world, variant=variant, mats=m)


def anchors(ctx, w, h):
    out = dict(plate='warehouse_w%d' % ctx['world'], world=ctx['world'], size=[w, h], design_view=K.view_meta(w, h))
    slots = []
    for b in range(BAYS):
        x = bay_x(b)
        z = PAL['h']
        d = CRATE['d']
        hh = CRATE['h']
        pts = K.project([(x, BAY_Y - d / 2, z), (x, BAY_Y - d / 2, z + hh), (x, BAY_Y - 1.2, 0.0), (x + 0.3, BAY_Y - d / 2 - 0.035, z + hh - 0.09),
                         (x - 0.3, BAY_Y - d / 2 - 0.035, z + hh - 0.09), (x, BAY_Y - d / 2 - 0.035, z + hh * 0.42)])
        slots.append(dict(slot=b, base=K.pt(pts[0]), top=K.pt(pts[1]), index_label=K.pt(pts[2]), next_hook=K.pt(pts[3]), prev_hook=K.pt(pts[4]),
                          key_label=K.pt(pts[5]), sentinel=(b == 0), design_base=K.design(pts[0], w, h)))
    out['slots'] = slots
    return out


_SP = {}


def add_sprite(ctx, spec):
    b = spec['bay']
    x = bay_x(b)
    hooks = crate(x, BAY_Y, PAL['h'], ctx['mats'], 'sp_crate%d' % b, sentinel=(spec['kind'] == 'sentinel'))
    c = (x, BAY_Y, PAL['h'] + CRATE['h'] / 2)
    return dict(points=K.box_points(c, (0.55, 0.62, CRATE['h'] / 2 + 0.06)), centre=c, mode='shadow', anchors=hooks)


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
    ctx = build(a.world, 'game')
    if a.demo:
        add_sprite(ctx, dict(kind='sentinel', bay=0))
        for b in (1, 2, 4, 5, 8, 11):
            add_sprite(ctx, dict(kind='crate', bay=b))
    L.render_setup(a.w, a.h, a.samples, exposure=exposure(a.world))
    L.plate_camera()
    t = time.time()
    L.render_with_mask(a.out)
    print('RENDER_SECONDS', round(time.time() - t, 1))
