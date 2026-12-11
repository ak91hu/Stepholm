import os, sys, math, random
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))) if os.path.basename(os.path.dirname(os.path.abspath(__file__))) == 'gate' else os.path.dirname(os.path.abspath(__file__)))
import lib3d as L

VALUE_COLORS = {1: '#2D5DA8', 2: '#1F8A8A', 3: '#3E8E41', 4: '#C9A227', 5: '#D9762B', 6: '#B23A2E', 7: '#7A4BA8', 8: '#5B6770'}
SLOT_DX = 4.3
DECK_Z = 1.22
CAMERA_GAME = dict(loc=(-1.0, -27.5, 8.6), target=(0.6, 0.6, 4.3), lens=34, fstop=11, focus=(0, -1, 2.5))

# World states (spec 9.3). sun = (elevation deg, azimuth deg, strength, colour); azimuth: lib3d.sun convention
# (light travels toward -sin(az), +cos(az) in x/y). sky rotation follows the sun (180 - az).
WORLDS = {
    1: dict(tod='dawn', sun=(1.2, -84, 0.9, '#ffb88a'), sky=0.16, haze=0.010, haze_h=9.0, far_cars=0, exposure=0.4, wet=0.3, flood=0),
    2: dict(tod='morning', sun=(8.0, -77, 3.0, '#ffd6a8'), sky=0.15, haze=0.0012, haze_h=60.0, far_cars=3, exposure=0.0, wet=0.12, flood=0),
    3: dict(tod='day', sun=(16.0, -70, 3.8, '#ffdcb4'), sky=0.16, haze=0.0004, haze_h=60.0, far_cars=7, exposure=0.0, wet=0.08, flood=0),
    4: dict(tod='dusk', sun=(0.8, 78, 1.6, '#ff8a4a'), sky=0.12, haze=0.0006, haze_h=60.0, far_cars=7, exposure=0.0, wet=0.12, flood=7),
    5: dict(tod='night', sun=(25.0, 40, 0.25, '#a9c1ff'), sky=0.05, haze=0.0008, haze_h=60.0, far_cars=9, exposure=1.6, wet=1.0, flood=17),
}
TOD_WORLD = {'dawn': 1, 'morning': 2, 'day': 3, 'dusk': 4, 'night': 5}

WH_X0, WH_X1, WH_Y, WH_H = -16.0, 42.0, 26.0, 10.6
# seen from the game camera every pole falls on the wall between two bays (never over a bay number)
POLE_X = (-23.0, -11.75, -4.05, 3.6, 11.3, 18.95)
POLE_Y = 13.5
MAST_X = tuple(-92 + k * 20 for k in range(10))
MAST_Y, MAST_H = 62.0, 30.0
WALL_FLOOD = (2.5, WH_Y - 0.5, 9.4)


def slot_x(i, n=6):
    return (i - (n + 1) / 2) * SLOT_DX


def _surface_z(y):
    """Ballast bed height (trapezoid: top +-1.8 m at z 0.30, toe +-2.5 m at z -0.02)."""
    ay = abs(y)
    if ay <= 1.8:
        return 0.30
    return max(-0.02, 0.30 - (ay - 1.8) * 0.32 / 0.7)


def track(x0, x1, y, mats, sleepers=True, rocks=0, seed=1, bed=True):
    if bed:
        prof = [(-2.5, -0.02), (2.5, -0.02), (1.8, 0.30), (-1.8, 0.30)]
        L.extrude_x('ballast', prof, x0, x1, mats['gravel'], loc_y=y)
    else:
        L.box('ballast', (x1 - x0, 4.2, 0.35), ((x0 + x1) / 2, y, 0.12), mats['gravel'], bevel=0.12, seg=3)
    for s in (-0.7175, 0.7175):
        L.box('rail', (x1 - x0, 0.075, 0.16), ((x0 + x1) / 2, y + s, 0.47), mats['rail'], bevel=0.012)
        L.box('railfoot', (x1 - x0, 0.15, 0.03), ((x0 + x1) / 2, y + s, 0.405), mats['rail'], bevel=0.008)
    rnd = random.Random(seed)
    if sleepers:
        x = x0 + 0.3
        k = 0
        while x < x1:
            L.box('sleeper%d' % k, (0.24 + rnd.uniform(-0.01, 0.02), 2.6, 0.16), (x + rnd.uniform(-0.03, 0.03), y + rnd.uniform(-0.04, 0.04), 0.33),
                  mats['wood'], bevel=0.02, rot=(0, 0, rnd.uniform(-0.015, 0.015)))
            if rocks:
                for s in (-0.7175, 0.7175):
                    L.box('chair', (0.2, 0.32, 0.04), (x, y + s, 0.42), mats['steel_dark'], bevel=0.006)
            x += 0.62
            k += 1
    if rocks:
        meshes = mats['rock_meshes']
        for i in range(rocks):
            ry = rnd.uniform(-2.45, 2.45)
            rx = rnd.uniform(x0, x1)
            s = rnd.uniform(0.026, 0.065)
            z = _surface_z(ry) + s * 0.25
            L.instance('rock', meshes[i % len(meshes)], (rx, y + ry, z), (s * rnd.uniform(0.8, 1.3), s * rnd.uniform(0.8, 1.3), s * rnd.uniform(0.45, 0.8)),
                       (rnd.random() * 6.28, rnd.random() * 6.28, rnd.random() * 6.28))


def bogie(x, y, mats, prefix=''):
    L.box(prefix + 'bogie', (2.0, 2.05, 0.32), (x, y, 0.78), mats['steel_dark'], bevel=0.03)
    for dx in (-0.62, 0.62):
        for dy in (-0.7175, 0.7175):
            L.cyl(prefix + 'wheel', 0.42, 0.13, (x + dx, y + dy, 0.92 - 0.38), mats['wheel'], rot=(math.pi / 2, 0, 0), verts=48)
            L.cyl(prefix + 'hub', 0.12, 0.17, (x + dx, y + dy * 1.02, 0.54), mats['steel_dark'], rot=(math.pi / 2, 0, 0), verts=24)
    for dy in (-1.08, 1.08):
        L.box(prefix + 'spring', (0.5, 0.12, 0.26), (x, y + dy, 0.8), mats['steel_dark'], bevel=0.02)
        for k in range(4):
            L.cyl(prefix + 'coil', 0.045, 0.24, (x - 0.18 + k * 0.12, y + dy * 1.07, 0.8), mats['rail'], verts=12)
        L.box(prefix + 'axlebox', (0.26, 0.1, 0.24), (x - 0.62, y + dy * 0.98, 0.56), mats['steel_dark'], bevel=0.015)
        L.box(prefix + 'axlebox', (0.26, 0.1, 0.24), (x + 0.62, y + dy * 0.98, 0.56), mats['steel_dark'], bevel=0.015)


