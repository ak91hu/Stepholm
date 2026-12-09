import os, sys, math, random
import bpy
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))) if os.path.basename(os.path.dirname(os.path.abspath(__file__))) == 'gate' else os.path.dirname(os.path.abspath(__file__)))
import lib3d as L
from mathutils import Vector


# ------------------------------------------------------------------ data (computed, not drawn by hand)

def linear_probe_table(keys, m=11):
    t = [None] * m
    probes = {}
    for k in keys:
        seq = []
        for i in range(m):
            s = (k % m + i) % m
            seq.append(s)
            if t[s] is None:
                t[s] = k
                break
        probes[k] = seq
    return t, probes


class RB:
    def __init__(self):
        self.nil = {'key': None, 'red': False}
        self.root = self.nil

    def rot(self, x, left):
        a, b = ('right', 'left') if left else ('left', 'right')
        y = x[a]
        x[a] = y[b]
        if y[b] is not self.nil:
            y[b]['p'] = x
        y['p'] = x['p']
        if x['p'] is self.nil:
            self.root = y
        elif x is x['p'][b]:
            x['p'][b] = y
        else:
            x['p'][a] = y
        y[b] = x
        x['p'] = y

    def insert(self, k, fix=True):
        z = {'key': k, 'red': True, 'left': self.nil, 'right': self.nil, 'p': self.nil}
        y, x = self.nil, self.root
        while x is not self.nil:
            y = x
            x = x['left'] if k < x['key'] else x['right']
        z['p'] = y
        if y is self.nil:
            self.root = z
        elif k < y['key']:
            y['left'] = z
        else:
            y['right'] = z
        if fix:
            self.fixup(z)
        return z

    def fixup(self, z):
        while z['p']['red']:
            pl = z['p'] is z['p']['p']['left']
            u = z['p']['p']['right'] if pl else z['p']['p']['left']
            if u['red']:
                z['p']['red'] = False
                u['red'] = False
                z['p']['p']['red'] = True
                z = z['p']['p']
            else:
                if z is (z['p']['right'] if pl else z['p']['left']):
                    z = z['p']
                    self.rot(z, pl)
                z['p']['red'] = False
                z['p']['p']['red'] = True
                self.rot(z['p']['p'], not pl)
        self.root['red'] = False

    def layout(self):
        out = []
        idx = [0]

        def walk(n, d):
            if n is self.nil:
                return
            walk(n['left'], d + 1)
            n['x'] = idx[0]
            n['d'] = d
            idx[0] += 1
            out.append(n)
            walk(n['right'], d + 1)
        walk(self.root, 0)
        return out


