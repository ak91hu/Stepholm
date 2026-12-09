import os, sys, math, random
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))) if os.path.basename(os.path.dirname(os.path.abspath(__file__))) == 'gate' else os.path.dirname(os.path.abspath(__file__)))
import lib3d as L

VALUE_COLORS = {1: '#2D5DA8', 2: '#1F8A8A', 3: '#3E8E41', 4: '#C9A227', 5: '#D9762B', 6: '#B23A2E', 7: '#7A4BA8', 8: '#5B6770'}
SLOT_DX = 4.3
DECK_Z = 1.22


def slot_x(i, n=6):
    return (i - (n + 1) / 2) * SLOT_DX


def track(x0, x1, y, mats, sleepers=True):
    L.box('ballast', (x1 - x0, 4.2, 0.35), ((x0 + x1) / 2, y, 0.12), mats['gravel'], bevel=0.12, seg=3)
    for s in (-0.7175, 0.7175):
        L.box('rail', (x1 - x0, 0.075, 0.16), ((x0 + x1) / 2, y + s, 0.47), mats['rail'], bevel=0.012)
        L.box('railfoot', (x1 - x0, 0.15, 0.03), ((x0 + x1) / 2, y + s, 0.405), mats['rail'], bevel=0.008)
    if sleepers:
        x = x0 + 0.3
        k = 0
        while x < x1:
            L.box('sleeper%d' % k, (0.24, 2.6, 0.16), (x, y, 0.33), mats['wood'], bevel=0.02)
            x += 0.62
            k += 1


def bogie(x, y, mats):
    L.box('bogie', (2.0, 2.05, 0.32), (x, y, 0.78), mats['steel_dark'], bevel=0.03)
    for dx in (-0.62, 0.62):
        for dy in (-0.7175, 0.7175):
            L.cyl('wheel', 0.42, 0.13, (x + dx, y + dy, 0.92 - 0.38), mats['wheel'], rot=(math.pi / 2, 0, 0), verts=48)
            L.cyl('hub', 0.12, 0.17, (x + dx, y + dy * 1.02, 0.54), mats['steel_dark'], rot=(math.pi / 2, 0, 0), verts=24)
    for dy in (-1.08, 1.08):
        L.box('spring', (0.5, 0.12, 0.26), (x, y + dy, 0.8), mats['steel_dark'], bevel=0.02)
        for k in range(4):
            L.cyl('coil', 0.045, 0.24, (x - 0.18 + k * 0.12, y + dy * 1.07, 0.8), mats['rail'], verts=12)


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
    for dx in (-1.35, 1.35):
        for dy in (-1.1, 1.1):
            L.box('twistlock', (0.16, 0.16, 0.08), (x + dx, y + dy, DECK_Z + 0.04), mats['yellow_paint'], bevel=0.01)
    L.text('carno', 'CW 33 %02d' % int(abs(x) * 7 % 97), 0.16, (x - 1.3, y - 1.296, DECK_Z - 0.3), font=L.FONT_INTER_B, mat=mats['stencil_white'], extrude=0.001)


def container(x, y, z, value, mats, name='box', rust=0.08):
    col = VALUE_COLORS[value]
    m = L.mat_paint('cont%d' % value, col, rust=rust, dirt=0.5, rough=0.45, scale=7.0, corrugate=0.9, rib=0.14, axis='X', metallic=0.2)
    mend = L.mat_paint('contend%d' % value, col, rust=rust, dirt=0.5, rough=0.45, scale=7.0, corrugate=0.6, rib=0.11, axis='Y', metallic=0.2)
    W, D, H = 3.0, 2.44, 2.59
    L.box(name, (W - 0.12, D - 0.06, H - 0.12), (x, y, z + H / 2), m, bevel=0.015)
    L.box(name + 'endR', (0.05, D - 0.14, H - 0.2), (x + W / 2 - 0.03, y, z + H / 2), mend, bevel=0.01)
    L.box(name + 'endL', (0.05, D - 0.14, H - 0.2), (x - W / 2 + 0.03, y, z + H / 2), mend, bevel=0.01)
    frame = L.mat_paint('frame%d' % value, col, rust=rust + 0.1, dirt=0.65, rough=0.5, scale=4, metallic=0.25)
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