def flatcar(x, y, mats, empty=False):
    L.box('deck', (4.0, 2.55, 0.22), (x, y, DECK_Z - 0.11), mats['deck_steel'], bevel=0.025)
    L.box('sill', (4.05, 0.18, 0.34), (x, y - 1.2, DECK_Z - 0.3), mats['steel_dark'], bevel=0.02)
    L.box('sill', (4.05, 0.18, 0.34), (x, y + 1.2, DECK_Z - 0.3), mats['steel_dark'], bevel=0.02)
    for k in range(7):
        L.box('rib', (0.08, 0.22, 0.28), (x - 1.8 + k * 0.6, y - 1.28, DECK_Z - 0.32), mats['steel_dark'], bevel=0.01)
    for dx in (-1.3, 1.3):
        bogie(x + dx, y, mats)
    for sx in (-1, 1):
        L.box('coupler', (0.45, 0.22, 0.2), (x + sx * 2.2, y, 0.95), mats['steel_dark'], bevel=0.02)
        L.cyl('buffer', 0.17, 0.3, (x + sx * 2.12, y - 0.85, 1.0), mats['rail'], rot=(0, math.pi / 2, 0), verts=24)
        L.cyl('buffer', 0.17, 0.3, (x + sx * 2.12, y + 0.85, 1.0), mats['rail'], rot=(0, math.pi / 2, 0), verts=24)
        L.box('stirrup', (0.05, 0.3, 0.05), (x + sx * 1.9, y - 1.36, 0.62), mats['steel_dark'], bevel=0.008)
    for dx in (-1.35, 1.35):
        for dy in (-1.1, 1.1):
            L.box('twistlock', (0.16, 0.16, 0.08), (x + dx, y + dy, DECK_Z + 0.04), mats['yellow_paint'], bevel=0.01)
    L.box('brakepipe', (3.9, 0.05, 0.05), (x, y - 0.6, DECK_Z - 0.42), mats['rail'], bevel=0.01)
    L.text('carno', 'CW 33 %02d' % int(abs(x) * 7 % 97), 0.16, (x - 1.3, y - 1.296, DECK_Z - 0.3), font=L.FONT_INTER_B, mat=mats['stencil_white'], extrude=0.001)


_CMATS = {}


def container(x, y, z, value, mats, name='box', rust=0.08):
    """ISO-style 10 ft box. Materials are shared per value (one shader per colour)."""
    col = VALUE_COLORS[value]
    key = (value, rust)
    if key not in _CMATS:
        _CMATS[key] = (
            L.mat_paint('cont%d' % value, col, rust=rust, dirt=0.55, rough=0.45, scale=7.0, corrugate=0.9, rib=0.14, axis='X', metallic=0.2, wear=0.55, streaks=0.45),
            L.mat_paint('contend%d' % value, col, rust=rust, dirt=0.55, rough=0.45, scale=7.0, corrugate=0.6, rib=0.11, axis='Y', metallic=0.2, wear=0.55, streaks=0.45),
            L.mat_paint('frame%d' % value, col, rust=rust + 0.1, dirt=0.65, rough=0.5, scale=4, metallic=0.25, wear=0.8, streaks=0.3))
    m, mend, frame = _CMATS[key]
    W, D, H = 3.0, 2.44, 2.59
    L.box(name, (W - 0.12, D - 0.06, H - 0.12), (x, y, z + H / 2), m, bevel=0.015)
    L.box(name + 'endR', (0.05, D - 0.14, H - 0.2), (x + W / 2 - 0.03, y, z + H / 2), mend, bevel=0.01)
    L.box(name + 'endL', (0.05, D - 0.14, H - 0.2), (x - W / 2 + 0.03, y, z + H / 2), mend, bevel=0.01)
    for dx in (-W / 2 + 0.08, W / 2 - 0.08):
        for dy in (-D / 2 + 0.08, D / 2 - 0.08):
            L.box(name + 'post', (0.17, 0.17, H), (x + dx, y + dy, z + H / 2), frame, bevel=0.01)
            for zz in (0.09, H - 0.09):
                L.box(name + 'casting', (0.19, 0.19, 0.18), (x + dx, y + dy, z + zz), mats['steel_dark'], bevel=0.015)
    for zz, hh in ((0.07, 0.15), (H - 0.06, 0.13)):
        L.box(name + 'railS', (W, 0.12, hh), (x, y - D / 2 + 0.06, z + zz), frame, bevel=0.01)
        L.box(name + 'railN', (W, 0.12, hh), (x, y + D / 2 - 0.06, z + zz), frame, bevel=0.01)
    for k in range(4):
        L.cyl(name + 'bar', 0.025, H - 0.35, (x + W / 2 + 0.03, y - 0.9 + k * 0.6, z + H / 2), mats['rail'], verts=12)
        for zz in (0.55, H - 0.55):
            L.box(name + 'handle', (0.05, 0.12, 0.07), (x + W / 2 + 0.05, y - 0.9 + k * 0.6, z + zz), mats['rail'], bevel=0.008)
    face_y = y - D / 2 - 0.012
    L.text(name + 'num', str(value), 1.62, (x + 0.35, face_y, z + H * 0.47), font=L.FONT_ANTON, mat=mats['stencil_dark'] if value == 4 else mats['stencil_white'], extrude=0.002)
    L.text(name + 'id', 'CWRU %d0%d1%d4' % (value, value + 3, value * 7 % 10), 0.17, (x - 1.05, face_y, z + H - 0.42), font=L.FONT_INTER_B, mat=mats['stencil_white'], extrude=0.001, align='LEFT')
    L.text(name + 'kg', 'MAX GROSS 24 000 KG', 0.085, (x - 1.05, face_y, z + H - 0.62), font=L.FONT_INTER_SB, mat=mats['stencil_white'], extrude=0.001, align='LEFT')
    L.box(name + 'plate', (0.36, 0.01, 0.24), (x - 0.95, face_y - 0.004, z + 0.55), mats['plate'], bevel=0.004)


def crane(x, mats, hang_value=None, hook_z=5.0, prefix='crane_'):
    """Rail-mounted portal crane straddling track 0; every part is named <prefix>* (sprite selection)."""
    p = prefix
    yel = mats['crane']
    for ly in (-3.9, 3.9):
        for lx in (-1.15, 1.15):
            L.box(p + 'leg', (0.42, 0.42, 8.4), (x + lx, ly, 4.2 + 0.1), yel, bevel=0.03)
        L.box(p + 'sillbeam', (3.1, 0.5, 0.55), (x, ly, 0.6), yel, bevel=0.03)
        for lx in (-1.0, 1.0):
            L.box(p + 'wheelhouse', (0.8, 0.7, 0.45), (x + lx, ly, 0.28), mats['steel_dark'], bevel=0.03)
        L.box(p + 'hazard', (3.12, 0.52, 0.18), (x, ly, 0.92), mats['hazard'], bevel=0.01)
        L.rod(p + 'brace', (x - 1.15, ly, 1.2), (x + 1.15, ly, 6.0), 0.07, yel)
        L.rod(p + 'brace', (x + 1.15, ly, 1.2), (x - 1.15, ly, 6.0), 0.07, yel)
    L.box(p + 'girder', (1.1, 9.2, 0.95), (x - 0.62, 0, 8.75), yel, bevel=0.04)
    L.box(p + 'girder', (1.1, 9.2, 0.95), (x + 0.62, 0, 8.75), yel, bevel=0.04)
    L.box(p + 'walkway', (0.7, 9.0, 0.06), (x - 1.55, 0, 8.3), mats['grating'], bevel=0)
    for k in range(10):
        L.rod(p + 'rail_post', (x - 1.85, -4.4 + k * 0.98, 8.3), (x - 1.85, -4.4 + k * 0.98, 9.35), 0.025, yel)
    L.rod(p + 'handrail', (x - 1.85, -4.5, 9.35), (x - 1.85, 4.5, 9.35), 0.03, yel)
    L.box(p + 'trolley', (2.4, 1.7, 1.05), (x, -0.4, 9.75), mats['crane_dark'], bevel=0.04)
    L.box(p + 'cab', (1.5, 1.4, 1.5), (x - 1.75, -2.6, 7.7), yel, bevel=0.05)
    L.box(p + 'cabglass', (0.05, 1.2, 0.8), (x - 1.0, -2.6, 7.85), mats['glass_tint'], bevel=0.01)
    L.box(p + 'cabglass2', (1.3, 0.05, 0.8), (x - 1.75, -3.31, 7.85), mats['glass_tint'], bevel=0.01)
    L.cyl(p + 'beacon', 0.12, 0.2, (x + 0.7, -0.4, 10.38), mats['beacon'], verts=24)
    L.point((x + 0.7, -0.4, 10.5), 25, '#ffa040', 0.08)
    top = 9.2
    sp_z = hook_z + 2.59 + 0.12
    for dx in (-1.05, 1.05):
        for dy in (-0.75, 0.75):
            L.rod(p + 'cable', (x + dx * 0.35, -0.4 + dy * 0.3, top), (x + dx, dy, sp_z + 0.2), 0.018, mats['cable'], verts=8)
    L.box(p + 'hookblock', (0.9, 0.7, 0.5), (x, 0, sp_z + 0.62), mats['crane_dark'], bevel=0.04)
    L.box(p + 'spreader', (3.1, 0.3, 0.22), (x, -1.1, sp_z), yel, bevel=0.02)
    L.box(p + 'spreader', (3.1, 0.3, 0.22), (x, 1.1, sp_z), yel, bevel=0.02)
    L.box(p + 'spreader', (0.3, 2.5, 0.22), (x - 1.35, 0, sp_z), yel, bevel=0.02)
    L.box(p + 'spreader', (0.3, 2.5, 0.22), (x + 1.35, 0, sp_z), yel, bevel=0.02)
    L.box(p + 'spreader_c', (0.5, 2.5, 0.3), (x, 0, sp_z + 0.1), mats['crane_dark'], bevel=0.02)
    if hang_value is not None:
        container(x, 0, hook_z, hang_value, mats, name='key', rust=0.06)