def heap_build(a):
    a = list(a)
    n = len(a)

    def heapify(i):
        l, r = 2 * i + 1, 2 * i + 2
        g = i
        if l < n and a[l] > a[g]:
            g = l
        if r < n and a[r] > a[g]:
            g = r
        if g != i:
            a[i], a[g] = a[g], a[i]
            heapify(g)
    for i in range(n // 2 - 1, -1, -1):
        heapify(i)
    return a


# ------------------------------------------------------------------ 1. post office (hashing)

def postoffice(cam='hero'):
    L.reset()
    keys_before = [10, 22, 31, 4, 15, 28, 17, 88]
    table, probes = linear_probe_table(keys_before)
    walnut = L.mat_wood('walnut', '#6a4429', '#2c1a0f', rough=0.38, scale=3, weather=0.0)
    oak = L.mat_wood('oak', '#9b7346', '#5a3e22', rough=0.5, scale=2, weather=0.05)
    brass = L.mat_metal('brass', '#c9a05a', rough=0.22)
    paper = L.mat_paper('paper', '#efe6d2')
    paper2 = L.mat_paper('paper2', '#e9dcc0')
    ink = L.mat_simple('ink', '#1d2a44', rough=0.5)
    red = L.mat_simple('wax', '#8e1b1b', rough=0.35, coat=0.4)
    wall = L.mat_paint('plaster', '#cbbca3', rust=0.0, dirt=0.12, rough=0.92, scale=14, metallic=0.0, ao=False)
    floor = L.mat_wood('floor', '#7a5a3a', '#3e2b19', rough=0.45, scale=1.4)
    marble = L.mat_concrete('marble', '#d9d4cb', scale=1.2, rough=0.25, stains=0.1)
    m = 11
    cw, ch, cd = 0.36, 0.32, 0.42
    W = m * cw + 0.08
    L.box('wall', (12, 0.2, 6), (0, 0.75, 3), wall, bevel=0)
    L.box('floor', (12, 8, 0.1), (0, -2, -0.05), floor, bevel=0)
    base_z = 1.15
    L.box('cab_back', (W, 0.03, 1.35), (0, cd / 2, base_z + 0.62), walnut, bevel=0.005)
    L.box('cab_body', (W + 0.12, cd + 0.06, 1.0), (0, 0, base_z - 0.52), walnut, bevel=0.015)
    for r in range(3):
        L.box('shelf', (W, cd, 0.025), (0, 0, base_z + r * (ch + 0.1) - 0.01), walnut, bevel=0.004)
    L.box('top', (W + 0.16, cd + 0.1, 0.06), (0, 0, base_z + 2 * (ch + 0.1) + 0.06), walnut, bevel=0.015)
    for i in range(m + 1):
        L.box('div', (0.02, cd, 2 * (ch + 0.1)), (-W / 2 + 0.04 + i * cw, 0, base_z + (ch + 0.1) - 0.01), walnut, bevel=0.003)
    for i in range(m):
        x = -W / 2 + 0.04 + (i + 0.5) * cw
        L.box('plate%d' % i, (0.13, 0.008, 0.06), (x, -cd / 2 - 0.004, base_z - 0.045), brass, bevel=0.004)
        L.text('pn%d' % i, str(i), 0.045, (x, -cd / 2 - 0.0095, base_z - 0.045), font=L.FONT_INTER_B, mat=L.mat_simple('engr', '#3b2a12', rough=0.4), extrude=0.0005)
        k = table[i]
        if k is not None:
            env = L.box('env%d' % i, (0.27, 0.006, 0.19), (x, -0.02, base_z + 0.12), paper if i % 2 else paper2, bevel=0.002, rot=(math.radians(-8), 0, 0))
            L.text('ek%d' % i, str(k), 0.08, (x, -0.0228, base_z + 0.13), font=L.FONT_INTER_B, mat=ink, extrude=0.0002, rot=(math.radians(90 - 8), 0, 0))
        for e in range(random.randint(0, 2)):
            L.box('old%d_%d' % (i, e), (0.25, 0.004, 0.17), (x + random.uniform(-0.02, 0.02), 0.05 + e * 0.02, base_z + ch + 0.1 + 0.1), paper2, bevel=0.002, rot=(math.radians(-6), 0, math.radians(random.uniform(-4, 4))))
    L.box('counter', (W + 1.4, 0.75, 0.06), (0, -1.05, 1.0), marble, bevel=0.01)
    L.box('counter_body', (W + 1.3, 0.65, 0.95), (0, -1.0, 0.5), oak, bevel=0.01)
    new_key = 59
    L.box('newenv', (0.30, 0.2, 0.006), (0.35, -1.0, 1.034), paper, bevel=0.002, rot=(0, 0, math.radians(-12)))
    L.text('newk', str(new_key), 0.08, (0.35, -1.0, 1.038), font=L.FONT_INTER_B, mat=ink, extrude=0.0003, rot=(0, 0, math.radians(-12)))
    L.cyl('seal', 0.025, 0.008, (0.45, -0.95, 1.04), red, verts=24)
    L.cyl('stamp_h', 0.035, 0.12, (-0.6, -1.0, 1.1), oak, verts=24)
    L.cyl('stamp_b', 0.05, 0.03, (-0.6, -1.0, 1.045), brass, verts=32)
    L.cyl('ink_pad', 0.11, 0.025, (-0.85, -1.05, 1.045), L.mat_metal('tin', '#6b6f72', 0.4), verts=40)
    L.box('ledger', (0.42, 0.3, 0.035), (-1.6, -1.1, 1.05), L.mat_simple('leather', '#5a2a1a', rough=0.6), bevel=0.006, rot=(0, 0, math.radians(8)))
    L.cyl('lamp_base', 0.09, 0.03, (1.75, -1.05, 1.045), brass, verts=32)
    L.rod('lamp_arm', (1.75, -1.05, 1.06), (1.6, -1.0, 1.55), 0.012, brass)
    L.cyl('lamp_shade', 0.14, 0.12, (1.55, -1.0, 1.6), L.mat_simple('green_glass', '#1f5a3a', rough=0.15, coat=0.6), verts=32, r2=0.05)
    L.point((1.55, -1.0, 1.5), 40, '#ffcf8a', 0.04)
    L.area((-4, -3, 3.5), (0, 0, 1.4), 2.5, 600, '#dfe9ff')
    L.area((2.5, -4, 2.5), (0, 0, 1.4), 3, 120, '#ffe0b8')
    L.world_color('#20242c', 0.4)
    if cam == 'hero':
        L.camera((0.1, -5.2, 1.95), (0.0, 0, 1.5), lens=40, fstop=5.6, focus=(0, -0.2, 1.4))
    return table, probes


# ------------------------------------------------------------------ 2. forest (red-black tree)

def forest(cam='hero'):
    L.reset()
    t = RB()
    for k in [11, 2, 14, 1, 7, 15, 5, 8]:
        t.insert(k)
    z = t.insert(4, fix=False)
    nodes = t.layout()
    moss = L.mat_moss('moss')
    soil = L.mat_concrete('soil', '#4a3b2a', scale=6, rough=0.95)
    bark = L.mat_bark('bark')
    jasper = L.mat_paint('jasper', '#A3241E', rust=0.0, dirt=0.25, rough=0.18, scale=10, metallic=0.0)
    obsidian = L.mat_simple('obsidian', '#09090a', rough=0.28, coat=0.5)
    ivory = L.mat_simple('ivory', '#efe6cf', rough=0.35)
    L.box('ground', (40, 30, 0.2), (0, 2, -0.1), moss, bevel=0)
    for i in range(260):
        L.box('leaf%d' % i, (0.12, 0.06, 0.004), (random.uniform(-8, 8), random.uniform(-4, 6), 0.012), L.mat_simple('leaf%d' % (i % 4), ['#7a4a1c', '#9a6a28', '#5d3a16', '#a8562a'][i % 4], rough=0.7), bevel=0.003, rot=(0, 0, random.random() * 6.28))
    pos = {}
    sx, sy = 1.25, 1.45
    xs = [n['x'] for n in nodes]
    cx = (min(xs) + max(xs)) / 2
    for n in nodes:
        pos[id(n)] = Vector(((n['x'] - cx) * sx, 2.6 - n['d'] * sy, 0.0))
    for n in nodes:
        for c in ('left', 'right'):
            ch = n[c]
            if ch is not t.nil:
                a, b = pos[id(n)], pos[id(ch)]
                L.rod('root', (a.x, a.y, 0.06), (b.x, b.y, 0.06), 0.06, bark, verts=12)
                mid = (a + b) / 2
                L.rod('root2', (a.x, a.y, 0.05), (mid.x + 0.1, mid.y, 0.04), 0.035, bark, verts=10)
    for n in nodes:
        p = pos[id(n)]
        new = n is z
        if n['red']:
            L.cyl('node%d' % n['key'], 0.42, 0.2, (p.x, p.y, 0.13), jasper, verts=64, bevel=0.03, seg=3)
        else:
            L.prism('node%d' % n['key'], 0.45, 0.2, (p.x, p.y, 0.13), sides=6, mat=obsidian, rot=(0, 0, math.radians(30)), bevel=0.03)
        L.text('k%d' % n['key'], str(n['key']), 0.4, (p.x, p.y - 0.02, 0.235), rot=(0, 0, 0), font=L.FONT_INTER_B, mat=ivory, extrude=0.004)
        L.torus('ring%d' % n['key'], 0.47 if n['red'] else 0.5, 0.02, (p.x, p.y, 0.05), soil)
        if new:
            L.point((p.x, p.y, 1.4), 6, '#ffd9a0', 0.2)
    L.scatter_rocks(80, (-6, 6), (-3, 4), 0.0, (0.03, 0.09), L.mat_concrete('pebble', '#6b665e', 6), seed=7)
    canopy = L.mat_simple('canopy', '#000000')
    nt = canopy.node_tree
    bsdf = [x for x in nt.nodes if x.type == 'BSDF_PRINCIPLED'][0]
    out = [x for x in nt.nodes if x.type == 'OUTPUT_MATERIAL'][0]
    tr = nt.nodes.new('ShaderNodeBsdfTransparent')
    mix = nt.nodes.new('ShaderNodeMixShader')
    nz = nt.nodes.new('ShaderNodeTexNoise')
    nz.inputs['Scale'].default_value = 1.6
    nz.inputs['Detail'].default_value = 6
    rp = nt.nodes.new('ShaderNodeValToRGB')
    rp.color_ramp.elements[0].position = 0.58
    rp.color_ramp.elements[1].position = 0.61
    nz.inputs['Scale'].default_value = 0.25
    nt.links.new(nz.outputs['Fac'], rp.inputs[0])
    nt.links.new(rp.outputs[0], mix.inputs[0])
    nt.links.new(bsdf.outputs[0], mix.inputs[1])
    nt.links.new(tr.outputs[0], mix.inputs[2])
    nt.links.new(mix.outputs[0], out.inputs[0])
    L.box('canopy', (60, 60, 0.01), (0, 0, 16), canopy, bevel=0)
    L.sky(strength=0.35, elev=55, rot=30)
    L.sun(55, -150, strength=4.5, angle=1.0, color='#fff0d0')
    if cam == 'hero':
        L.camera((0.0, -4.2, 11.5), (0.0, 0.25, 0.0), lens=30, fstop=11, focus=(0, 0.2, 0))
    return nodes, z


# ------------------------------------------------------------------ 3. dispatch (max-heap: tree + array)

def mat_blockwall(name, hexcolor='#b9b2a3'):
    """Painted concrete-block wall: brick texture mortar joints, roller-paint grain, scuffs."""
    m, nt, bsdf = L._nodes(name)
    tc = nt.nodes.new('ShaderNodeTexCoord')
    br = nt.nodes.new('ShaderNodeTexBrick')
    br.inputs['Scale'].default_value = 2.5
    br.inputs['Mortar Size'].default_value = 0.012
    br.inputs['Brick Width'].default_value = 0.8
    br.inputs['Row Height'].default_value = 0.4
    br.inputs['Color1'].default_value = L.srgb(hexcolor)
    br.inputs['Color2'].default_value = L.srgb('#aea796')
    br.inputs['Mortar'].default_value = L.srgb('#9c9586')
    mp = nt.nodes.new('ShaderNodeMapping')
    mp.inputs['Rotation'].default_value = (math.pi / 2, 0, 0)
    nt.links.new(tc.outputs['Object'], mp.inputs['Vector'])
    nt.links.new(mp.outputs[0], br.inputs['Vector'])
    nz, _ = L._noise(nt, 140, 6, 0.6)
    nz2, _ = L._noise(nt, 1.5, 8, 0.6)
    scuff = L._ramp(nt, nz2.outputs['Fac'], 0.35, 0.75, L.srgb('#8f887a'), (1, 1, 1, 1))
    col = L._mix(nt, 1.0, br.outputs['Color'], scuff.outputs[0], 'MULTIPLY')
    nt.links.new(col, bsdf.inputs['Base Color'])
    bsdf.inputs['Roughness'].default_value = 0.75
    h = L._mix(nt, 0.5, br.outputs['Fac'], nz.outputs['Fac'], 'ADD')
    nt.links.new(L._bump(nt, h, 0.35, 0.01), bsdf.inputs['Normal'])
    return m


def gauge(name, x, z, y, r, brass, face_mat, needle_mat, glass, angle=0.3):
    L.cyl(name + '_bezel', r, 0.07, (x, y - 0.035, z), brass, rot=(math.pi / 2, 0, 0), verts=48, bevel=0.008)
    L.cyl(name + '_face', r * 0.86, 0.01, (x, y - 0.075, z), face_mat, rot=(math.pi / 2, 0, 0), verts=48)
    for k in range(11):
        a = math.radians(225 - k * 27)
        L.box(name + '_t%d' % k, (0.006, 0.004, r * 0.14), (x + math.cos(a) * r * 0.7, y - 0.082, z + math.sin(a) * r * 0.7), needle_mat, bevel=0, rot=(0, -(a - math.pi / 2), 0))
    a = math.radians(225) - angle * math.radians(270)
    L.box(name + '_n', (0.008, 0.004, r * 0.7), (x + math.cos(a) * r * 0.33, y - 0.086, z + math.sin(a) * r * 0.33), needle_mat, bevel=0, rot=(0, -(a - math.pi / 2), 0))


def dispatch(cam='hero'):
    """Diszpécserközpont: 1960-as évekbeli diszpécserterem mimikai táblája (kupac = izzók)."""
    L.reset()
    data = [4, 1, 3, 2, 16, 9, 10, 14, 8, 7]
    heap = heap_build(data)
    panel = L.mat_paint('panel', '#46524b', rust=-0.9, dirt=0.3, rough=0.5, scale=7, metallic=0.0, ao=True)
    cab = L.mat_paint('cabinet', '#5a645e', rust=-0.6, dirt=0.45, rough=0.5, scale=5, metallic=0.05)
    brass = L.mat_metal('brass', '#c9a05a', rough=0.25)
    chrome = L.mat_metal('chrome', '#d8d8d8', 0.12)
    glass = L.mat_thin_glass('bulbglass', '#fff8ee', rough=0.02)
    engr = L.mat_simple('engr', '#1e170c', rough=0.4)
    enamel = L.mat_simple('enamel', '#e9e1cb', rough=0.42, coat=0.2)
    face = L.mat_paper('gface', '#efe8d6', rough=0.6)
    black = L.mat_simple('blackp', '#2a2a2a', rough=0.45)
    bakel = L.mat_simple('bakelite', '#2b2622', rough=0.25, coat=0.7)
    wall = mat_blockwall('blockwall')
    lino = L.mat_concrete('lino', '#6d6a5f', scale=2, rough=0.35, stains=0.25)
    ceil = L.mat_concrete('ceiling', '#c9c4b8', scale=1.5, rough=0.9, stains=0.15)
    # room
    L.box('wall', (24, 0.3, 8), (0, 0.55, 3.0), wall, bevel=0)
    L.box('floor', (24, 16, 0.1), (0, -6, -0.6), lino, bevel=0)
    L.box('ceiling', (24, 16, 0.1), (0, -6, 6.55), ceil, bevel=0)
    for fy in (-1.6, -5.2):
        for fx in (-3.2, 3.2):
            L.box('fixture', (3.0, 0.42, 0.12), (fx, fy, 6.42), cab, bevel=0.02)
            L.box('tube', (2.8, 0.2, 0.02), (fx, fy, 6.355), L.mat_simple('tubeglow', '#f4f6ff', emission='#eef2ff', strength=8), bevel=0)
            L.area((fx, fy, 6.33), (fx, fy, 0), 2.8, 170, '#e9efff', size_y=0.25)
    # panel in its cabinet
    L.box('cab_back', (9.6, 0.4, 5.8), (0, 0.3, 2.9), cab, bevel=0.04)
    L.box('board', (9.0, 0.12, 5.2), (0, 0.06, 2.9), panel, bevel=0.02)
    L.box('frame_t', (9.2, 0.2, 0.12), (0, 0.0, 5.55), brass, bevel=0.02)
    L.box('frame_b', (9.2, 0.2, 0.12), (0, 0.0, 0.25), brass, bevel=0.02)
    for sx in (-4.65, 4.65):
        L.box('frame_s', (0.1, 0.2, 5.4), (sx, 0.0, 2.9), brass, bevel=0.015)
    for k in range(24):
        sx = -4.4 + (k % 12) * 0.8
        sz = 5.42 if k < 12 else 0.38
        L.cyl('screw%d' % k, 0.025, 0.01, (sx, -0.005, sz), chrome, rot=(math.pi / 2, 0, 0), verts=16)
    L.box('title', (2.6, 0.012, 0.22), (0, -0.002, 5.18), enamel, bevel=0.004)
    L.text('titletx', 'CW-2  ·  220 V  ·  1964', 0.11, (0, -0.0095, 5.18), font=L.FONT_INTER_B, mat=engr, extrude=0.0006)
    # side cabinets with gauges and switches (context, outside the action-safe area)
    for side in (-1, 1):
        cx = side * 7.0
        L.box('sidecab', (4.2, 0.7, 6.0), (cx, 0.15, 2.4), cab, bevel=0.04)
        for r_ in range(3):
            for c_ in range(3):
                gauge('g%d%d%d' % (side + 1, r_, c_), cx - 1.2 + c_ * 1.2, 4.6 - r_ * 1.05, -0.2, 0.36, brass, face, black, glass, angle=((r_ * 3 + c_ * 7 + side) % 9) / 9)
        for k in range(8):
            tx = cx - 1.5 + k * 0.43
            L.box('swplate%d%d' % (side + 1, k), (0.26, 0.02, 0.34), (tx, -0.205, 1.35), chrome, bevel=0.005)
            L.rod('toggle%d%d' % (side + 1, k), (tx, -0.22, 1.35), (tx, -0.38, 1.35 + (0.1 if (k + side) % 3 else -0.1)), 0.018, chrome, verts=10)
            L.sphere('lamp%d%d' % (side + 1, k), 0.045, (tx, -0.22, 1.72), L.mat_simple('ind%d%d' % (side + 1, k), '#ffb347' if k % 3 else '#69e06b', emission='#ffb347' if k % 3 else '#69e06b', strength=4 if (k + side) % 2 else 0.0), sub=2)
    pos = []
    for i in range(len(heap)):
        d = int(math.log2(i + 1))
        k = i + 1 - 2 ** d
        span = 8.0 / (2 ** d)
        x = -4.0 + span * (k + 0.5)
        z = 4.75 - d * 1.05
        pos.append((x, z))
    for i in range(len(heap)):
        for c in (2 * i + 1, 2 * i + 2):
            if c < len(heap):
                L.rod('wire', (pos[i][0], -0.03, pos[i][1]), (pos[c][0], -0.03, pos[c][1]), 0.022, brass, verts=12)
    for i, v in enumerate(heap):
        x, z = pos[i]
        warm = 0.25 + 0.75 * v / 16
        col = '#%02x%02x%02x' % (255, int(150 + 80 * warm), int(60 + 60 * (1 - warm)))
        L.cyl('socket%d' % i, 0.3, 0.12, (x, -0.06, z), brass, rot=(math.pi / 2, 0, 0), verts=48, bevel=0.01)
        L.sphere('bulb%d' % i, 0.24, (x, -0.24, z), glass, sub=4)
        L.sphere('fil%d' % i, 0.06, (x, -0.24, z), L.mat_simple('fil%d' % i, col, emission=col, strength=1.0 + 5 * v / 16), sub=3)
        L.point((x, -0.4, z), 1.0 + 4 * v / 16, col, 0.1)
        L.box('tagrim%d' % i, (0.56, 0.012, 0.29), (x, -0.075, z - 0.44), brass, bevel=0.006)
        L.box('tag%d' % i, (0.5, 0.012, 0.23), (x, -0.083, z - 0.44), enamel, bevel=0.004)
        L.text('tv%d' % i, str(v), 0.2, (x, -0.0905, z - 0.44), font=L.FONT_INTER_B, mat=engr, extrude=0.0006)
    for i, v in enumerate(heap):
        x = -3.6 + i * 0.8
        L.box('cellrim%d' % i, (0.74, 0.03, 0.6), (x, -0.015, 0.6), brass, bevel=0.01)
        L.box('cell%d' % i, (0.66, 0.03, 0.42), (x, -0.03, 0.64), enamel, bevel=0.008)
        L.text('cv%d' % i, str(v), 0.28, (x, -0.0465, 0.64), font=L.FONT_INTER_B, mat=engr, extrude=0.001)
        L.text('ci%d' % i, str(i + 1), 0.1, (x, -0.032, 0.37), font=L.FONT_INTER_SB, mat=L.mat_simple('ciw', '#f0e6cc', rough=0.5), extrude=0.0006)
    # dispatcher console in the foreground (out of focus)
    desk = L.mat_wood('desk', '#5b3b24', '#2e1d10', rough=0.35, scale=2.5, weather=0)
    L.box('console', (11, 1.2, 0.9), (0, -3.4, -0.15), cab, bevel=0.03)
    L.box('consoletop', (11.2, 1.4, 0.06), (0, -3.4, 0.33), desk, bevel=0.01)
    L.cyl('phone_base', 0.22, 0.12, (-3.2, -3.3, 0.42), bakel, verts=40, r2=0.18)
    L.cyl('dial', 0.13, 0.02, (-3.2, -3.38, 0.49), chrome, rot=(math.radians(-30), 0, 0), verts=40)
    L.box('handset', (0.5, 0.11, 0.08), (-3.2, -3.2, 0.56), bakel, bevel=0.03)
    L.box('logbook', (0.6, 0.42, 0.04), (2.8, -3.3, 0.38), L.mat_paper('lb', '#e8dcc0'), bevel=0.004, rot=(0, 0, math.radians(-6)))
    L.cyl('mug', 0.07, 0.16, (3.6, -3.1, 0.44), L.mat_simple('mug', '#d9d2c4', rough=0.3, coat=0.4), verts=32)
    L.world_color('#0b0d12', 0.25)
    L.area((0, -4, 0.5), (0, 0, 0.8), 4, 120, '#ffe6c8')
    if cam == 'hero':
        L.camera((0.0, -15.5, 2.6), (0.0, 0, 2.75), lens=35, fstop=5.6, focus=(0, -0.2, 2.8))
    return heap


# ------------------------------------------------------------------ 4. warehouse (doubly linked list with sentinel)

def warehouse(cam='hero'):
    L.reset()
    keys = [9, 16, 4, 1]
    conc = L.mat_paint('floor', '#8a877f', rust=0.0, dirt=0.25, rough=0.6, scale=9, metallic=0.0, ao=False)
    paint = L.mat_simple('lineyel', '#d9a91e', rough=0.6)
    crate = L.mat_wood('crate', '#b08a5a', '#6a4d2c', rough=0.75, scale=3, weather=0.1)
    pallet = L.mat_wood('pallet', '#9a7a52', '#5a4128', rough=0.85, scale=2, weather=0.3)
    rack = L.mat_paint('rack', '#2e5f9e', rust=0.03, scale=8)
    beam = L.mat_paint('beam', '#e0741f', rust=0.03, scale=8)
    steel = L.mat_metal('hook', '#9aa0a4', 0.35)
    redc = L.mat_simple('next', '#c8322a', rough=0.45, coat=0.3)
    bluec = L.mat_simple('prev', '#2a6fc8', rough=0.45, coat=0.3)
    label = L.mat_paper('label', '#f4f1e8')
    ink = L.mat_simple('ink', '#111111', rough=0.5)
    L.box('floor', (40, 30, 0.1), (0, 5, -0.05), conc, bevel=0)
    for k in range(9):
        L.box('rackpost', (0.1, 0.1, 6), (-12 + k * 3, 6, 3), rack, bevel=0.01)
        L.box('rackpost', (0.1, 0.1, 6), (-12 + k * 3, 7.2, 3), rack, bevel=0.01)
    for z in (1.6, 3.2, 4.8):
        L.box('beam', (24, 0.1, 0.16), (0, 5.95, z), beam, bevel=0.01)
        L.box('beam', (24, 0.1, 0.16), (0, 7.25, z), beam, bevel=0.01)
        for k in range(8):
            L.box('stock', (2.4, 1.0, 1.1), (-10.5 + k * 3, 6.6, z + 0.63), L.mat_paint('wrap%d' % ((k + int(z)) % 3), ['#cbbfa6', '#9db0b8', '#c7b88f'][(k + int(z)) % 3], rust=0, dirt=0.3, rough=0.3, scale=3, corrugate=0.1, rib=0.05, axis='Z', metallic=0), bevel=0.06)
    slots = [-5.4, -2.7, 0.0, 2.7, 5.4]
    for i, x in enumerate(slots):
        for sx in (-1.1, 1.1):
            L.box('mark', (0.06, 2.0, 0.004), (x + sx, 0, 0.003), paint, bevel=0)
        L.text('addr%d' % i, ['NIL', '0x1A', '0x2C', '0x07', '0x3F'][i], 0.22, (x, -1.25, 0.006), rot=(0, 0, 0), font=L.FONT_INTER_B, mat=paint, extrude=0.0005)
        L.box('pallet%d' % i, (1.5, 1.2, 0.14), (x, 0, 0.09), pallet, bevel=0.01)
        if i == 0:
            stripe = L.mat_paint('sentinel', '#1b1b1b', rust=0, scale=8)
            L.box('crate%d' % i, (1.3, 1.1, 1.0), (x, 0, 0.67), stripe, bevel=0.03)
            L.box('band', (1.32, 1.12, 0.12), (x, 0, 0.95), paint, bevel=0.01)
            L.text('lab%d' % i, 'L.nil', 0.18, (x, -0.556, 0.55), font=L.FONT_INTER_B, mat=L.mat_simple('wht', '#eeeeee', rough=0.5), extrude=0.001)
        else:
            L.box('crate%d' % i, (1.3, 1.1, 1.0), (x, 0, 0.67), crate, bevel=0.03)
            for zz in (0.25, 1.1):
                L.box('slat', (1.32, 1.12, 0.09), (x, 0, zz), crate, bevel=0.01)
            L.box('lab%d' % i, (0.6, 0.01, 0.42), (x, -0.556, 0.68), label, bevel=0.004)
            L.text('k%d' % i, str(keys[i - 1]), 0.24, (x, -0.563, 0.72), font=L.FONT_INTER_B, mat=ink, extrude=0.001)
            L.text('kk%d' % i, 'key', 0.07, (x, -0.563, 0.55), font=L.FONT_INTER_SB, mat=ink, extrude=0.0005)
        L.torus('hookN%d' % i, 0.08, 0.015, (x + 0.6, -0.4, 1.0), steel, rot=(math.pi / 2, 0, 0))
        L.torus('hookP%d' % i, 0.08, 0.015, (x - 0.6, -0.4, 0.82), steel, rot=(math.pi / 2, 0, 0))
    for i in range(5):
        a = slots[i]
        b = slots[(i + 1) % 5]
        if i < 4:
            L.rod('nextc', (a + 0.68, -0.4, 1.0), (b - 0.68, -0.4, 1.0), 0.03, redc)
            L.rod('prevc', (b - 0.6, -0.4, 0.82), (a + 0.6, -0.4, 0.82), 0.03, bluec)
    L.rod('wrapN1', (slots[4] + 0.68, -0.4, 1.0), (slots[4] + 1.2, -1.6, 0.02), 0.03, redc)
    L.rod('wrapN2', (slots[4] + 1.2, -1.6, 0.02), (slots[0] - 1.2, -1.6, 0.02), 0.03, redc)
    L.rod('wrapN3', (slots[0] - 1.2, -1.6, 0.02), (slots[0] - 0.68, -0.4, 1.0), 0.03, redc)
    L.rod('wrapP1', (slots[0] - 0.6, -0.4, 0.82), (slots[0] - 1.0, -1.85, 0.02), 0.03, bluec)
    L.rod('wrapP2', (slots[0] - 1.0, -1.85, 0.02), (slots[4] + 1.0, -1.85, 0.02), 0.03, bluec)
    L.rod('wrapP3', (slots[4] + 1.0, -1.85, 0.02), (slots[4] + 0.6, -0.4, 0.82), 0.03, bluec)
    for k in range(5):
        L.box('hb', (0.8, 0.4, 0.1), (-8 + k * 4, 2, 8.5), L.mat_simple('hbm', '#333333', rough=0.5), bevel=0.02)
        L.box('hbg', (0.7, 0.3, 0.01), (-8 + k * 4, 2, 8.44), L.mat_simple('hbl', '#ffffff', emission='#fff3dd', strength=20), bevel=0)
    L.world_color('#30343a', 0.5)
    L.area((-6, -6, 7), (0, 0, 0.8), 5, 900, '#ffffff')
    L.area((7, -3, 4), (0, 0, 0.8), 3, 220, '#ffe3c0')
    if cam == 'hero':
        L.camera((0.0, -12.8, 5.6), (0.0, 0.6, 0.5), lens=32, fstop=8, focus=(0, -0.4, 0.8))


# ------------------------------------------------------------------ 5. archive (B-tree, t = 3, CLRS-style root G M P X)

def mat_plaster(name, hexcolor='#b8ab95'):
    m, nt, bsdf = L._nodes(name)
    nz, tc = L._noise(nt, 2.0, 10, 0.62)
    nz2, _ = L._noise(nt, 120, 8, 0.65)
    r = L._ramp(nt, nz.outputs['Fac'], 0.3, 0.75, L.srgb('#9c8f79'), L.srgb(hexcolor))
    col = L._mix(nt, 0.25, r.outputs[0], nz2.outputs['Color'], 'OVERLAY')
    nt.links.new(col, bsdf.inputs['Base Color'])
    bsdf.inputs['Roughness'].default_value = 0.88
    h = L._mix(nt, 0.6, nz.outputs['Fac'], nz2.outputs['Fac'], 'ADD')
    nt.links.new(L._bump(nt, h, 0.3, 0.02), bsdf.inputs['Normal'])
    return m


def mat_boxboard(name, hexcolor):
    m, nt, bsdf = L._nodes(name)
    nz, tc = L._noise(nt, 40, 6, 0.6)
    c = L.srgb(hexcolor)
    r = L._ramp(nt, nz.outputs['Fac'], 0.3, 0.75, (c[0] * 0.75, c[1] * 0.75, c[2] * 0.75, 1), c)
    nt.links.new(r.outputs[0], bsdf.inputs['Base Color'])
    bsdf.inputs['Roughness'].default_value = 0.82
    nt.links.new(L._bump(nt, nz.outputs['Fac'], 0.15, 0.003), bsdf.inputs['Normal'])
    return m


def archive(cam='hero'):
    """Archívum: alagsori levéltár (B-fa = polcok, kulcsok = dobozok)."""
    L.reset()
    root = ['G', 'M', 'P', 'X']
    kids = [['A', 'C', 'D', 'E'], ['J', 'K'], ['N', 'O'], ['R', 'S', 'T', 'U', 'V'], ['Y', 'Z']]
    oak = L.mat_wood('oak', '#8f6a42', '#4c331c', rough=0.45, scale=2.5, weather=0.15)
    panelwood = L.mat_wood('wainscot', '#6e4e30', '#3a2614', rough=0.4, scale=1.6, weather=0.1)
    brass = L.mat_metal('brass', '#c29a55', rough=0.25)
    floor = L.mat_wood('parquet', '#6a4b2e', '#2e1e10', rough=0.28, scale=1.2)
    wall = mat_plaster('plaster', '#b3a58c')
    ceil = mat_plaster('ceiling', '#cfc6b4')
    ink = L.mat_simple('ink', '#1a1a1a', rough=0.5)
    shade = L.mat_simple('shade', '#2a4a2a', rough=0.3, coat=0.5)
    cord = L.mat_simple('cord', '#2b2723', rough=0.6)
    boxcols = ['#7a8a6a', '#8a6f55', '#6d7a86', '#9a8a6a', '#7f6a7a']
    random.seed(5)
    # room shell
    L.box('wall', (22, 0.2, 7), (0, 1.0, 3.0), wall, bevel=0)
    L.box('wainscot', (22, 0.06, 1.05), (0, 0.88, -0.02), panelwood, bevel=0.005)
    L.box('chairrail', (22, 0.1, 0.07), (0, 0.85, 0.53), oak, bevel=0.01)
    for k in range(28):
        L.box('wpanel%d' % k, (0.7, 0.02, 0.75), (-10.5 + k * 0.78, 0.845, -0.02), panelwood, bevel=0.01)
    L.box('floor', (22, 12, 0.1), (0, -4, -0.55), floor, bevel=0)
    L.box('ceiling', (22, 12, 0.1), (0, -4, 5.6), ceil, bevel=0)
    L.box('beam', (22, 0.35, 0.3), (0, -2.0, 5.45), oak, bevel=0.02)
    # conduit along the wall
    L.rod('conduit', (-11, 0.86, 4.9), (11, 0.86, 4.9), 0.03, L.mat_metal('conduit', '#8d8a84', rough=0.4, rust=0.2))

    def shelf(x, z, keys, w_unit=0.37):
        n = len(keys)
        w = max(2, n) * w_unit + 0.3
        L.box('board', (w, 0.55, 0.05), (x, 0.55, z), oak, bevel=0.008)
        L.box('back', (w, 0.03, 0.62), (x, 0.82, z + 0.33), oak, bevel=0.004)
        L.box('top', (w, 0.55, 0.04), (x, 0.55, z + 0.66), oak, bevel=0.008)
        for sx in (-w / 2, w / 2):
            L.box('side', (0.05, 0.55, 0.7), (x + sx, 0.55, z + 0.33), oak, bevel=0.006)
            L.box('bracket', (0.04, 0.4, 0.3), (x + sx * 0.8, 0.62, z - 0.17), brass, bevel=0.004)
        for i, k in enumerate(keys):
            bx = x - (n - 1) * w_unit / 2 + i * w_unit + random.uniform(-0.01, 0.01)
            ob = L.box('box_' + k, (w_unit - 0.05, 0.42, 0.48), (bx, 0.5 + random.uniform(-0.02, 0.02), z + 0.27), mat_boxboard('bx%s' % k, boxcols[ord(k) % 5]), bevel=0.012)
            ob.rotation_euler = (0, 0, math.radians(random.uniform(-1.2, 1.2)))
            L.box('lblh_' + k, (0.24, 0.006, 0.2), (bx, 0.287, z + 0.34), brass, bevel=0.002)
            L.box('lbl_' + k, (0.2, 0.004, 0.16), (bx, 0.282, z + 0.34), L.mat_paper('lbl', '#f2ecdc'), bevel=0.002)
            L.text('t_' + k, k, 0.11, (bx, 0.279, z + 0.34), font=L.FONT_INTER_B, mat=ink, extrude=0.0005)
            L.cyl('pull_' + k, 0.025, 0.02, (bx, 0.29, z + 0.13), brass, rot=(math.pi / 2, 0, 0), verts=20)
        L.box('plate', (0.5, 0.01, 0.06), (x, 0.27, z - 0.005), brass, bevel=0.003)
        return w
    shelf(0, 2.9, root)
    xs = [-4.2, -1.95, -0.1, 2.05, 4.45]
    for x, keys in zip(xs, kids):
        shelf(x, 0.9, keys)
    for x in xs:
        L.rod('cord', (x * 0.25, 0.3, 2.88), (x, 0.3, 1.58), 0.012, brass, verts=8)
        L.cyl('eye_t', 0.03, 0.02, (x * 0.25, 0.29, 2.88), brass, rot=(math.pi / 2, 0, 0), verts=16)
        L.cyl('eye_b', 0.03, 0.02, (x, 0.29, 1.58), brass, rot=(math.pi / 2, 0, 0), verts=16)
    # card catalogue cabinets at both sides
    for side in (-1, 1):
        cx = side * 8.2
        L.box('catalog', (2.6, 0.8, 2.6), (cx, 0.45, 0.75), oak, bevel=0.02)
        for r_ in range(6):
            for c_ in range(5):
                dx, dz = cx - 1.0 + c_ * 0.5, 1.8 - r_ * 0.38
                L.box('drawer', (0.44, 0.02, 0.32), (cx - 1.0 + c_ * 0.5, 0.04, 1.8 - r_ * 0.38), oak, bevel=0.006)
                L.box('dlbl', (0.12, 0.004, 0.06), (dx, 0.027, dz + 0.06), brass, bevel=0.001)
                L.cyl('dpull', 0.018, 0.02, (dx, 0.02, dz - 0.06), brass, rot=(math.pi / 2, 0, 0), verts=12)
        L.box('catalog_top', (2.7, 0.85, 0.06), (cx, 0.45, 2.08), oak, bevel=0.01)
    # rolling ladder
    L.rod('ladder_rail', (-11, 0.65, 4.3), (11, 0.65, 4.3), 0.025, brass)
    for lx in (-6.25, -5.75):
        L.rod('ladder_side', (lx, 0.62, 4.3), (lx, -0.4, -0.5), 0.03, oak)
    for k in range(9):
        t = (k + 0.5) / 9
        L.rod('rung', (-6.25, 0.62 - 1.02 * t, 4.3 - 4.8 * t), (-5.75, 0.62 - 1.02 * t, 4.3 - 4.8 * t), 0.018, oak)
    # pendant lamps with cords
    for k in range(3):
        lx = -3 + k * 3
        L.rod('lampcord', (lx, -0.6, 5.55), (lx, -0.6, 4.72), 0.008, cord, verts=8)
        L.cyl('lampshade', 0.28, 0.2, (lx, -0.6, 4.6), shade, verts=32, r2=0.08)
        L.sphere('lampbulb', 0.06, (lx, -0.6, 4.5), L.mat_simple('bulbw', '#fff1d8', emission='#ffd9a0', strength=12), sub=2)
        L.point((lx, -0.6, 4.45), 70, '#ffc884', 0.05)
    # reading table in the foreground (out of focus)
    L.box('table', (3.4, 1.2, 0.06), (-2.6, -3.8, 0.3), oak, bevel=0.01)
    for tx in (-4.1, -1.1):
        for ty in (-4.3, -3.3):
            L.box('leg', (0.07, 0.07, 0.85), (tx, ty, -0.12), oak, bevel=0.005)
    L.box('openbox', (0.5, 0.36, 0.3), (-2.9, -3.7, 0.48), L.mat_paper('ob', '#8a6f55'), bevel=0.01, rot=(0, 0, math.radians(14)))
    L.box('papers', (0.42, 0.3, 0.012), (-2.2, -3.9, 0.34), L.mat_paper('pp', '#eee6d2'), bevel=0.002, rot=(0, 0, math.radians(-8)))
    # window light from the left (out of frame), cool daylight raking the wall
    L.area((-12, -3.5, 3.6), (0, 0.8, 2.0), 3.5, 1500, '#dfe8ff', size_y=2.0)
    L.world_color('#14110e', 0.3)
    L.area((0, -6, 2.5), (0, 0.5, 2), 6, 60, '#ffe7c7')
    if cam == 'hero':
        L.camera((0.6, -12.8, 2.2), (0.0, 0.5, 2.05), lens=32, fstop=5.6, focus=(0, 0.3, 1.9))


# ------------------------------------------------------------------ 6. drafting office (DP table, top-down)

def drafting(cam='hero'):
    L.reset()
    desk = L.mat_wood('desk', '#6e4a2c', '#2f1d10', rough=0.35, scale=2, weather=0)
    blue = L.mat_paper('blueprint', '#1f4f8c', rough=0.75, fibers=0.08)
    nt = blue.node_tree
    bsdf = [x for x in nt.nodes if x.type == 'BSDF_PRINCIPLED'][0]
    tc = nt.nodes.new('ShaderNodeTexCoord')
    br = nt.nodes.new('ShaderNodeTexBrick')
    br.inputs['Scale'].default_value = 3
    br.inputs['Mortar Size'].default_value = 0.006
    br.offset = 0
    br.squash = 1
    br.inputs['Brick Width'].default_value = 0.1
    br.inputs['Row Height'].default_value = 0.1
    br.inputs['Color1'].default_value = L.srgb('#143a6e')
    br.inputs['Color2'].default_value = L.srgb('#133769')
    br.inputs['Mortar'].default_value = L.srgb('#3f6ea8')
    nt.links.new(tc.outputs['Object'], br.inputs['Vector'])
    nt.links.new(br.outputs['Color'], bsdf.inputs['Base Color'])
    L.box('desk', (3.4, 2.2, 0.06), (0, 0, -0.03), desk, bevel=0.01)
    L.box('sheet', (1.9, 1.25, 0.002), (-0.15, 0.0, 0.002), blue, bevel=0)
    L.box('ruler', (1.6, 0.06, 0.01), (-0.15, -0.72, 0.008), L.mat_simple('ruler', '#e8e2d0', rough=0.3, coat=0.3), bevel=0.003, rot=(0, 0, math.radians(2)))
    for k in range(32):
        L.box('tick%d' % k, (0.003, 0.02 if k % 5 else 0.035, 0.001), (-0.9 + k * 0.05, -0.7, 0.0135), L.mat_simple('tk', '#222222'), bevel=0)
    L.cyl('pencil', 0.006, 0.2, (1.1, -0.35, 0.008), L.mat_simple('pencil', '#d9b11e', rough=0.35, coat=0.4), rot=(0, math.pi / 2, math.radians(25)), verts=6)
    L.cyl('pencil_tip', 0.006, 0.03, (1.0, -0.4, 0.008), L.mat_wood('tip', '#d8b884', '#a8854f'), rot=(0, math.pi / 2, math.radians(25)), verts=6, r2=0.001)
    L.cyl('mug', 0.06, 0.11, (1.25, 0.5, 0.055), L.mat_simple('ceramic', '#e9e6df', rough=0.15, coat=0.5), verts=48)
    L.cyl('coffee', 0.054, 0.005, (1.25, 0.5, 0.1), L.mat_simple('coffee', '#2b1708', rough=0.05), verts=48)
    L.box('eraser', (0.06, 0.025, 0.012), (1.0, 0.1, 0.006), L.mat_simple('eraser', '#e47b8a', rough=0.8), bevel=0.003, rot=(0, 0, math.radians(-20)))
    L.cyl('compass_pivot', 0.01, 0.05, (0.95, -0.1, 0.03), L.mat_metal('steel', '#c7c7c7', 0.2), verts=16)
    L.rod('compass_leg1', (0.95, -0.1, 0.05), (0.85, -0.16, 0.002), 0.004, L.mat_metal('steel2', '#c7c7c7', 0.2))
    L.rod('compass_leg2', (0.95, -0.1, 0.05), (1.06, -0.18, 0.002), 0.004, L.mat_metal('steel3', '#c7c7c7', 0.2))
    p = [30, 35, 15, 5, 10, 20, 25]
    nm = len(p) - 1
    m = [[0] * (nm + 1) for _ in range(nm + 1)]
    sp = [[0] * (nm + 1) for _ in range(nm + 1)]
    for ln in range(2, nm + 1):
        for i in range(1, nm - ln + 2):
            j = i + ln - 1
            m[i][j] = 10 ** 12
            for k in range(i, j):
                q = m[i][k] + m[k + 1][j] + p[i - 1] * p[k] * p[j]
                if q < m[i][j]:
                    m[i][j] = q
                    sp[i][j] = k
    assert m[1][nm] == 15125
    chalk = L.mat_simple('chalk', '#e9f1ff', rough=0.85)
    dim = L.mat_simple('chalkdim', '#9fbbe0', rough=0.85)
    hi = L.mat_simple('marker', '#ff9b3d', rough=0.6)
    z = 0.0036
    cs = 0.15
    gx0, gy0 = -1.02, 0.36
    L.text('mt', 'm[i, j]', 0.045, (gx0, gy0 + 0.13, z), rot=(0, 0, 0), font=L.FONT_INTER_B, mat=chalk, extrude=0.0002, align='LEFT')
    for j in range(1, nm + 1):
        L.text('mj%d' % j, 'j=%d' % j, 0.03, (gx0 + (j - 0.5) * cs, gy0 + 0.045, z), rot=(0, 0, 0), font=L.FONT_INTER_SB, mat=dim, extrude=0.0002)
    for i in range(1, nm + 1):
        L.text('mi%d' % i, 'i=%d' % i, 0.03, (gx0 - 0.06, gy0 - (i - 0.5) * cs, z), rot=(0, 0, 0), font=L.FONT_INTER_SB, mat=dim, extrude=0.0002)
        for j in range(i, nm + 1):
            cx, cy = gx0 + (j - 0.5) * cs, gy0 - (i - 0.5) * cs
            for (dx, dy, w, h) in ((0, cs / 2, cs, 0.003), (0, -cs / 2, cs, 0.003), (-cs / 2, 0, 0.003, cs), (cs / 2, 0, 0.003, cs)):
                L.box('ml', (w, h, 0.0005), (cx + dx, cy + dy, 0.0033), dim, bevel=0)
            L.text('mv%d%d' % (i, j), str(m[i][j]), 0.036, (cx, cy, z), rot=(0, 0, 0), font=L.FONT_INTER_SB, mat=chalk, extrude=0.0002)
    ring = L.torus('mring', 0.072, 0.004, (gx0 + (nm - 0.5) * cs, gy0 - 0.5 * cs, 0.0038), hi)
    ring.scale = (1.0, 0.62, 0.15)
    sx0, sy0, ss = 0.12, 0.36, 0.115
    L.text('st', 's[i, j]', 0.045, (sx0, sy0 + 0.13, z), rot=(0, 0, 0), font=L.FONT_INTER_B, mat=chalk, extrude=0.0002, align='LEFT')
    for i in range(1, nm):
        for j in range(i + 1, nm + 1):
            cx, cy = sx0 + (j - 1.5) * ss, sy0 - (i - 0.5) * ss
            for (dx, dy, w, h) in ((0, ss / 2, ss, 0.003), (0, -ss / 2, ss, 0.003), (-ss / 2, 0, 0.003, ss), (ss / 2, 0, 0.003, ss)):
                L.box('sl', (w, h, 0.0005), (cx + dx, cy + dy, 0.0033), dim, bevel=0)
            L.text('sv%d%d' % (i, j), str(sp[i][j]), 0.04, (cx, cy, z), rot=(0, 0, 0), font=L.FONT_INTER_SB, mat=chalk, extrude=0.0002)
    L.text('pv', 'p = (30, 35, 15, 5, 10, 20, 25)', 0.042, (sx0, -0.24, z), rot=(0, 0, 0), font=L.FONT_INTER_SB, mat=chalk, extrude=0.0002, align='LEFT')
    L.text('par', '((A1 (A2 A3)) ((A4 A5) A6))', 0.05, (sx0, -0.33, z), rot=(0, 0, 0), font=L.FONT_INTER_B, mat=hi, extrude=0.0002, align='LEFT')
    L.text('res', 'm[1,6] = 15125', 0.05, (sx0, -0.42, z), rot=(0, 0, 0), font=L.FONT_INTER_B, mat=chalk, extrude=0.0002, align='LEFT')
    L.box('titleblk', (0.42, 0.1, 0.0005), (0.57, -0.56, 0.0033), dim, bevel=0)
    L.text('tb1', 'CW-7 / T34', 0.026, (0.57, -0.54, z), rot=(0, 0, 0), font=L.FONT_INTER_B, mat=L.mat_simple('tbk', '#163c70'), extrude=0.0002)
    L.text('tb2', 'n = 6  ·  1 : 1', 0.025, (0.57, -0.585, z), rot=(0, 0, 0), font=L.FONT_INTER_SB, mat=L.mat_simple('tbk2', '#163c70'), extrude=0.0002)
    L.world_color('#16120e', 0.4)
    L.area((-1.5, 0.8, 2.2), (0, 0, 0), 1.2, 90, '#ffe2bd')
    L.area((1.5, -1.0, 2.5), (0, 0, 0), 2.0, 40, '#dde6ff')
    if cam == 'hero':
        L.camera((0.0, 0.0, 3.2), (0.0, 0.0001, 0.0), lens=50, ortho=2.9)


# ------------------------------------------------------------------ 7. signal tower (pattern matching)

def tower(cam='hero'):
    L.reset()
    T = 'abababacaba'
    P = 'ababaca'
    shift = 2
    paper = L.mat_paper('tape', '#e2d3b2')
    ink = L.mat_simple('ink', '#1b1b1b', rough=0.5)
    brass = L.mat_metal('brass', '#c69b52', rough=0.25)
    dark = L.mat_paint('panel', '#1d2226', rust=0, dirt=0.3, scale=6, metallic=0.4)
    cw = 0.34
    n = len(T)
    x0 = -(n - 1) * cw / 2
    L.box('desk', (8, 3, 0.1), (0, 0.5, -0.05), L.mat_wood('desk', '#4e3420', '#1e120a', 0.4, 2, 0), bevel=0.01)
    L.box('tape', (n * cw + 1.4, 0.42, 0.004), (0, 0, 0.12), paper, bevel=0.001)
    for i, ch in enumerate(T):
        x = x0 + i * cw
        L.text('t%d' % i, ch, 0.2, (x, -0.02, 0.123), rot=(0, 0, 0), font=L.FONT_MONO, mat=ink, extrude=0.0003)
        L.text('ti%d' % i, str(i + 1), 0.05, (x, -0.17, 0.123), rot=(0, 0, 0), font=L.FONT_INTER_SB, mat=L.mat_simple('gr', '#6a604f'), extrude=0.0002)
        L.cyl('hole%d' % i, 0.018, 0.006, (x, 0.16, 0.121), L.mat_simple('hole', '#0a0a0a'), verts=16)
    for sx in (-(n * cw + 1.4) / 2 - 0.15, (n * cw + 1.4) / 2 + 0.15):
        L.cyl('roller', 0.16, 0.6, (sx, 0, 0.16), brass, rot=(math.pi / 2, 0, 0), verts=48)
        L.cyl('axle', 0.04, 0.8, (sx, 0, 0.16), L.mat_metal('st', '#888888', 0.3), rot=(math.pi / 2, 0, 0), verts=16)
    px0 = x0 + shift * cw
    pw = len(P) * cw
    pc = px0 + (len(P) - 1) * cw / 2
    ptape = L.mat_paper('ptape', '#e9a86a')
    L.box('ptape', (pw + 0.1, 0.3, 0.004), (pc, 0.42, 0.125), ptape, bevel=0.001)
    for i, ch in enumerate(P):
        x = px0 + i * cw
        L.text('p%d' % i, ch, 0.17, (x, 0.41, 0.128), rot=(0, 0, 0), font=L.FONT_MONO, mat=ink, extrude=0.0003)
        L.cyl('lamp%d' % i, 0.035, 0.03, (x, 0.235, 0.135), L.mat_simple('lampok', '#46d17a', emission='#46d17a', strength=9), verts=24)
        L.torus('lampring%d' % i, 0.04, 0.008, (x, 0.235, 0.15), brass)
    for sy in (0.25, 0.6):
        L.box('car_rail', (pw + 0.3, 0.035, 0.05), (pc, sy, 0.15), brass, bevel=0.008)
    for sx in (-pw / 2 - 0.15, pw / 2 + 0.15):
        L.box('car_side', (0.05, 0.4, 0.07), (pc + sx, 0.42, 0.16), brass, bevel=0.01)
        L.cyl('car_wheel', 0.05, 0.03, (pc + sx, 0.62, 0.16), brass, rot=(math.pi / 2, 0, 0), verts=24)
    L.box('track_guide', (n * cw + 1.6, 0.04, 0.03), (0, 0.66, 0.12), L.mat_metal('guide', '#7c7f82', 0.3), bevel=0.005)
    L.text('shiftlbl', 's = %d' % shift, 0.09, (pc - pw / 2 - 0.05, 0.72, 0.125), rot=(0, 0, 0), font=L.FONT_INTER_B, mat=ink, extrude=0.0003, align='LEFT')
    for k in range(6):
        L.cyl('gauge%d' % k, 0.22, 0.05, (-2.6 + k * 1.05, 2.2, 0.95), brass, rot=(math.pi / 2 - 0.3, 0, 0), verts=48)
        L.cyl('face%d' % k, 0.19, 0.01, (-2.6 + k * 1.05, 2.17, 0.96), L.mat_simple('face', '#efe6cf', emission='#ffe6b0', strength=0.08), rot=(math.pi / 2 - 0.3, 0, 0), verts=48)
        piv = bpy.data.objects.new('gpiv%d' % k, None)
        bpy.context.scene.collection.objects.link(piv)
        piv.location = (-2.6 + k * 1.05, 2.17, 0.96)
        piv.rotation_euler = (math.pi / 2 - 0.3, 0, 0)
        tick = L.mat_simple('tick', '#222222', rough=0.5)
        for t in range(13):
            a = math.radians(225 - t * 22.5)
            ln = 0.035 if t % 3 == 0 else 0.018
            tb = L.box('tick%d_%d' % (k, t), (0.006, ln, 0.002), (0.16 * math.cos(a) - ln / 2 * math.cos(a) * 0, 0.0, 0.0), tick)
            tb.parent = piv
            tb.location = ((0.165 - ln / 2) * math.cos(a), (0.165 - ln / 2) * math.sin(a), 0.006)
            tb.rotation_euler = (0, 0, a - math.pi / 2)
        na = math.radians(200 - k * 37)
        nd = L.box('needle%d' % k, (0.008, 0.13, 0.003), (0, 0, 0), L.mat_simple('needle', '#c0281e', rough=0.35))
        nd.parent = piv
        nd.location = (0.055 * math.cos(na), 0.055 * math.sin(na), 0.01)
        nd.rotation_euler = (0, 0, na - math.pi / 2)
        cap = L.cyl('cap%d' % k, 0.018, 0.012, (0, 0, 0), brass, verts=24)
        cap.parent = piv
        cap.location = (0, 0, 0.012)
        lb = L.text('glbl%d' % k, ['q', 'pi[q]', 'i', 'n', 'm', 'shift'][k], 0.035, (0, 0, 0), rot=(0, 0, 0), font=L.FONT_INTER_B, mat=tick, extrude=0.0003)
        lb.parent = piv
        lb.location = (0, -0.09, 0.008)
    L.box('panel', (7, 0.3, 1.6), (0, 2.4, 0.8), dark, bevel=0.03)
    for k in range(10):
        L.sphere('valve%d' % k, 0.07, (-3 + k * 0.66, 2.22, 1.45), L.mat_simple('vl%d' % k, '#ff9a40', emission='#ff8a30', strength=8), sub=2)
    L.world_color('#0e1014', 0.3)
    L.area((-2, -3, 3), (0, 0, 0.1), 2.5, 220, '#ffe9c9')
    L.area((3, -2, 2), (0, 0, 0.1), 2, 80, '#c9dcff')
    L.area((0, 0.8, 3.2), (0, 2.3, 0.9), 2.5, 160, '#ffe2bd')
    if cam == 'hero':
        L.camera((0.0, -2.5, 2.55), (0.0, 0.95, 0.3), lens=30, fstop=8, focus=(0.0, 0.2, 0.12))


# ------------------------------------------------------------------ 8. vault (RSA)

def mat_formed_concrete(name, hexcolor='#8a857c'):
    """Board-formed concrete: plank bands, form-tie holes on a grid, pores and stains."""
    m, nt, bsdf = L._nodes(name)
    tc = nt.nodes.new('ShaderNodeTexCoord')
    wv = nt.nodes.new('ShaderNodeTexWave')
    wv.wave_type = 'BANDS'
    wv.bands_direction = 'Z'
    wv.inputs['Scale'].default_value = 1.6
    wv.inputs['Distortion'].default_value = 1.5
    wv.inputs['Detail'].default_value = 3
    nt.links.new(tc.outputs['Object'], wv.inputs['Vector'])
    vor = nt.nodes.new('ShaderNodeTexVoronoi')
    vor.inputs['Scale'].default_value = 140
    nt.links.new(tc.outputs['Object'], vor.inputs['Vector'])
    pores = L._ramp(nt, vor.outputs['Distance'], 0.0, 0.12, (0, 0, 0, 1), (1, 1, 1, 1))
    ties = nt.nodes.new('ShaderNodeTexVoronoi')
    ties.voronoi_dimensions = '2D'
    ties.inputs['Scale'].default_value = 0.9
    ties.inputs['Randomness'].default_value = 0.0
    mp = nt.nodes.new('ShaderNodeMapping')
    mp.inputs['Rotation'].default_value = (math.pi / 2, 0, 0)
    nt.links.new(tc.outputs['Object'], mp.inputs['Vector'])
    nt.links.new(mp.outputs[0], ties.inputs['Vector'])
    tie = L._ramp(nt, ties.outputs['Distance'], 0.03, 0.045, (0, 0, 0, 1), (1, 1, 1, 1))
    nz, _ = L._noise(nt, 1.2, 10, 0.65)
    nz2, _ = L._noise(nt, 30, 8, 0.6)
    nz3, _ = L._noise(nt, 220, 4, 0.7)
    base = L._ramp(nt, nz.outputs['Fac'], 0.3, 0.75, L.srgb('#6b665e'), L.srgb(hexcolor))
    col = L._mix(nt, 0.1, base.outputs[0], wv.outputs['Color'], 'OVERLAY')
    col = L._mix(nt, 0.3, col, nz2.outputs['Color'], 'OVERLAY')
    col = L._mix(nt, 0.35, col, nz3.outputs['Color'], 'OVERLAY')
    col = L._mix(nt, 0.6, col, pores.outputs[0], 'MULTIPLY')
    sw = nt.nodes.new('ShaderNodeTexWave')
    sw.wave_type = 'BANDS'
    sw.bands_direction = 'Z'
    sw.wave_profile = 'SAW'
    sw.inputs['Scale'].default_value = 1.6
    sw.inputs['Distortion'].default_value = 0.0
    nt.links.new(tc.outputs['Object'], sw.inputs['Vector'])
    groove = L._ramp(nt, sw.outputs['Fac'], 0.0, 0.025, (0, 0, 0, 1), (1, 1, 1, 1))
    col = L._mix(nt, 0.3, col, groove.outputs[0], 'MULTIPLY')
    col = L._mix(nt, 1.0, col, tie.outputs[0], 'MULTIPLY')
    nt.links.new(col, bsdf.inputs['Base Color'])
    bsdf.inputs['Roughness'].default_value = 0.85
    h = L._mix(nt, 0.25, pores.outputs[0], wv.outputs['Fac'], 'MULTIPLY')
    h = L._mix(nt, 1.0, h, tie.outputs[0], 'MULTIPLY')
    h = L._mix(nt, 0.3, h, nz2.outputs['Fac'], 'ADD')
    h = L._mix(nt, 0.5, h, nz3.outputs['Fac'], 'ADD')
    h = L._mix(nt, 1.0, h, groove.outputs[0], 'MULTIPLY')
    nt.links.new(L._bump(nt, h, 0.9, 0.015), bsdf.inputs['Normal'])
    return m


def vault(cam='hero'):
    L.reset()
    steel = L.mat_metal('steel', '#b3b7bb', rough=0.2, aniso=0.6, scale=14)
    dark = L.mat_metal('dsteel', '#5c6166', rough=0.35)
    brass = L.mat_metal('brass', '#c9a05a', rough=0.2)
    conc = mat_formed_concrete('wall', '#8a857c')
    engr = L.mat_simple('engr', '#1c1c1c', rough=0.4)
    L.box('wall', (14, 0.6, 8), (0, 0.5, 3.5), conc, bevel=0)
    L.box('floor', (14, 8, 0.1), (0, -3, -0.55), L.mat_concrete('fl', '#5a5650', 2, 0.6, 0.4), bevel=0)
    L.cyl('door_ring', 2.25, 0.3, (0, 0.1, 2.2), dark, rot=(math.pi / 2, 0, 0), verts=96, bevel=0.03)
    L.cyl('door', 2.0, 0.42, (0, -0.05, 2.2), steel, rot=(math.pi / 2, 0, 0), verts=96, bevel=0.04, seg=3)
    for k in range(16):
        a = k * math.pi / 8
        L.cyl('rivet%d' % k, 0.06, 0.06, (math.cos(a) * 1.82, -0.28, 2.2 + math.sin(a) * 1.82), dark, rot=(math.pi / 2, 0, 0), verts=20)
    L.cyl('dial', 0.42, 0.14, (0, -0.33, 2.55), dark, rot=(math.pi / 2, 0, 0), verts=96, bevel=0.01)
    L.cyl('dialface', 0.36, 0.02, (0, -0.41, 2.55), brass, rot=(math.pi / 2, 0, 0), verts=96)
    for k in range(10):
        a = math.pi / 2 - k * 2 * math.pi / 10
        L.text('dn%d' % k, str(k * 10), 0.06, (math.cos(a) * 0.29, -0.425, 2.55 + math.sin(a) * 0.29), rot=(math.pi / 2, 0, 0), font=L.FONT_INTER_B, mat=engr, extrude=0.0005)
    for k in range(3):
        a = k * 2 * math.pi / 3 + 0.4
        L.rod('spoke%d' % k, (0, -0.4, 1.55), (math.cos(a) * 0.62, -0.5, 1.55 + math.sin(a) * 0.62), 0.04, steel)
        L.sphere('knob%d' % k, 0.08, (math.cos(a) * 0.62, -0.5, 1.55 + math.sin(a) * 0.62), brass)
    L.cyl('hub', 0.14, 0.12, (0, -0.42, 1.55), brass, rot=(math.pi / 2, 0, 0), verts=40)
    for side in (-1, 1):
        L.box('hinge', (0.35, 0.4, 0.7), (side * 2.25, -0.1, 3.1), dark, bevel=0.03)
        L.box('hinge2', (0.35, 0.4, 0.7), (side * 2.25, -0.1, 1.3), dark, bevel=0.03)
    plates = [('n = 2773', -3.7, 3.6), ('e = 17', -3.7, 2.9), ('φ(n) = 2668', 3.7, 3.6), ('d = ?', 3.7, 2.9)]
    for txt, x, z in plates:
        L.box('pl' + txt, (1.6, 0.04, 0.42), (x, 0.17, z), brass, bevel=0.01)
        L.text('tx' + txt, txt, 0.2, (x, 0.145, z), font=L.FONT_INTER_B, mat=engr, extrude=0.001)
    L.box('keypad', (0.7, 0.12, 0.9), (3.7, 0.15, 1.5), dark, bevel=0.03)
    for r in range(4):
        for c in range(3):
            L.box('key%d%d' % (r, c), (0.15, 0.04, 0.13), (3.5 + c * 0.2, 0.08, 1.8 - r * 0.18), steel, bevel=0.01)
    L.box('led', (0.4, 0.02, 0.06), (3.7, 0.085, 1.98), L.mat_simple('led', '#ff3b30', emission='#ff3b30', strength=10), bevel=0.005)
    L.world_color('#08090b', 0.2)
    L.spot((-2.5, -5, 6.5), (0, 0, 2.2), 4200, angle=55, blend=0.6, color='#fff1dd', radius=0.4)
    L.area((4, -4, 1.5), (0, 0, 2.2), 3, 160, '#b8ccff')
    L.area((0, -6, 3.4), (0, 0.2, 3.2), 9, 420, '#ffe8c8')
    L.area((-6.5, -3.0, 3.0), (0, 0.4, 3.0), 2.0, 380, '#dfe6ff', size_y=5.0)
    if cam == 'hero':
        L.camera((0.4, -11.0, 2.4), (0.0, 0, 2.35), lens=32, fstop=6.3, focus=(0, -0.4, 2.3))


# ------------------------------------------------------------------ 9. world diorama

def diorama(cam='hero', locked_from=2):
    L.reset()
    table = L.mat_wood('table', '#5d3b22', '#22140a', rough=0.3, scale=1.5, weather=0)
    glass = L.mat_thin_glass('dome', '#ffffff', rough=0.03, ior=1.3, refl=0.45)
    colors = ['#E0A040', '#E07050', '#8C7AE6', '#4FB0C6', '#5DBB63', '#C49A6C', '#E36FA8', '#6C8CFF', '#D4AF37']
    names = ['Rendezőpályaudvar', 'Diszpécserközpont', 'Raktárváros', 'Postahivatal', 'Erdő', 'Archívum', 'Tervezőiroda', 'Jeltorony', 'Trezor']
    L.box('table', (14, 10, 0.2), (0, 0, -0.1), table, bevel=0.02)
    pos = [(-3.2, -1.6), (-1.1, -2.1), (1.1, -1.7), (3.2, -1.2), (-2.4, 0.4), (0.0, 0.0), (2.3, 0.6), (-1.0, 2.1), (1.3, 2.4)]
    for i, ((x, y), c, nm) in enumerate(zip(pos, colors, names)):
        L.prism('plinth%d' % i, 0.95, 0.35, (x, y, 0.175), sides=6, mat=L.mat_concrete('pl%d' % i, '#b9b2a6', 3, 0.7, 0.2), rot=(0, 0, math.radians(30)), bevel=0.03)
        L.prism('band%d' % i, 0.97, 0.06, (x, y, 0.3), sides=6, mat=L.mat_simple('bd%d' % i, c, rough=0.35, coat=0.3), rot=(0, 0, math.radians(30)), bevel=0.01)
        top = 0.36
        if i == 0:
            L.box('mini_car', (0.8, 0.3, 0.06), (x, y, top + 0.06), L.mat_paint('mc', '#33363a', 0, scale=8), bevel=0.01)
            L.box('mini_cont', (0.55, 0.26, 0.26), (x, y, top + 0.22), L.mat_paint('mct', '#B23A2E', 0.05, corrugate=0.5, rib=0.02, scale=20), bevel=0.01)
            for s in (-0.12, 0.12):
                L.box('mini_rail', (1.4, 0.02, 0.02), (x, y + s, top + 0.01), L.mat_metal('mr', '#999999', 0.3), bevel=0)
        elif i == 1:
            for k, (dx, dz) in enumerate(((0, 0.45), (-0.25, 0.25), (0.25, 0.25))):
                L.sphere('mini_bulb%d' % k, 0.09, (x + dx, y, top + dz), L.mat_simple('mb%d' % k, '#ffcf70', emission='#ffb347', strength=6), sub=3)
            L.box('mini_board', (0.9, 0.05, 0.6), (x, y + 0.12, top + 0.3), L.mat_concrete('mbd', '#2a2e33', 6), bevel=0.01)
        elif i == 2:
            for k in range(3):
                L.box('mini_crate%d' % k, (0.25, 0.25, 0.22), (x - 0.3 + k * 0.3, y, top + 0.11), L.mat_wood('mcr', '#b08a5a', '#6a4d2c', 0.7, 6), bevel=0.01)
        elif i == 3:
            L.box('mini_cab', (0.9, 0.25, 0.5), (x, y + 0.1, top + 0.25), L.mat_wood('mw', '#6a4429', '#2c1a0f', 0.4, 6), bevel=0.01)
            L.box('mini_env', (0.3, 0.2, 0.01), (x - 0.1, y - 0.25, top + 0.01), L.mat_paper('me'), bevel=0.002, rot=(0, 0, 0.3))
        elif i == 4:
            L.cyl('mini_trunk', 0.06, 0.4, (x, y, top + 0.2), L.mat_bark('mbk'), verts=16)
            L.sphere('mini_crown', 0.32, (x, y, top + 0.6), L.mat_moss('mcrown'), sub=3)
            L.cyl('mini_disc', 0.12, 0.05, (x + 0.4, y - 0.2, top + 0.025), L.mat_simple('mj', '#A3241E', rough=0.2, coat=0.6), verts=32)
        elif i == 5:
            L.box('mini_shelf', (0.9, 0.3, 0.55), (x, y + 0.05, top + 0.27), L.mat_wood('ms', '#8f6a42', '#4c331c', 0.45, 6), bevel=0.01)
        elif i == 6:
            L.cyl('mini_roll', 0.06, 0.8, (x, y, top + 0.06), L.mat_paper('mbp', '#2a5a9a'), rot=(0, math.pi / 2, 0.4), verts=24)
            L.box('mini_sheet', (0.6, 0.45, 0.004), (x + 0.1, y + 0.2, top + 0.003), L.mat_paper('msh', '#2a5a9a'), bevel=0, rot=(0, 0, -0.2))
        elif i == 7:
            L.cyl('mini_mast', 0.03, 0.9, (x, y, top + 0.45), L.mat_metal('mm', '#888888', 0.3), verts=12)
            for k in range(3):
                L.rod('mini_strut%d' % k, (x, y, top + 0.85), (x + 0.3 * math.cos(k * 2.1), y + 0.3 * math.sin(k * 2.1), top), 0.012, L.mat_metal('mm2', '#888888', 0.3))
            L.sphere('mini_light', 0.04, (x, y, top + 0.92), L.mat_simple('ml', '#ff4a3a', emission='#ff4a3a', strength=10), sub=2)
        elif i == 8:
            L.cyl('mini_vault', 0.38, 0.12, (x, y + 0.05, top + 0.42), L.mat_metal('mv', '#a9adb1', 0.25), rot=(math.pi / 2, 0, 0), verts=48)
            L.box('mini_block', (0.95, 0.3, 0.84), (x, y + 0.2, top + 0.42), L.mat_concrete('mvb', '#77736c', 4), bevel=0.01)
        if i >= locked_from:
            d = L.sphere('dome%d' % i, 0.85, (x, y, top), glass, sub=4)
            d.scale = (1, 1, 0.9)
            L.torus('domering%d' % i, 0.86, 0.025, (x, y, top + 0.01), L.mat_metal('dr', '#b9b2a4', 0.3))
    L.world_color('#b8ada0', 0.1)
    L.area((-4, -5, 6), (0, 0, 0), 4, 2100, '#ffe4c4')
    L.area((0, -2, 5), (0, 0, 0), 3, 700, '#ffffff')
    L.area((5, 3, 4), (0, 0, 0), 3, 450, '#c9d6ff')
    L.area((0, 0, 9), (0, 0, 0), 12, 900, '#f4efe6')
    if cam == 'hero':
        L.camera((0.0, -8.4, 7.4), (0.0, 0.1, 0.2), lens=40, fstop=2.8, focus=(0, -0.6, 0.3))
    return names


SCENES = {'postoffice': postoffice, 'forest': forest, 'dispatch': dispatch, 'warehouse': warehouse, 'archive': archive,
          'drafting': drafting, 'tower': tower, 'vault': vault, 'diorama': diorama}

if __name__ == '__main__':
    import argparse, time
    ap = argparse.ArgumentParser()
    ap.add_argument('scene')
    ap.add_argument('--out', required=True)
    ap.add_argument('--w', type=int, default=1600)
    ap.add_argument('--h', type=int, default=900)
    ap.add_argument('--samples', type=int, default=48)
    ap.add_argument('--exposure', type=float, default=0.0)
    ap.add_argument('--plate', action='store_true')
    a = ap.parse_args(sys.argv[sys.argv.index('--') + 1:])
    random.seed(11)
    res = SCENES[a.scene]()
    if a.scene == 'postoffice':
        print('TABLE', res[0], 'PROBE59', [s for s in range(11)])
    L.render_setup(a.w, a.h, a.samples, exposure=a.exposure)
    if a.plate:
        L.plate_camera()
    # 16:9 design-frame anchors for overlays (S05 decals, chapter 9 crops)
    from bpy_extras.object_utils import world_to_camera_view
    bpy.context.view_layer.update()
    sc_ = bpy.context.scene
    def proj(p):
        v = world_to_camera_view(sc_, sc_.camera, Vector(p))
        if a.plate:
            return [round((v.x * a.w - (a.w - a.h * 16 / 9) / 2) * 1600 / (a.h * 16 / 9), 1), round((1 - v.y) * 900, 1)]
        return [round(v.x * 1600, 1), round((1 - v.y) * 900, 1)]
    anchors = {}
    for ob in sc_.objects:
        if ob.name.startswith(('bulb', 'cell', 'board', 'box_', 'door', 'dial', 'keypad')) and ob.type == 'MESH':
            anchors[ob.name] = proj(ob.matrix_world.translation)
    import json as _json
    _json.dump(anchors, open(a.out + '.anchors.json', 'w'))
    t = time.time()
    L.render_with_mask(a.out)
    print('RENDER_SECONDS', round(time.time() - t, 1))