def crane(x, mats, hang_value=None, hook_z=5.0):
    yel = mats['crane']
    for ly in (-3.9, 3.9):
        for lx in (-1.15, 1.15):
            L.box('leg', (0.42, 0.42, 8.4), (x + lx, ly, 4.2 + 0.1), yel, bevel=0.03)
        L.box('sillbeam', (3.1, 0.5, 0.55), (x, ly, 0.6), yel, bevel=0.03)
        for lx in (-1.0, 1.0):
            L.box('wheelhouse', (0.8, 0.7, 0.45), (x + lx, ly, 0.28), mats['steel_dark'], bevel=0.03)
        L.box('hazard', (3.12, 0.52, 0.18), (x, ly, 0.92), mats['hazard'], bevel=0.01)
        L.rod('brace', (x - 1.15, ly, 1.2), (x + 1.15, ly, 6.0), 0.07, yel)
        L.rod('brace', (x + 1.15, ly, 1.2), (x - 1.15, ly, 6.0), 0.07, yel)
    L.box('girder', (1.1, 9.2, 0.95), (x - 0.62, 0, 8.75), yel, bevel=0.04)
    L.box('girder', (1.1, 9.2, 0.95), (x + 0.62, 0, 8.75), yel, bevel=0.04)
    L.box('walkway', (0.7, 9.0, 0.06), (x - 1.55, 0, 8.3), mats['grating'], bevel=0)
    for k in range(10):
        L.rod('rail_post', (x - 1.85, -4.4 + k * 0.98, 8.3), (x - 1.85, -4.4 + k * 0.98, 9.35), 0.025, yel)
    L.rod('handrail', (x - 1.85, -4.5, 9.35), (x - 1.85, 4.5, 9.35), 0.03, yel)
    L.box('trolley', (2.4, 1.7, 1.05), (x, -0.4, 9.75), mats['crane_dark'], bevel=0.04)
    L.box('cab', (1.5, 1.4, 1.5), (x - 1.75, -2.6, 7.7), yel, bevel=0.05)
    L.box('cabglass', (0.05, 1.2, 0.8), (x - 1.0, -2.6, 7.85), mats['glass_tint'], bevel=0.01)
    L.box('cabglass2', (1.3, 0.05, 0.8), (x - 1.75, -3.31, 7.85), mats['glass_tint'], bevel=0.01)
    L.cyl('beacon', 0.12, 0.2, (x + 0.7, -0.4, 10.38), mats['beacon'], verts=24)
    L.point((x + 0.7, -0.4, 10.5), 25, '#ffa040', 0.08)
    top = 9.2
    sp_z = hook_z + 2.59 + 0.12
    for dx in (-1.05, 1.05):
        for dy in (-0.75, 0.75):
            L.rod('cable', (x + dx * 0.35, -0.4 + dy * 0.3, top), (x + dx, dy, sp_z + 0.2), 0.018, mats['cable'], verts=8)
    L.box('hookblock', (0.9, 0.7, 0.5), (x, 0, sp_z + 0.62), mats['crane_dark'], bevel=0.04)
    L.box('spreader', (3.1, 0.3, 0.22), (x, -1.1, sp_z), yel, bevel=0.02)
    L.box('spreader', (3.1, 0.3, 0.22), (x, 1.1, sp_z), yel, bevel=0.02)
    L.box('spreader', (0.3, 2.5, 0.22), (x - 1.35, 0, sp_z), yel, bevel=0.02)
    L.box('spreader', (0.3, 2.5, 0.22), (x + 1.35, 0, sp_z), yel, bevel=0.02)
    L.box('spreader_c', (0.5, 2.5, 0.3), (x, 0, sp_z + 0.1), mats['crane_dark'], bevel=0.02)
    if hang_value is not None:
        container(x, 0, hook_z, hang_value, mats, name='key', rust=0.06)