def covered_wagon(x, y, length, colour, mats, k):
    """Two-axle-bogie covered goods wagon with sliding doors, stiffeners and a barrel roof."""
    body = L.mat_paint('wag%d' % k, colour, rust=0.2, dirt=0.65, rough=0.55, scale=3.5, metallic=0.2, wear=0.6, streaks=0.7, fade=0.2)
    Lb = length - 0.4
    L.box('wag_frame', (length, 2.7, 0.32), (x, y, 1.05), mats['steel_dark'], bevel=0.02)
    L.box('wag_body', (Lb, 2.9, 2.7), (x, y, 2.58), body, bevel=0.03)
    roof = L.cyl('wag_roof', 1.46, Lb + 0.06, (x, y, 3.88), body, rot=(0, math.pi / 2, 0), verts=40)
    roof.scale = (0.2, 1.0, 1.0)
    n = int(Lb / 1.05)
    for i in range(n + 1):
        sx = x - Lb / 2 + 0.05 + i * (Lb - 0.1) / n
        if abs(sx - x) < 2.0:
            continue
        L.box('wag_stiff', (0.07, 0.06, 2.62), (sx, y - 1.48, 2.58), body, bevel=0.01)
    for dx in (-1.0, 1.0):
        L.box('wag_door', (1.95, 0.07, 2.45), (x + dx, y - 1.53, 2.55), body, bevel=0.012)
        L.box('wag_doorbar', (0.05, 0.05, 2.3), (x + dx * 1.7, y - 1.58, 2.55), mats['rail'], bevel=0.008)
    L.box('wag_doorrail', (4.4, 0.08, 0.1), (x, y - 1.55, 3.86), mats['steel_dark'], bevel=0.01)
    L.box('wag_doorrail', (4.4, 0.08, 0.1), (x, y - 1.55, 1.25), mats['steel_dark'], bevel=0.01)
    for sx in (-1, 1):
        for dy in (-0.85, 0.85):
            L.cyl('wag_buffer', 0.18, 0.4, (x + sx * (length / 2 + 0.1), y + dy, 1.05), mats['rail'], rot=(0, math.pi / 2, 0), verts=20)
        for kk in range(5):
            L.rod('wag_ladder', (x + sx * (Lb / 2 - 0.25), y - 1.5, 1.4 + kk * 0.42), (x + sx * (Lb / 2 - 0.65), y - 1.5, 1.4 + kk * 0.42), 0.015, mats['steel_dark'], verts=6)
        bogie(x + sx * (length / 2 - 2.3), y, mats)
    L.box('wag_label', (0.6, 0.01, 0.35), (x - Lb / 2 + 1.0, y - 1.46, 1.75), mats['plate'], bevel=0.003)


def floodlight_pole(px, py, h, mats, glow, heads=2, prefix='pole'):
    L.cyl(prefix, 0.2, h, (px, py, h / 2), mats['steel_grey'], verts=20, r2=0.11)
    L.box(prefix + '_base', (0.7, 0.7, 0.06), (px, py, 0.03), mats['steel_dark'], bevel=0.01)
    L.box(prefix + '_plinth', (0.9, 0.9, 0.25), (px, py, -0.05), mats['concrete'], bevel=0.03)
    L.box(prefix + '_door', (0.12, 0.04, 0.4), (px, py - 0.18, 1.1), mats['steel_grey'], bevel=0.008)
    L.box(prefix + '_arm', (0.2 + 0.7 * heads, 0.16, 0.16), (px, py - 0.25, h - 0.3), mats['steel_dark'], bevel=0.02)
    for k in range(heads):
        hx = px + (k - (heads - 1) / 2) * 0.75
        L.box(prefix + '_head', (0.62, 0.32, 0.46), (hx, py - 0.45, h - 0.45), mats['steel_dark'], bevel=0.03, rot=(0.55, 0, 0))
        L.box(prefix + '_glass', (0.54, 0.02, 0.38), (hx, py - 0.63, h - 0.55), glow, bevel=0, rot=(0.55, 0, 0))


def lumpy_mesh(name, sub, amp, seed=0):
    """Icosphere with multi-octave radial noise: tree crowns, wooded hills."""
    import bpy, bmesh
    from mathutils import noise, Vector
    me = bpy.data.meshes.new(name)
    bm = bmesh.new()
    bmesh.ops.create_icosphere(bm, subdivisions=sub, radius=1.0)
    off = Vector((seed * 17.3, seed * 5.1, seed * 9.7))
    for v in bm.verts:
        n = noise.fractal(v.co * 2.2 + off, 0.55, 2.0, 4)
        v.co *= 1.0 + amp * n
    bm.to_mesh(me)
    bm.free()
    for p in me.polygons:
        p.use_smooth = True
    return me


def foliage(name, dark, light, scale=1.5):
    """Dense distant foliage: mottled green with leaf-cluster bump (no per-leaf geometry at this distance)."""
    m, nt, bsdf = L._nodes(name)
    nz, _ = L._noise(nt, scale * 3, 8, 0.7)
    vo = nt.nodes.new('ShaderNodeTexVoronoi')
    vo.inputs['Scale'].default_value = scale * 12
    tc = [n for n in nt.nodes if n.type == 'TEX_COORD'][0]
    nt.links.new(tc.outputs['Object'], vo.inputs['Vector'])
    r = L._ramp(nt, nz.outputs['Fac'], 0.3, 0.72, L.srgb(dark), L.srgb(light))
    v = L._ramp(nt, vo.outputs['Distance'], 0.0, 0.8, (0.6, 0.6, 0.6, 1), (1.0, 1.0, 1.0, 1))
    col = L._mix(nt, 1.0, r.outputs[0], v.outputs[0], 'MULTIPLY')
    nt.links.new(col, bsdf.inputs['Base Color'])
    bsdf.inputs['Roughness'].default_value = 0.85
    nt.links.new(L._bump(nt, vo.outputs['Distance'], 0.8, 0.05), bsdf.inputs['Normal'])
    return m