def far_scenery(mats, state):
    """Everything beyond the warehouse end, seen only by the menu camera (looks east, +x)."""
    L.box('ground_far', (700, 400, 0.1), (330, 60, -0.07), mats['ground'], bevel=0)
    # yard fan: three more tracks running east
    for k, y in enumerate((-9.0, 15.0, 28.0)):
        track(26, 220, y, mats, sleepers=(k != 2))
    track(-40, 26, -9.0, mats)
    # parked wagons on the far tracks; fewer in early world states
    n_wag = {1: 0, 2: 3, 3: 7, 4: 7, 5: 9}[state]
    random.seed(7)
    for k in range(n_wag):
        bx = 52 + k * 15.5 + random.uniform(-2, 2)
        y = (15.0, 28.0, -9.0)[k % 3]
        L.box('farcar%d' % k, (12.0, 2.9, 3.3), (bx, y, 2.7), L.mat_paint('fc%d' % k, ['#6f4a3a', '#4f5a5e', '#7d6b4c', '#3f4f3c'][k % 4], rust=0.2, dirt=0.6, corrugate=0.7, rib=0.25, axis='X', scale=5), bevel=0.06)
        bogie(bx - 4.5, y, mats)
        bogie(bx + 4.5, y, mats)
    # second hall and a silo block further east
    L.box('hall2', (70, 24, 12), (110, 52, 6), L.mat_paint('hall2', '#9a9a92', rust=0.05, dirt=0.5, corrugate=0.8, rib=0.3, axis='X', scale=4.0), bevel=0.1)
    L.box('hall2roof', (71, 25, 0.6), (110, 52, 12.2), mats['steel_dark'], bevel=0.1)
    for k in range(4):
        L.cyl('silo%d' % k, 4.2, 26, (168 + k * 9.5, 64, 13), L.mat_concrete('silo%d' % k, '#a7a296', scale=0.4, stains=0.6), verts=48)
    # catenary / light masts along the fan
    for k in range(10):
        px = 40 + k * 18
        L.cyl('mast%d' % k, 0.16, 14, (px, 21.5, 7), mats['steel_grey'], verts=16)
        L.box('mastlamp%d' % k, (1.2, 0.5, 0.25), (px, 21.0, 13.8), mats['steel_dark'], bevel=0.03)
        L.box('mastglass%d' % k, (1.0, 0.4, 0.02), (px, 21.0, 13.66), mats['lamp_glow'], bevel=0)
    # tree line and hills on the horizon
    leaf = L.mat_moss('treeline')
    random.seed(3)
    bark = L.mat_wood('treebark', '#5a4a3a', '#3a2e24', rough=0.9, scale=3)
    for k in range(95):
        tx = 230 + random.uniform(0, 170)
        ty = -90 + k * 2.6 + random.uniform(-2, 2)
        h = random.uniform(9, 17)
        L.cyl('trunk%d' % k, 0.35, h * 0.5, (tx, ty, h * 0.25), bark, verts=8)
        for j in range(5):
            r = h * random.uniform(0.16, 0.26)
            ob = L.sphere('crown%d_%d' % (k, j), r, (tx + random.uniform(-2.2, 2.2), ty + random.uniform(-2.2, 2.2), h * random.uniform(0.5, 0.85)), leaf, sub=2)
            ob.scale = (random.uniform(0.8, 1.2), random.uniform(0.8, 1.2), random.uniform(0.7, 1.0))
    hill = L.mat_concrete('hill', '#6f7a6a', scale=0.05, rough=0.95, stains=0.2)
    for k, (hx, hy, rx, rz) in enumerate(((620, -60, 180, 38), (700, 60, 240, 55), (560, 140, 160, 30))):
        ob = L.sphere('hill%d' % k, 1.0, (hx, hy, 0), hill, sub=4)
        ob.scale = (rx * 0.35, rx, rz)


def haze(tod):
    """Aerial perspective: a homogeneous volume over the yard; ground fog at dawn."""
    import bpy
    dens = {'dawn': 0.010, 'morning': 0.0012, 'day': 0.0004, 'dusk': 0.0006, 'night': 0.0008}[tod]
    hgt = 9 if tod == 'dawn' else 60
    fog = bpy.data.materials.new('haze')
    fog.use_nodes = True
    nt = fog.node_tree
    for n in list(nt.nodes):
        if n.type == 'BSDF_PRINCIPLED':
            nt.nodes.remove(n)
    vol = nt.nodes.new('ShaderNodeVolumePrincipled')
    vol.inputs['Density'].default_value = dens
    vol.inputs['Color'].default_value = (0.86, 0.9, 0.97, 1)
    nt.links.new(vol.outputs[0], nt.nodes['Material Output'].inputs['Volume'])
    L.box('haze', (1400, 900, hgt), (300, 60, hgt / 2 - 0.2), fog, bevel=0)


def wet_ground(mats):
    """World state 5: after rain - puddles (low roughness) masked by noise on ground and ballast."""
    import bpy
    for key in ('ground', 'gravel'):
        m = bpy.data.materials[mats[key].name]
        nt = m.node_tree
        bsdf = [n for n in nt.nodes if n.type == 'BSDF_PRINCIPLED'][0]
        nz, _ = L._noise(nt, 0.35 if key == 'ground' else 0.6, 6, 0.6)
        mask = L._ramp(nt, nz.outputs['Fac'], 0.52, 0.58, (0.08, 0.08, 0.08, 1), (0.75, 0.75, 0.75, 1))
        nt.links.new(mask.outputs[0], bsdf.inputs['Roughness'])
        col = bsdf.inputs['Base Color'].links[0].from_socket
        dark = L._mix(nt, 0.55, col, (0.02, 0.02, 0.02, 1), 'MULTIPLY')
        nt.links.new(dark, bsdf.inputs['Base Color'])


def background(mats, extent=(-40, 40)):
    x0, x1 = extent
    L.box('ground', (x1 - x0 + 60, 80, 0.1), (0, 10, -0.06), mats['ground'], bevel=0)
    track(x0, x1, 7.5, mats)
    for k, (bx, v) in enumerate(((-22, 8), (-16, 8), (-9.5, 7), (12, 8), (18.5, 7), (25, 8))):
        L.box('boxcar', (6.0, 2.9, 3.2), (bx, 7.5, 2.65), L.mat_paint('bc%d' % k, ['#6f4a3a', '#4f5a5e', '#7d6b4c'][k % 3], rust=0.15, dirt=0.6, corrugate=0.7, rib=0.25, axis='X', scale=5), bevel=0.06)
        bogie(bx - 2.0, 7.5, mats)
        bogie(bx + 2.0, 7.5, mats)
    L.box('warehouse', (90, 1.0, 14), (0, 21, 7), L.mat_paint('wh', '#8c9296', rust=0.05, dirt=0.4, corrugate=0.8, rib=0.3, axis='X', scale=4.0), bevel=0.05)
    L.box('roofedge', (90, 1.6, 0.5), (0, 20.6, 14.1), mats['steel_dark'], bevel=0.04)
    for k in range(9):
        L.box('door', (6.0, 0.15, 7.0), (-36 + k * 9, 20.45, 3.5), L.mat_paint('dr%d' % k, '#5d6870', rust=0.05, corrugate=0.6, rib=0.18, axis='Z', scale=4), bevel=0.03)
        L.text('dno%d' % k, str(k + 1), 1.0, (-36 + k * 9, 20.36, 8.2), font=L.FONT_ANTON, mat=mats['stencil_white'], extrude=0.001)
    for k in range(7):
        px = -30 + k * 10
        L.cyl('pole', 0.13, 13, (px, 13.5, 6.5), mats['steel_grey'], verts=20)
        L.box('lamp', (1.2, 0.5, 0.25), (px, 13.1, 13), mats['steel_dark'], bevel=0.03)
        L.box('lampglass', (1.0, 0.4, 0.02), (px, 13.1, 12.86), mats['lamp_glow'], bevel=0)
    L.scatter_rocks(350, (-24, 24), (-2.1, 2.1), 0.3, (0.025, 0.06), mats['rock'], seed=3)
    L.scatter_rocks(120, (-24, 24), (-4.5, -2.3), 0.0, (0.02, 0.05), mats['rock'], seed=4)