def far_yard(mats, world):
    """Everything behind the warehouse line: seen above the roof and through the gap left of the hall."""
    L.box('far_ground', (900, 900, 0.1), (0, 470, -0.08), mats['ground'], bevel=0)
    for y in (40.0, 47.0, 54.0):
        track(-180, -16, y, mats, sleepers=False, bed=False)
    rnd = random.Random(11)
    cols = ['#6e3b2c', '#545b5e', '#7d6b4c', '#3f4f3c', '#6a4433']
    for k in range(WORLDS[world]['far_cars']):
        y = (40.0, 47.0, 54.0)[k % 3]
        cx = -32 - (k // 3) * 15.5 - (k % 3) * 4.0 + rnd.uniform(-1.5, 1.5)
        covered_wagon(cx, y, 13.0, cols[k % len(cols)], mats, 100 + k)
    # portal gantry crane over a container stack (sky-line silhouette)
    blue = L.mat_paint('gantry', '#3d6f9a', rust=0.12, dirt=0.4, rough=0.5, scale=1.5, wear=0.4, streaks=0.6)
    gx0, gx1, gy0, gy1, gh = -74.0, -34.0, 80.0, 92.0, 24.0
    for gx in (gx0, gx1):
        for gy in (gy0, gy1):
            L.box('gantry_leg', (1.2, 1.2, gh), (gx, gy, gh / 2), blue, bevel=0.05)
        L.box('gantry_sill', (2.0, gy1 - gy0 + 2, 1.2), (gx, (gy0 + gy1) / 2, 1.0), blue, bevel=0.05)
        L.rod('gantry_brace', (gx, gy0, 2.0), (gx, gy1, gh - 3), 0.25, blue)
    for gy in (gy0, gy1):
        L.box('gantry_girder', (gx1 - gx0 + 14, 1.6, 2.4), ((gx0 + gx1) / 2 - 3, gy, gh + 1.2), blue, bevel=0.06)
    L.box('gantry_trolley', (5, gy1 - gy0 + 2, 2.6), (-58, (gy0 + gy1) / 2, gh + 3.4), mats['crane_dark'], bevel=0.08)
    L.box('gantry_house', (6, 4, 3.5), (gx1 + 5, gy0 - 1, gh + 3.9), L.mat_paint('gantryhouse', '#c9c4b5', rust=0.05, dirt=0.5, scale=2, wear=0.3), bevel=0.06)
    for k in range(4):
        L.rod('gantry_rope', (-58 + k * 0.5 - 0.75, 86, gh + 2), (-58 + k * 0.5 - 0.75, 86, 12), 0.04, mats['cable'], verts=6)
    ccols = ['#a33a2c', '#2f5d8c', '#c9a227', '#3e7d4a', '#7a7f84', '#b6612b', '#e6e1d3', '#5b3f74']
    cm = [L.mat_paint('stack%d' % i, c, rust=0.15, dirt=0.5, scale=1.5, corrugate=0.6, rib=0.25, axis='X', wear=0.4, streaks=0.5) for i, c in enumerate(ccols)]
    for row in range(4):
        for col in range(6):
            tiers = rnd.choice((1, 2, 2, 3, 3, 4))
            for t in range(tiers):
                L.box('stack', (6.0, 2.44, 2.59), (-70 + col * 6.2, 79 + row * 3.2, 1.3 + t * 2.6), cm[rnd.randrange(len(cm))], bevel=0.04)
    # yard light masts (the 10 far floodlights of world 5)
    glow = mats['lamp_glow'] if world == 5 else mats['lamp_off']
    for k, mx in enumerate(MAST_X):
        floodlight_pole(mx, MAST_Y, MAST_H, mats, glow, heads=4, prefix='mast%d' % k)
    # grain silos and a tree line on the horizon
    silo = L.mat_concrete('silo', '#aaa59a', scale=0.3, stains=0.7)
    for k in range(3):
        L.cyl('silo%d' % k, 5.0, 32, (62 + k * 10.6, 150, 16), silo, verts=48)
    L.box('silohead', (34, 7, 6), (72.6, 150, 35), L.mat_paint('silohead', '#8d8f8b', rust=0.2, dirt=0.6, corrugate=0.6, rib=0.3, axis='X', scale=1, wear=0.3), bevel=0.1)
    leaf = foliage('treeline', '#34401f', '#5b6630')
    bark = L.mat_wood('treebark', '#5a4a3a', '#3a2e24', rough=0.9, scale=3)
    crown_mesh = lumpy_mesh('crownmesh', 3, 0.3)
    crown_mesh.materials.append(leaf)
    for k in range(110):
        tx = -230 + k * 4.2 + rnd.uniform(-2, 2)
        ty = 205 + rnd.uniform(0, 45)
        h = rnd.uniform(11, 21)
        L.cyl('trunk%d' % k, 0.3, h * 0.45, (tx, ty, h * 0.22), bark, verts=8)
        for j in range(9):
            r = h * rnd.uniform(0.1, 0.17)
            L.instance('crown', crown_mesh, (tx + rnd.uniform(-2.8, 2.8), ty + rnd.uniform(-2.8, 2.8), h * rnd.uniform(0.42, 0.92)),
                       (r * rnd.uniform(0.8, 1.2), r * rnd.uniform(0.8, 1.2), r * rnd.uniform(0.75, 1.05)), (rnd.random() * 6.28, rnd.random() * 6.28, rnd.random() * 6.28))
    hill = foliage('hill', '#3c4a2c', '#55603a', scale=0.04)
    for k, (hx, hy, rx, rz) in enumerate(((-300, 700, 300, 70), (40, 780, 340, 95), (360, 640, 230, 58))):
        me = lumpy_mesh('hillmesh%d' % k, 5, 0.12, seed=k)
        ob = L.instance('hill%d' % k, me, (hx, hy, -rz * 0.35), (rx, rx * 0.3, rz))
        me.materials.append(hill)


def far_scenery(mats, state):
    """Everything beyond the warehouse end, seen only by the menu camera (looks east, +x)."""
    L.box('ground_far', (700, 400, 0.1), (330, 60, -0.07), mats['ground'], bevel=0)
    for k, y in enumerate((-9.0, 15.0, 28.0)):
        track(26 if y != 28.0 else 44, 220, y, mats, sleepers=(k != 2), bed=False)
    track(-40, 26, -9.0, mats, bed=False)
    n_wag = WORLDS[state]['far_cars']
    random.seed(7)
    for k in range(n_wag):
        bx = 52 + k * 15.5 + random.uniform(-2, 2)
        y = (15.0, 28.0, -9.0)[k % 3]
        covered_wagon(bx, y, 12.0, ['#6f4a3a', '#4f5a5e', '#7d6b4c', '#3f4f3c'][k % 4], mats, 200 + k)
    L.box('hall2', (70, 24, 12), (110, 52, 6), L.mat_paint('hall2', '#9a9a92', rust=0.05, dirt=0.5, corrugate=0.8, rib=0.3, axis='X', scale=4.0), bevel=0.1)
    L.box('hall2roof', (71, 25, 0.6), (110, 52, 12.2), mats['steel_dark'], bevel=0.1)


def haze(world, cam):
    """Aerial perspective: a homogeneous volume over the yard (spec 9.3 density); ground fog at dawn."""
    import bpy
    w = WORLDS[world]

    def slab(name, dens, z0, z1):
        fog = bpy.data.materials.new(name)
        fog.use_nodes = True
        nt = fog.node_tree
        for n in list(nt.nodes):
            if n.type == 'BSDF_PRINCIPLED':
                nt.nodes.remove(n)
        vol = nt.nodes.new('ShaderNodeVolumePrincipled')
        vol.inputs['Density'].default_value = dens
        vol.inputs['Color'].default_value = (0.86, 0.9, 0.97, 1)
        vol.inputs['Anisotropy'].default_value = 0.35
        nt.links.new(vol.outputs[0], nt.nodes['Material Output'].inputs['Volume'])
        ob = L.box(name, (3000, 3000, z1 - z0), (0, 300, (z0 + z1) / 2), fog, bevel=0)
        ob['sky_layer'] = True
        return ob

    if w['haze_h'] < 30:
        # ground fog: spec density at the ground, thinning out to nothing at haze_h (stack of homogeneous slabs:
        # analytic free-flight sampling, no ray marching), under a light aerial haze
        hgt, n = w['haze_h'], 9
        for k in range(n):
            z0, z1 = (k * hgt / n if k else -0.3), (k + 1) * hgt / n
            slab('haze_fog%d' % k, w['haze'] * (1 - (k + 0.5) / n) ** 1.5, z0, z1)
        slab('haze', 0.0006, -0.3, 60.0)
        # mist lying over the tracks (spec 9.3 "köd a vágányok felett"): below deck height, so the slot sprites
        # (deck and above) need no extra fog term; it ends behind the hall wall and the boundary wall
        ob = slab('haze_mist', 0.02, -0.3, 0.95)
        ob.scale = (400 / 3000, 73 / 3000, 1)
        ob.location = (0, -3.5, 0.325)
    else:
        slab('haze', w['haze'], -0.3, w['haze_h'])


def clouds(world):
    """Thin, sun-lit cloud deck high above the yard (translucent, not emissive); part of the sky in the mask pass."""
    import bpy
    m, nt, bsdf = L._nodes('cloud_deck')
    out = [n for n in nt.nodes if n.type == 'OUTPUT_MATERIAL'][0]
    nt.nodes.remove(bsdf)
    tc = nt.nodes.new('ShaderNodeTexCoord')
    mp = nt.nodes.new('ShaderNodeMapping')
    mp.inputs['Scale'].default_value = (0.00045, 0.0011, 1)
    mp.inputs['Rotation'].default_value = (0, 0, 0.35)
    nt.links.new(tc.outputs['Object'], mp.inputs['Vector'])
    nz = nt.nodes.new('ShaderNodeTexNoise')
    nz.inputs['Scale'].default_value = 1.0
    nz.inputs['Detail'].default_value = 9
    nz.inputs['Roughness'].default_value = 0.62
    nz.inputs['Distortion'].default_value = 0.4
    nt.links.new(mp.outputs[0], nz.inputs['Vector'])
    cover = {1: 0.5, 2: 0.48, 3: 0.5, 4: 0.47, 5: 0.52}[world]
    r = L._ramp(nt, nz.outputs['Fac'], cover, cover + 0.16)
    tl = nt.nodes.new('ShaderNodeBsdfTranslucent')
    tl.inputs['Color'].default_value = (0.8, 0.8, 0.8, 1)
    df = nt.nodes.new('ShaderNodeBsdfDiffuse')
    df.inputs['Color'].default_value = (0.8, 0.8, 0.8, 1)
    sm = nt.nodes.new('ShaderNodeMixShader')
    sm.inputs[0].default_value = 0.5
    nt.links.new(tl.outputs[0], sm.inputs[1])
    nt.links.new(df.outputs[0], sm.inputs[2])
    tr = nt.nodes.new('ShaderNodeBsdfTransparent')
    mx = nt.nodes.new('ShaderNodeMixShader')
    nt.links.new(r.outputs[0], mx.inputs[0])
    nt.links.new(tr.outputs[0], mx.inputs[1])
    nt.links.new(sm.outputs[0], mx.inputs[2])
    nt.links.new(mx.outputs[0], out.inputs[0])
    ob = L.box('cloud_deck', (40000, 40000, 0.001), (0, 9000, 1800), m, bevel=0)
    ob.visible_shadow = False
    ob['sky_layer'] = True
    return ob


def wet_ground(mats):
    """World state 5: after rain - puddles on the ballast (the apron material carries its own wetness)."""
    import bpy
    m = bpy.data.materials[mats['gravel'].name]
    nt = m.node_tree
    bsdf = [n for n in nt.nodes if n.type == 'BSDF_PRINCIPLED'][0]
    nz, _ = L._noise(nt, 0.6, 6, 0.6)
    mask = L._ramp(nt, nz.outputs['Fac'], 0.5, 0.58, (0.12, 0.12, 0.12, 1), (0.6, 0.6, 0.6, 1))
    nt.links.new(mask.outputs[0], bsdf.inputs['Roughness'])
    col = bsdf.inputs['Base Color'].links[0].from_socket
    dark = L._mix(nt, 0.5, col, (0.5, 0.5, 0.5, 1), 'MULTIPLY')
    nt.links.new(dark, bsdf.inputs['Base Color'])


def warehouse(mats, glow_small):
    """Goods shed along the back of the yard: concrete plinth, corrugated cladding, roller doors, clerestory."""
    x0, x1, y, H = WH_X0, WH_X1, WH_Y, WH_H
    cx, wl = (x0 + x1) / 2, x1 - x0
    clad = L.mat_paint('wh', '#7e8a8f', rust=0.06, dirt=0.55, rough=0.5, corrugate=0.85, rib=0.2, axis='X', scale=1.2, wear=0.35, streaks=0.8, fade=0.16)
    L.box('wh_core', (wl, 18.0, H), (cx, y + 9.2, H / 2), mats['steel_dark'], bevel=0)
    L.box('wh_plinth', (wl, 0.35, 1.25), (cx, y - 0.05, 0.62), mats['concrete'], bevel=0.02)
    L.box('wh_clad', (wl, 0.2, H - 1.25), (cx, y + 0.05, 1.25 + (H - 1.25) / 2), clad, bevel=0.01)
    for z in (4.6, 7.55):
        L.box('wh_flash', (wl, 0.08, 0.12), (cx, y - 0.08, z), mats['steel_grey'], bevel=0.01)
    L.box('wh_cap', (wl + 0.4, 0.55, 0.3), (cx, y - 0.05, H + 0.1), mats['steel_dark'], bevel=0.02)
    L.box('wh_gutter', (wl + 0.2, 0.3, 0.22), (cx, y - 0.32, H - 0.15), mats['steel_grey'], bevel=0.02)
    doors = (-10.0, 0.0, 10.0, 20.0, 30.0)
    for k, dx in enumerate(doors):
        door = L.mat_paint('dr%d' % k, ('#5d6870', '#6b6f5c', '#5d6870', '#6f5b4c', '#5d6870')[k], rust=0.08, dirt=0.6, corrugate=0.7, rib=0.09, axis='Z', scale=2, wear=0.5, streaks=0.6)
        L.box('wh_door', (4.2, 0.12, 4.8), (dx, y - 0.12, 2.4), door, bevel=0.01)
        for sx in (-1, 1):
            L.box('wh_jamb', (0.22, 0.25, 5.0), (dx + sx * 2.22, y - 0.17, 2.5), mats['steel_dark'], bevel=0.015)
            L.cyl('wh_bollard', 0.11, 1.1, (dx + sx * 2.7, y - 0.8, 0.55), mats['hazard_post'], verts=20)
            L.box('wh_bumper', (0.25, 0.18, 0.45), (dx + sx * 1.6, y - 0.32, 1.0), mats['rubber'], bevel=0.03)
        L.box('wh_hood', (4.7, 0.5, 0.62), (dx, y - 0.3, 5.15), mats['steel_grey'], bevel=0.03)
        L.box('wh_sill', (4.4, 0.4, 0.06), (dx, y - 0.3, 0.03), mats['steel_dark'], bevel=0.01)
        L.text('dno%d' % k, str(k + 1), 0.85, (dx, y - 0.13, 6.25), font=L.FONT_ANTON, mat=mats['stencil_white'], extrude=0.001)
        L.box('wh_lamp', (0.45, 0.3, 0.2), (dx, y - 0.3, 5.75), mats['steel_dark'], bevel=0.02)
        L.box('wh_lampglass', (0.38, 0.22, 0.02), (dx, y - 0.32, 5.64), glow_small, bevel=0)
    for k in range(int(wl / 3.0)):
        wx = x0 + 1.5 + k * 3.0
        L.box('wh_win', (2.2, 0.08, 1.05), (wx, y - 0.04, 8.9), mats['window'], bevel=0.005)
        L.box('wh_winframe', (2.36, 0.12, 0.08), (wx, y - 0.06, 8.33), mats['steel_grey'], bevel=0.005)
        L.box('wh_winframe', (2.36, 0.12, 0.08), (wx, y - 0.06, 9.47), mats['steel_grey'], bevel=0.005)
        L.box('wh_winmull', (0.06, 0.1, 1.1), (wx, y - 0.07, 8.9), mats['steel_grey'], bevel=0.004)
    for k, px in enumerate((x0 + 0.4, 5.0, 25.0)):
        L.cyl('wh_downpipe', 0.07, H - 0.6, (px, y - 0.28, (H - 0.6) / 2 + 0.2), mats['steel_grey'], verts=16)
        L.box('wh_shoe', (0.18, 0.3, 0.12), (px, y - 0.38, 0.22), mats['steel_grey'], bevel=0.02)
    # personnel door and a fire-hose cabinet (language-neutral pictogram-free)
    L.box('wh_pdoor', (1.0, 0.1, 2.15), (-4.6, y - 0.12, 1.08 + 0.0), mats['door_green'], bevel=0.01)
    L.box('wh_canopy', (1.6, 0.9, 0.08), (-4.6, y - 0.5, 2.45), mats['steel_grey'], bevel=0.01)
    L.box('wh_cab', (0.8, 0.25, 1.0), (14.6, y - 0.18, 1.8), mats['red_paint'], bevel=0.02)
    # wall floodlight above the centre bay (the 7th floodlight of world 4)
    L.box('wh_flood', (0.7, 0.45, 0.5), WALL_FLOOD, mats['steel_dark'], bevel=0.03, rot=(0.6, 0, 0))
    L.box('wh_floodglass', (0.6, 0.02, 0.42), (WALL_FLOOD[0], WALL_FLOOD[1] - 0.22, WALL_FLOOD[2] - 0.1), mats['lamp_glow'], bevel=0, rot=(0.6, 0, 0))


def grass(mats, pts, seed):
    rnd = random.Random(seed)
    meshes = mats['tufts']
    for i, (x, y, z, s) in enumerate(pts):
        L.instance('tuft', meshes[rnd.randrange(len(meshes))], (x, y, z), (s, s, s * rnd.uniform(0.8, 1.3)), (0, 0, rnd.uniform(0, 6.28)))


def foreground(mats, world):
    """Apron, kerb and cable trough, weeds, painted walkway, drain, margin props."""
    w = WORLDS[world]
    apron = L.mat_apron('apron', wet=w['wet'])
    L.box('apron', (140, 42, 0.2), (0, -24.6, -0.1), apron, bevel=0)
    # kerb + cable trough with loose lids between the ballast toe and the apron
    L.extrude_x('kerb', [(-0.18, -0.02), (0.18, -0.02), (0.18, 0.1), (-0.18, 0.1)], -70, 70, mats['concrete'], loc_y=-3.45)
    L.extrude_x('trough', [(-0.32, -0.02), (0.32, -0.02), (0.32, 0.12), (-0.32, 0.12)], -70, 70, mats['concrete'], loc_y=-2.95)
    rnd = random.Random(21)
    x = -40.0
    while x < 40:
        lw = 0.98
        L.box('lid', (lw, 0.56, 0.05), (x + lw / 2, -2.95 + rnd.uniform(-0.015, 0.015), 0.145 + rnd.uniform(-0.006, 0.01)), mats['lid'], bevel=0.01,
              rot=(rnd.uniform(-0.01, 0.01), rnd.uniform(-0.012, 0.012), rnd.uniform(-0.01, 0.01)))
        x += lw + 0.02 + (0.12 if rnd.random() < 0.04 else 0)
    # worn walkway line
    L.box('walkline', (140, 0.12, 0.004), (0, -4.7, 0.002), mats['roadline'], bevel=0)
    L.box('walkline', (140, 0.12, 0.004), (0, -6.3, 0.002), mats['roadline'], bevel=0)
    # drain gully
    for gx in (-6.5, 9.0):
        L.box('gully', (0.62, 0.62, 0.03), (gx, -9.0, 0.012), mats['steel_dark'], bevel=0.005)
        for k in range(7):
            L.box('gullybar', (0.03, 0.56, 0.02), (gx - 0.24 + k * 0.08, -9.0, 0.03), mats['rail'], bevel=0.003)
    # margin props (outside the 16:9 action-safe area): sleeper stack left, relay cabinet + signal right
    for k in range(5):
        for j in range(3 - (k // 2)):
            L.box('old_sleeper', (2.6, 0.25, 0.16), (-15.2 + rnd.uniform(-0.05, 0.05), -6.4 + j * 0.3 + (k % 2) * 0.12, 0.08 + k * 0.165), mats['wood'],
                  bevel=0.02, rot=(0, 0, rnd.uniform(-0.04, 0.04)))
    L.box('rail_stack', (6.0, 0.07, 0.16), (-14.0, -7.6, 0.08), mats['rail'], bevel=0.01, rot=(0, 0, 0.05))
    L.box('rail_stack', (6.0, 0.07, 0.16), (-14.0, -7.85, 0.08), mats['rail'], bevel=0.01, rot=(0, 0, 0.03))
    L.box('relay', (1.1, 0.6, 1.5), (12.8, -5.6, 0.85), mats['cabinet'], bevel=0.03)
    L.box('relay_base', (1.25, 0.75, 0.12), (12.8, -5.6, 0.06), mats['concrete'], bevel=0.02)
    L.box('relay_roof', (1.25, 0.75, 0.06), (12.8, -5.6, 1.63), mats['cabinet'], bevel=0.02)
    for k in range(2):
        L.box('relay_handle', (0.04, 0.05, 0.18), (12.5 + k * 0.6, -5.92, 1.0), mats['rail'], bevel=0.006)
    lamps_on = world >= 4
    red = L.mat_simple('sig_r', '#c42a1a', emission='#ff2a1a', strength=30 if lamps_on else 0.0, rough=0.2)
    wht = L.mat_simple('sig_w', '#c8c8c0', emission='#fff1d8', strength=0.0, rough=0.2)
    for sx, sy in ((-13.8, -2.75), (11.4, -2.75)):
        L.cyl('dwarf_post', 0.06, 0.6, (sx, sy, 0.3), mats['steel_dark'], verts=12)
        L.box('dwarf_head', (0.4, 0.25, 0.45), (sx, sy, 0.75), mats['steel_dark'], bevel=0.04)
        L.box('dwarf_plate', (0.5, 0.02, 0.55), (sx, sy + 0.13, 0.75), mats['steel_dark'], bevel=0.01)
        L.sphere('dwarf_lamp_r', 0.055, (sx - 0.09, sy - 0.13, 0.84), red, sub=2)
        L.sphere('dwarf_lamp_w', 0.055, (sx + 0.09, sy - 0.13, 0.84), wht, sub=2)
        if lamps_on:
            L.point((sx - 0.09, sy - 0.35, 0.84), 3, '#ff3a2a', 0.04)
    # weeds: slab joints, kerb line, ballast toes, between the tracks, wall base
    pts = []
    for i in range(520):
        if rnd.random() < 0.5:
            jx = round(rnd.uniform(-40, 40) / 4.0) * 4.0 + rnd.uniform(-0.03, 0.03)
            pts.append((jx, rnd.uniform(-30, -3.8), 0.0, rnd.uniform(0.6, 1.3)))
        else:
            jy = -24.6 + round((rnd.uniform(-30, -3.8) + 24.6) / 3.0) * 3.0 + rnd.uniform(-0.03, 0.03)
            pts.append((rnd.uniform(-40, 40), jy, 0.0, rnd.uniform(0.6, 1.3)))
    for i in range(320):
        pts.append((rnd.uniform(-40, 40), rnd.choice((-3.68, -3.22, -2.58, 2.6)) + rnd.uniform(-0.06, 0.06), 0.0, rnd.uniform(0.8, 1.8)))
    for i in range(260):
        pts.append((rnd.uniform(-40, 42), rnd.uniform(2.6, 4.9), 0.0, rnd.uniform(0.9, 2.2)))
    for i in range(160):
        pts.append((rnd.uniform(-40, 42), rnd.uniform(10.1, 16.5), 0.0, rnd.uniform(0.9, 2.4)))
    for i in range(120):
        pts.append((rnd.uniform(WH_X0, WH_X1), WH_Y - 0.3 - rnd.uniform(0, 0.25), 0.0, rnd.uniform(1.0, 2.4)))
    grass(mats, pts, 5)


def background(mats, world=3, extent=(-40, 40)):
    x0, x1 = extent
    w = WORLDS[world]
    L.box('ground', (220, 60, 0.1), (0, 13, -0.06), mats['ground'], bevel=0)
    yard = L.mat_apron('yard', base='#6e6b65', base2='#5f5c57', slab=(6.0, 6.0), oil=0.8, cracks=0.9, wet=min(1.0, w['wet'] + 0.1), scale=1.3)
    L.box('yard', (60, 9.2, 0.1), (13, 21.4, -0.04), yard, bevel=0)
    track(x0, x1, 7.5, mats, rocks=500, seed=8)
    wagons = ((-27.0, 12.5, '#6e3b2c'), (-13.2, 12.5, '#545b5e'), (15.6, 12.5, '#7d6b4c'), (29.4, 12.5, '#6a4433'))
    for k, (bx, ln, c) in enumerate(wagons):
        covered_wagon(bx, 7.5, ln, c, mats, k)
    glow_small = mats['lamp_small']
    warehouse(mats, glow_small)
    for k, px in enumerate(POLE_X):
        floodlight_pole(px, POLE_Y, 14.0, mats, mats['lamp_glow'], heads=2, prefix='pole%d' % k)
    L.box('fence_wall', (WH_X0 + 120, 0.25, 2.2), (WH_X0 - 60, 33.0, 1.1), mats['concrete'], bevel=0.02)


def mat_rock(name):
    m, nt, bsdf = L._nodes(name)
    oi = nt.nodes.new('ShaderNodeObjectInfo')
    col = L._mix(nt, oi.outputs['Random'], L.srgb('#6f6a61'), L.srgb('#46423c'))
    nz, _ = L._noise(nt, 30, 6, 0.6)
    v = L._ramp(nt, nz.outputs['Fac'], 0.3, 0.7, (0.78, 0.78, 0.78, 1), (1.05, 1.04, 1.02, 1))
    col = L._mix(nt, 1.0, col, v.outputs[0], 'MULTIPLY')
    nt.links.new(col, bsdf.inputs['Base Color'])
    bsdf.inputs['Roughness'].default_value = 0.85
    nt.links.new(L._bump(nt, nz.outputs['Fac'], 0.4, 0.003), bsdf.inputs['Normal'])
    return m


def mat_roadline(name):
    m, nt, bsdf = L._nodes(name)
    nz, _ = L._noise(nt, 2.5, 8, 0.7)
    a = L._ramp(nt, nz.outputs['Fac'], 0.42, 0.52)
    col = L._mix(nt, nz.outputs['Fac'], L.srgb('#c9a43a'), L.srgb('#a68f55'))
    nt.links.new(col, bsdf.inputs['Base Color'])
    nt.links.new(a.outputs[0], bsdf.inputs['Alpha'])
    bsdf.inputs['Roughness'].default_value = 0.7
    return m


def materials(world=3):
    w = WORLDS[world]
    night = w['tod'] in ('dusk', 'night')
    rockm = mat_rock('rock')
    grassm = L.mat_grass('weeds')
    return {
        'gravel': L.mat_gravel('gravel'),
        'rock': rockm,
        'rock_meshes': [L.rock_mesh('rockmesh%d' % i, 40 + i, rockm) for i in range(4)],
        'tufts': [L.tuft_mesh('tuft%d' % i, 60 + i, blades=9 + 3 * (i % 3), mat=grassm) for i in range(5)],
        'ground': L.mat_gravel('ground', '#4a4741', '#6e695f', '#2f2d2a', scale=18, strength=0.5),
        'concrete': L.mat_concrete('concrete', '#8f8b83', scale=2.5, stains=0.7),
        'lid': L.mat_concrete('lid', '#85827b', scale=4, stains=0.8),
        'rail': L.mat_metal('rail', '#8a8580', rough=0.35, rust=0.35),
        'wheel': L.mat_metal('wheel', '#5a5550', rough=0.45, rust=0.5),
        'wood': L.mat_wood('wood', '#6b5a48', '#3a2e22', weather=0.45),
        'steel_dark': L.mat_paint('steel_dark', '#2a2c2e', rust=0.2, dirt=0.4, rough=0.55, metallic=0.3, scale=6, wear=0.6),
        'deck_steel': L.mat_paint('deck', '#3a3d40', rust=0.2, dirt=0.5, rough=0.6, metallic=0.3, scale=6, wear=0.7),
        'steel_grey': L.mat_metal('steelgrey', '#9aa0a4', rough=0.45, rust=0.1),
        'yellow_paint': L.mat_paint('ylw', '#E2B31B', rust=0.2, scale=6, wear=0.8),
        'hazard_post': L.mat_paint('hzpost', '#d9a61c', rust=0.15, dirt=0.6, scale=5, wear=0.9),
        'crane': L.mat_paint('crane', '#E5B21E', rust=0.07, dirt=0.45, rough=0.38, scale=6, metallic=0.15, wear=0.6, streaks=0.5),
        'crane_dark': L.mat_paint('crane_dark', '#33363a', rust=0.06, dirt=0.4, rough=0.5, scale=6, wear=0.5),
        'cabinet': L.mat_paint('cabinet', '#8c9488', rust=0.08, dirt=0.55, rough=0.5, scale=4, wear=0.6, streaks=0.6),
        'red_paint': L.mat_paint('redpaint', '#9a2a22', rust=0.05, dirt=0.4, scale=5, wear=0.5),
        'door_green': L.mat_paint('doorgreen', '#3c5a48', rust=0.08, dirt=0.5, scale=4, wear=0.6),
        'rubber': L.mat_simple('rubber', '#1e1e1e', rough=0.8),
        'hazard': L.mat_simple('hazard', '#1b1b1b', rough=0.5),
        'grating': L.mat_metal('grating', '#6c6f72', rough=0.55, rust=0.25),
        'cable': L.mat_metal('cable', '#3a3a3a', rough=0.4),
        'glass_tint': L.mat_simple('glass', '#9fb6c2', rough=0.05, transmission=0.9, ior=1.5),
        'window': L.mat_simple('window', '#3a4247', rough=0.12, metallic=0.0, coat=0.6),
        'beacon': L.mat_simple('beacon', '#ff8a1c', rough=0.2, emission='#ff8a1c', strength=12),
        'lamp_glow': L.mat_simple('lampglow', '#fff4d6', emission='#ffc27a' if night else '#ffe7b5', strength=40 if night else 0.0),
        'lamp_off': L.mat_simple('lampoff', '#d8d4c8', rough=0.2),
        'lamp_small': L.mat_simple('lampsmall', '#f4ecd6', emission='#ffcf8a', strength=18 if night else 0.0),
        'stencil_white': L.mat_simple('stencil', '#ece8df', rough=0.6),
        'stencil_dark': L.mat_simple('stencil_dk', '#1d1a16', rough=0.6),
        'plate': L.mat_metal('plate', '#c9c4b8', rough=0.3),
        'roadline': mat_roadline('roadline'),
    }


def hazard_stripes(mat_name='hazard'):
    import bpy
    m = bpy.data.materials[mat_name]
    nt = m.node_tree
    bsdf = [n for n in nt.nodes if n.type == 'BSDF_PRINCIPLED'][0]
    tc = nt.nodes.new('ShaderNodeTexCoord')
    mp = nt.nodes.new('ShaderNodeMapping')
    mp.inputs['Rotation'].default_value = (0, 0.785, 0)
    nt.links.new(tc.outputs['Object'], mp.inputs['Vector'])
    wv = nt.nodes.new('ShaderNodeTexWave')
    wv.wave_profile = 'SAW'
    wv.inputs['Scale'].default_value = 0.9
    nt.links.new(mp.outputs[0], wv.inputs['Vector'])
    r = nt.nodes.new('ShaderNodeValToRGB')
    r.color_ramp.interpolation = 'CONSTANT'
    r.color_ramp.elements[0].color = L.srgb('#151515')
    r.color_ramp.elements[1].position = 0.5
    r.color_ramp.elements[1].color = L.srgb('#E9B512')
    nt.links.new(wv.outputs['Fac'], r.inputs[0])
    nt.links.new(r.outputs[0], bsdf.inputs['Base Color'])


def lights(world, n, cam):
    w = WORLDS[world]
    el, az, strength, colour = w['sun']
    L.sky(strength=w['sky'], elev=el if w['tod'] != 'night' else -4, rot=180 - az)
    L.sun(el, az, strength=strength, angle={1: 2.0, 4: 1.5, 5: 0.5}.get(world, 1.2), color=colour)
    if w['flood'] >= 7:
        e = 5200 if world == 4 else 6500
        for px in POLE_X:
            L.spot((px, POLE_Y - 0.6, 13.4), (px * 0.85, 2.5, 0), e, angle=80, blend=0.7, color='#ffb066', radius=0.3)
        L.spot((WALL_FLOOD[0], WALL_FLOOD[1] - 0.4, WALL_FLOOD[2] - 0.1), (WALL_FLOOD[0], 9.0, 0), e * 0.7, angle=75, blend=0.7, color='#ffc68a', radius=0.25)
        for i in range(1, n + 1):
            L.point((slot_x(i, n), -2.6, 0.35), 18, '#ffd29a', 0.05)
    if w['flood'] >= 17:
        for mx in MAST_X:
            L.spot((mx, MAST_Y - 0.6, MAST_H - 0.6), (mx * 0.9, MAST_Y - 25, 0), 22000, angle=85, blend=0.7, color='#ffc68a', radius=0.4)


def build(values, key_value=None, key_slot=None, compare_slot=None, cam='game', sun_elev=16, preview=False, tod='day', world=None, crane_slot=None):
    """world: 1-5 world state (spec 9.3); overrides tod. None = design default (day, game look).
    crane_slot: put the empty crane over a slot (sprite rendering); key_value hangs a key container under it."""
    if world is None:
        world = TOD_WORLD.get(tod, 3)
    _CMATS.clear()
    L.reset()
    mats = materials(world)
    hazard_stripes()
    n = len(values)
    track(-30, 30, 0, mats, rocks=3600, seed=3)
    for i, v in enumerate(values, start=1):
        x = slot_x(i, n)
        flatcar(x, 0, mats)
        if v is not None:
            container(x, 0, DECK_Z, v, mats, name='c%d' % i)
    if key_value is not None or crane_slot is not None:
        crane(slot_x(key_slot if key_slot is not None else crane_slot, n), mats, key_value, hook_z=5.05)
    background(mats, world)
    foreground(mats, world)
    if cam == 'menu':
        far_scenery(mats, world)
    else:
        far_yard(mats, world)
    if WORLDS[world]['tod'] == 'night':
        wet_ground(mats)
    haze(world, cam)
    clouds(world)
    lights(world, n, cam)
    if compare_slot is not None:
        cx = slot_x(compare_slot, n)
        L.spot((slot_x(key_slot, n) - 0.3, -1.2, 9.6), (cx, -1.3, 2.5), 900, angle=24, blend=0.5, color='#ffd27a')
    if cam == 'game':
        c = CAMERA_GAME
        L.camera(c['loc'], c['target'], lens=c['lens'], fstop=c['fstop'], focus=c['focus'])
    elif cam == 'wide':
        c = CAMERA_GAME
        L.camera(c['loc'], c['target'], lens=c['lens'] * 1600 / 2000, fstop=c['fstop'], focus=c['focus'])
    elif cam == 'menu':
        L.camera((-20.0, -15.0, 3.2), (4.0, 1.0, 4.2), lens=30, fstop=5.6, focus=(-9, -1, 2.5))
    elif cam == 'detail':
        L.camera((-15.0, -8.2, 2.5), (-10.4, 0, 2.3), lens=55, fstop=4, focus=(-10.75, -1.2, 2.4))
    return mats


if __name__ == '__main__':
    argv = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else sys.argv[1:]
    if '--sprites' in argv:
        # slot / key / crane sprites with the plate camera: the batch lives in build_rail.py (same options)
        import build_rail
        build_rail.main(['--only', 'sprites'] + [x for x in argv if x != '--sprites'])
        sys.exit(0)
    import argparse
    ap = argparse.ArgumentParser()
    ap.add_argument('--out', required=True)
    ap.add_argument('--cam', default='game')
    ap.add_argument('--w', type=int, default=1600)
    ap.add_argument('--h', type=int, default=900)
    ap.add_argument('--samples', type=int, default=64)
    ap.add_argument('--state', default='predict')
    ap.add_argument('--exposure', type=float, default=0.0)
    ap.add_argument('--elev', type=float, default=16)
    ap.add_argument('--tod', default='day')
    ap.add_argument('--world', type=int, default=None)
    ap.add_argument('--plate', action='store_true')
    a = ap.parse_args(sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else sys.argv[1:])
    if a.state == 'predict':
        build([2, 4, 5, 6, None, 3], key_value=1, key_slot=5, compare_slot=4, cam=a.cam, sun_elev=a.elev, tod=a.tod, world=a.world)
    elif a.state == 'run':
        build([1, 4, 6, None, 3, 2], key_value=5, key_slot=4, compare_slot=3, cam=a.cam, sun_elev=a.elev, tod=a.tod, world=a.world)
    elif a.state == 'start':
        build([5, 2, 4, 6, 1, 3], cam=a.cam, sun_elev=a.elev, tod=a.tod, world=a.world)
    elif a.state == 'empty':
        build([None] * 6, cam=a.cam, world=a.world)
    elif a.state == 'sorted':
        build([1, 2, 3, 4, 5, 6], cam=a.cam, sun_elev=a.elev, world=a.world)
    w = a.world or TOD_WORLD.get(a.tod, 3)
    L.render_setup(a.w, a.h, a.samples, exposure=a.exposure + WORLDS[w]['exposure'])
    if a.plate:
        L.plate_camera()
    import time
    t = time.time()
    L.render_with_mask(a.out)
    print('RENDER_SECONDS', round(time.time() - t, 1))