def materials():
    return {
        'gravel': L.mat_gravel('gravel'),
        'rock': L.mat_concrete('rock', '#57534c', scale=8, rough=0.9),
        'ground': L.mat_gravel('ground', '#4a4741', '#6e695f', '#2f2d2a', scale=18, strength=0.5),
        'rail': L.mat_metal('rail', '#8a8580', rough=0.35, rust=0.35),
        'wheel': L.mat_metal('wheel', '#5a5550', rough=0.45, rust=0.5),
        'wood': L.mat_wood('wood', '#6b5a48', '#3a2e22', weather=0.45),
        'steel_dark': L.mat_paint('steel_dark', '#2a2c2e', rust=0.2, dirt=0.4, rough=0.55, metallic=0.3, scale=6),
        'deck_steel': L.mat_paint('deck', '#3a3d40', rust=0.2, dirt=0.5, rough=0.6, metallic=0.3, scale=6),
        'steel_grey': L.mat_metal('steelgrey', '#9aa0a4', rough=0.45, rust=0.1),
        'yellow_paint': L.mat_paint('ylw', '#E2B31B', rust=0.2, scale=6),
        'crane': L.mat_paint('crane', '#E5B21E', rust=0.07, dirt=0.4, rough=0.38, scale=6, metallic=0.15),
        'crane_dark': L.mat_paint('crane_dark', '#33363a', rust=0.06, dirt=0.4, rough=0.5, scale=6),
        'hazard': L.mat_simple('hazard', '#1b1b1b', rough=0.5),
        'grating': L.mat_metal('grating', '#6c6f72', rough=0.55, rust=0.25),
        'cable': L.mat_metal('cable', '#3a3a3a', rough=0.4),
        'glass_tint': L.mat_simple('glass', '#9fb6c2', rough=0.05, transmission=0.9, ior=1.5),
        'beacon': L.mat_simple('beacon', '#ff8a1c', rough=0.2, emission='#ff8a1c', strength=12),
        'lamp_glow': L.mat_simple('lampglow', '#fff4d6', emission='#ffe7b5', strength=6),
        'stencil_white': L.mat_simple('stencil', '#ece8df', rough=0.6),
        'stencil_dark': L.mat_simple('stencil_dk', '#1d1a16', rough=0.6),
        'plate': L.mat_metal('plate', '#c9c4b8', rough=0.3),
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


def build(values, key_value=None, key_slot=None, compare_slot=None, cam='game', sun_elev=16, preview=False, tod='day', world=None):
    """world: 1-5 world state (5.12); overrides tod. None = design default (day, game look)."""
    if world is not None:
        tod = {1: 'dawn', 2: 'morning', 3: 'day', 4: 'dusk', 5: 'night'}[world]
    L.reset()
    mats = materials()
    hazard_stripes()
    n = len(values)
    track(-26, 26, 0, mats)
    for i, v in enumerate(values, start=1):
        x = slot_x(i, n)
        flatcar(x, 0, mats)
        if v is not None:
            container(x, 0, DECK_Z, v, mats, name='c%d' % i)
    if key_value is not None:
        crane(slot_x(key_slot, n), mats, key_value, hook_z=5.05)
    if tod in ('dusk', 'night'):
        mats['lamp_glow'] = L.mat_simple('lampglow2', '#fff4d6', emission='#ffc27a', strength=40)
    background(mats)
    if cam == 'menu':
        far_scenery(mats, world or 3)
    if tod == 'night':
        wet_ground(mats)
    if cam == 'menu':
        haze(tod)
    if tod == 'dawn':
        L.sky(strength=0.16, elev=1.2, rot=-60)
        L.sun(1.2, -40, strength=0.9, angle=2.0, color='#ffb88a')
    elif tod == 'morning':
        L.sky(strength=0.24, elev=8, rot=-60)
        L.sun(8, -40, strength=3.0, angle=1.2, color='#ffd6a8')
    elif tod == 'night':
        L.sky(strength=0.05, elev=-4, rot=-140)
        L.sun(25, 60, strength=0.25, angle=0.5, color='#a9c1ff')
        for k in range(7):
            px = -30 + k * 10
            L.spot((px, 13.0, 12.7), (px, 8.5, 0), 6500, angle=80, blend=0.7, color='#ffb066', radius=0.3)
        for k in range(10):
            px = 40 + k * 18
            L.spot((px, 21.0, 13.5), (px, 12, 0), 14000, angle=85, blend=0.7, color='#ffc68a', radius=0.3)
        for i in range(1, n + 1):
            L.point((slot_x(i, n), -2.6, 0.35), 18, '#ffd29a', 0.05)
        red = L.mat_simple('sig_r', '#ff2a1a', emission='#ff2a1a', strength=25)
        grn = L.mat_simple('sig_g', '#28ff6a', emission='#28ff6a', strength=25)
        for k, (sx, sy, m_) in enumerate(((30, -6.8, red), (60, -6.8, grn), (90, 12.8, red), (120, 25.8, grn))):
            L.cyl('sigpost%d' % k, 0.08, 4.0, (sx, sy, 2.0), mats['steel_dark'], verts=12)
            L.box('sighead%d' % k, (0.35, 0.3, 0.8), (sx, sy, 4.3), mats['steel_dark'], bevel=0.03)
            L.sphere('siglamp%d' % k, 0.09, (sx, sy - 0.16, 4.45), m_, sub=2)
            L.point((sx, sy - 0.5, 4.45), 4, '#ff3a2a' if m_ is red else '#3aff7a', 0.05)
    elif tod == 'dusk':
        L.sky(strength=0.12, elev=0.8, rot=-140)
        L.sun(0.8, -115, strength=1.6, angle=1.5, color='#ff8a4a')
        for k in range(7):
            px = -30 + k * 10
            L.spot((px, 13.0, 12.7), (px, 8.5, 0), 5200, angle=80, blend=0.7, color='#ffb066', radius=0.3)
        for i in range(1, n + 1):
            L.point((slot_x(i, n), -2.6, 0.35), 18, '#ffd29a', 0.05)
    else:
        L.sky(strength=0.28, elev=sun_elev, rot=-140)
        L.sun(sun_elev, -115, strength=3.8, angle=1.2, color='#ffdcb4')
    if compare_slot is not None:
        cx = slot_x(compare_slot, n)
        L.spot((slot_x(key_slot, n) - 0.3, -1.2, 9.6), (cx, -1.3, 2.5), 900, angle=24, blend=0.5, color='#ffd27a')
    if cam == 'game':
        L.camera((-1.0, -27.5, 8.6), (0.6, 0.6, 4.3), lens=34, fstop=11, focus=(0, -1, 2.5))
    elif cam == 'wide':
        L.camera((-1.0, -27.5, 8.6), (0.6, 0.6, 4.3), lens=34 * 1600 / 2000, fstop=11, focus=(0, -1, 2.5))
    elif cam == 'menu':
        L.camera((-20.0, -15.0, 3.2), (4.0, 1.0, 4.2), lens=30, fstop=5.6, focus=(-9, -1, 2.5))
    elif cam == 'detail':
        L.camera((-15.0, -8.2, 2.5), (-10.4, 0, 2.3), lens=55, fstop=4, focus=(-10.75, -1.2, 2.4))
    return mats


if __name__ == '__main__':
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
    elif a.state == 'sorted':
        build([1, 2, 3, 4, 5, 6], cam=a.cam, sun_elev=a.elev, world=a.world)
    exp = a.exposure + ({1: 0.4, 5: 1.6}.get(a.world, 0.0) if a.world else 0.0)
    L.render_setup(a.w, a.h, a.samples, exposure=exp)
    if a.plate:
        L.plate_camera()
    import time
    t = time.time()
    L.render_with_mask(a.out)
    print('RENDER_SECONDS', round(time.time() - t, 1))
