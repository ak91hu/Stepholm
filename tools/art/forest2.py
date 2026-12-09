"""Erdő v2: photoreal forest floor for the RB-tree sector.
Leaf litter / twigs / stones are linked duplicates (shared meshes) so Cycles instances them.
Writes the projected screen coordinates of every tree node to <out>.anchors.json."""
import os, sys, math, random, json
import bpy, bmesh
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))) if os.path.basename(os.path.dirname(os.path.abspath(__file__))) == 'gate' else os.path.dirname(os.path.abspath(__file__)))
import lib3d as L
from mathutils import Vector
from bpy_extras.object_utils import world_to_camera_view
from scenes2 import RB

R = random.Random(23)


def node_mat(name, base, rough, coat=0.0):
    m, nt, bsdf = L._nodes(name)
    bsdf.inputs['Base Color'].default_value = L.srgb(base)
    bsdf.inputs['Roughness'].default_value = rough
    try:
        bsdf.inputs['Coat Weight'].default_value = coat
    except KeyError:
        pass
    nz, tc = L._noise(nt, 40, 10, 0.6)
    bump = nt.nodes.new('ShaderNodeBump')
    bump.inputs['Strength'].default_value = 0.08
    nt.links.new(nz.outputs['Fac'], bump.inputs['Height'])
    nt.links.new(bump.outputs['Normal'], bsdf.inputs['Normal'])
    return m


def floor_mat():
    m, nt, bsdf = L._nodes('forestfloor')
    big, tc = L._noise(nt, 0.35, 6, 0.55)
    mid, _ = L._noise(nt, 2.2, 10, 0.6)
    fine, _ = L._noise(nt, 38, 6, 0.7)
    soil = L.srgb('#3a2c1f'); moss = L.srgb('#4f5f2a'); moss2 = L.srgb('#6b7a33'); litter = L.srgb('#6a4a2a')
    r1 = L._ramp(nt, big.outputs['Fac'], 0.42, 0.62, soil, moss)
    r2 = L._ramp(nt, mid.outputs['Fac'], 0.35, 0.7, litter, moss2)
    c = L._mix(nt, 0.45, r1.outputs[0], r2.outputs[0], 'MIX')
    c = L._mix(nt, 0.35, c, fine.outputs['Color'], 'MULTIPLY')
    nt.links.new(c, bsdf.inputs['Base Color'])
    bsdf.inputs['Roughness'].default_value = 0.92
    vor = nt.nodes.new('ShaderNodeTexVoronoi')
    vor.inputs['Scale'].default_value = 26
    nt.links.new(tc.outputs['Object'], vor.inputs['Vector'])
    add = nt.nodes.new('ShaderNodeMath'); add.operation = 'ADD'
    nt.links.new(fine.outputs['Fac'], add.inputs[0]); nt.links.new(vor.outputs['Distance'], add.inputs[1])
    bump = nt.nodes.new('ShaderNodeBump'); bump.inputs['Strength'].default_value = 0.55
    nt.links.new(add.outputs[0], bump.inputs['Height'])
    nt.links.new(bump.outputs['Normal'], bsdf.inputs['Normal'])
    return m


def leaf_mat():
    m, nt, bsdf = L._nodes('leaf')
    oi = nt.nodes.new('ShaderNodeObjectInfo')
    rp = nt.nodes.new('ShaderNodeValToRGB')
    els = rp.color_ramp.elements
    els[0].position = 0.0; els[0].color = L.srgb('#5a3418')
    els[1].position = 1.0; els[1].color = L.srgb('#b07a2c')
    for pos, col in ((0.25, '#7b3d1c'), (0.5, '#8d6a2e'), (0.75, '#6e5530')):
        e = els.new(pos); e.color = L.srgb(col)
    nt.links.new(oi.outputs['Random'], rp.inputs[0])
    nz, tc = L._noise(nt, 18, 6, 0.6, coord='UV')
    c = L._mix(nt, 0.3, rp.outputs[0], nz.outputs['Color'], 'MULTIPLY')
    nt.links.new(c, bsdf.inputs['Base Color'])
    bsdf.inputs['Roughness'].default_value = 0.62
    try:
        bsdf.inputs['Subsurface Weight'].default_value = 0.08
    except KeyError:
        pass
    return m


def leaf_mesh(kind):
    me = bpy.data.meshes.new('leafmesh%d' % kind)
    bm = bmesh.new()
    n = 14
    L_, W = (0.16, 0.07) if kind == 0 else ((0.12, 0.085) if kind == 1 else (0.2, 0.05))
    pts = []
    for i in range(n):
        t = i / (n - 1)
        x = (t - 0.5) * L_
        w = W * math.sin(math.pi * t) ** 0.8
        pts.append((x, w))
    top = [bm.verts.new((x, y, 0.012 * (abs(x) / L_ * 2) ** 2 + 0.006 * (y / W) ** 2)) for x, y in pts]
    bot = [bm.verts.new((x, -y, 0.012 * (abs(x) / L_ * 2) ** 2 + 0.006 * (y / W) ** 2)) for x, y in pts]
    mid = [bm.verts.new((x, 0, -0.002)) for x, _ in pts]
    for i in range(n - 1):
        bm.faces.new((mid[i], mid[i + 1], top[i + 1], top[i]))
        bm.faces.new((mid[i], bot[i], bot[i + 1], mid[i + 1]))
    uv = bm.loops.layers.uv.new()
    for f in bm.faces:
        for lp in f.loops:
            lp[uv].uv = (lp.vert.co.x / L_ + 0.5, lp.vert.co.y / (2 * W) + 0.5)
    bm.to_mesh(me); bm.free()
    for p in me.polygons:
        p.use_smooth = True
    return me


def rope_mat():
    m, nt, bsdf = L._nodes('rope')
    tc = nt.nodes.new('ShaderNodeTexCoord')
    wv = nt.nodes.new('ShaderNodeTexWave')
    wv.wave_type = 'BANDS'; wv.bands_direction = 'DIAGONAL'
    wv.inputs['Scale'].default_value = 9.0
    wv.inputs['Distortion'].default_value = 1.2
    nt.links.new(tc.outputs['Object'], wv.inputs['Vector'])
    r = L._ramp(nt, wv.outputs['Fac'], 0.2, 0.8, L.srgb('#6d5a3a'), L.srgb('#b29b6c'))
    nt.links.new(r.outputs[0], bsdf.inputs['Base Color'])
    bsdf.inputs['Roughness'].default_value = 0.88
    bump = nt.nodes.new('ShaderNodeBump'); bump.inputs['Strength'].default_value = 0.6
    nt.links.new(wv.outputs['Fac'], bump.inputs['Height'])
    nt.links.new(bump.outputs['Normal'], bsdf.inputs['Normal'])
    return m


def bark_mat():
    m, nt, bsdf = L._nodes('bark2')
    tc = nt.nodes.new('ShaderNodeTexCoord')
    mp = nt.nodes.new('ShaderNodeMapping'); mp.inputs['Scale'].default_value = (6, 6, 0.9)
    nt.links.new(tc.outputs['Object'], mp.inputs['Vector'])
    vor = nt.nodes.new('ShaderNodeTexVoronoi'); vor.feature = 'DISTANCE_TO_EDGE'; vor.inputs['Scale'].default_value = 3.0
    nt.links.new(mp.outputs['Vector'], vor.inputs['Vector'])
    nz = nt.nodes.new('ShaderNodeTexNoise'); nz.inputs['Scale'].default_value = 14; nz.inputs['Detail'].default_value = 8
    nt.links.new(mp.outputs['Vector'], nz.inputs['Vector'])
    r = L._ramp(nt, vor.outputs['Distance'], 0.0, 0.12, L.srgb('#1b130c'), L.srgb('#4a3a2c'))
    c = L._mix(nt, 0.4, r.outputs[0], nz.outputs['Color'], 'MULTIPLY')
    nt.links.new(c, bsdf.inputs['Base Color'])
    bsdf.inputs['Roughness'].default_value = 0.9
    bump = nt.nodes.new('ShaderNodeBump'); bump.inputs['Strength'].default_value = 0.9
    nt.links.new(vor.outputs['Distance'], bump.inputs['Height'])
    nt.links.new(bump.outputs['Normal'], bsdf.inputs['Normal'])
    return m


def dup(src, name, loc, rot, s):
    ob = bpy.data.objects.new(name, src.data)
    ob.location = loc; ob.rotation_euler = rot; ob.scale = (s, s, s)
    bpy.context.scene.collection.objects.link(ob)
    return ob


def trunk(x, y, r, bark):
    L.cyl('trunk', r, 14, (x, y, 7), bark, verts=48, r2=r * 0.86)
    L.cyl('flarebase', r * 1.35, 0.9, (x, y, 0.3), bark, verts=48, r2=r)
    for k in range(7):
        a = k / 7 * 2 * math.pi + R.uniform(-.3, .3)
        ln = r * R.uniform(1.2, 2.2)
        rt = L.cyl('root', r * 0.36, ln, (0, 0, 0), bark, verts=14, r2=r * 0.16)
        rt.rotation_mode = 'QUATERNION'
        d = Vector((math.cos(a), math.sin(a), -0.28)).normalized()
        rt.rotation_quaternion = d.to_track_quat('Z', 'Y')
        rt.location = (x + math.cos(a) * (r + ln * 0.4), y + math.sin(a) * (r + ln * 0.4), -0.06)


def build(cam='hero'):
    L.reset()
    t = RB()
    for k in [11, 2, 14, 1, 7, 15, 5, 8]:
        t.insert(k)
    z = t.insert(4, fix=False)
    nodes = t.layout()
    floor = floor_mat(); bark = bark_mat(); rope = rope_mat()
    jasper = node_mat('jasper', '#7f1612', 0.2, coat=0.35)
    obsidian = node_mat('obsidian', '#070708', 0.3, coat=0.25)
    ivory = L.mat_simple('ivory', '#efe6cf', rough=0.35)
    soilring = L.mat_concrete('soilring', '#2e2318', scale=14, rough=0.95)
    L.box('ground', (60, 40, 0.2), (0, 1, -0.1), floor, bevel=0)
    pos = {}
    sx, sy = 1.25, 1.5
    xs = [n['x'] for n in nodes]
    cx = (min(xs) + max(xs)) / 2
    for n in nodes:
        pos[id(n)] = Vector(((n['x'] - cx) * sx, 2.7 - n['d'] * sy, 0.0))
    for n in nodes:
        for c in ('left', 'right'):
            ch = n[c]
            if ch is not t.nil:
                a, b = pos[id(n)], pos[id(ch)]
                d = (b - a).normalized()
                L.rod('rope', (a.x + d.x * 0.4, a.y + d.y * 0.4, 0.05), (b.x - d.x * 0.4, b.y - d.y * 0.4, 0.05), 0.045, rope, verts=14)
    keep_clear = []
    for n in nodes:
        p = pos[id(n)]
        keep_clear.append((p.x, p.y))
        if n['red']:
            L.cyl('node%d' % n['key'], 0.42, 0.18, (p.x, p.y, 0.1), jasper, verts=72, bevel=0.035, seg=4)
        else:
            L.prism('node%d' % n['key'], 0.46, 0.18, (p.x, p.y, 0.1), sides=6, mat=obsidian, rot=(0, 0, math.radians(30)), bevel=0.035)
        L.text('k%d' % n['key'], str(n['key']), 0.36, (p.x, p.y - 0.02, 0.193), rot=(0, 0, 0), font=L.FONT_INTER_B, mat=ivory, extrude=0.003)
        L.torus('ring%d' % n['key'], 0.5, 0.05, (p.x, p.y, 0.0), soilring)

    def clear(x, y, r=0.62):
        return all((x - a) ** 2 + (y - b) ** 2 > r * r for a, b in keep_clear)
    lm = leaf_mat()
    leaves = []
    for k in range(3):
        ob = bpy.data.objects.new('leafsrc%d' % k, leaf_mesh(k)); ob.data.materials.append(lm)
        bpy.context.scene.collection.objects.link(ob); ob.location = (0, 0, -5)
        leaves.append(ob)
    cnt = 0
    while cnt < 5200:
        x, y = R.uniform(-10, 10), R.uniform(-6, 7.5)
        if not clear(x, y, 0.55):
            continue
        dup(leaves[cnt % 3], 'lf', (x, y, R.uniform(0.0, 0.03)), (R.uniform(-.25, .25), R.uniform(-.25, .25), R.uniform(0, 6.28)), R.uniform(0.6, 1.35))
        cnt += 1
    twig = L.cyl('twigsrc', 0.012, 1.0, (0, 0, -5), bark, verts=8, r2=0.006)
    for k in range(260):
        x, y = R.uniform(-10, 10), R.uniform(-6, 7.5)
        if clear(x, y, 0.6):
            dup(twig, 'tw', (x, y, 0.015), (math.pi / 2 + R.uniform(-.1, .1), 0, R.uniform(0, 6.28)), R.uniform(0.25, 0.9))
    L.scatter_rocks(140, (-10, 10), (-6, 7.5), 0.0, (0.04, 0.16), L.mat_concrete('granite', '#7c7266', scale=22, rough=0.8, stains=0.6), seed=5)
    mossm = L.mat_moss('mossclump')
    for k in range(70):
        x, y = R.uniform(-10, 10), R.uniform(-6, 7.5)
        if clear(x, y, 0.8):
            s = L.sphere('moss', R.uniform(0.12, 0.35), (x, y, -0.06), mossm, sub=3)
            s.scale = (1, R.uniform(0.7, 1.3), 0.35)
    for (x, y, r) in ((-9.2, 6.5, 0.95), (9.6, 5.2, 1.1), (-10.4, -3.0, 0.8), (10.8, -4.5, 0.9)):
        trunk(x, y, r, bark)
    # dappled light: canopy gobo
    canopy = L.mat_simple('canopy', '#000000')
    nt = canopy.node_tree
    bsdf = [x for x in nt.nodes if x.type == 'BSDF_PRINCIPLED'][0]
    out = [x for x in nt.nodes if x.type == 'OUTPUT_MATERIAL'][0]
    tr = nt.nodes.new('ShaderNodeBsdfTransparent'); mix = nt.nodes.new('ShaderNodeMixShader')
    nz = nt.nodes.new('ShaderNodeTexNoise'); nz.inputs['Scale'].default_value = 1.4; nz.inputs['Detail'].default_value = 8
    rp = nt.nodes.new('ShaderNodeValToRGB'); rp.color_ramp.elements[0].position = 0.44; rp.color_ramp.elements[1].position = 0.5
    nt.links.new(nz.outputs['Fac'], rp.inputs[0]); nt.links.new(rp.outputs[0], mix.inputs[0])
    nt.links.new(bsdf.outputs[0], mix.inputs[1]); nt.links.new(tr.outputs[0], mix.inputs[2]); nt.links.new(mix.outputs[0], out.inputs[0])
    cp = L.box('canopy', (80, 80, 0.01), (0, 0, 18), canopy, bevel=0)
    cp.visible_camera = False
    L.sky(strength=0.6, elev=58, rot=30)
    L.sun(58, -140, strength=3.6, angle=0.8, color='#fff1d6')
    L.point((pos[id(z)].x, pos[id(z)].y, 1.2), 5, '#ffd9a0', 0.25)
    L.camera((0.0, -9.6, 11.0), (0.0, 0.45, 0.0), lens=34, fstop=9, focus=(0, 0.2, 0))
    return nodes, z, pos


if __name__ == '__main__':
    import argparse, time
    ap = argparse.ArgumentParser()
    ap.add_argument('--out', required=True)
    ap.add_argument('--w', type=int, default=1600)
    ap.add_argument('--h', type=int, default=900)
    ap.add_argument('--samples', type=int, default=40)
    ap.add_argument('--plate', action='store_true')
    a = ap.parse_args(sys.argv[sys.argv.index('--') + 1:])
    nodes, z, pos = build()
    L.render_setup(a.w, a.h, a.samples)
    if a.plate:
        L.plate_camera()
    sc = bpy.context.scene
    bpy.context.view_layer.update()
    camo = sc.camera
    anchors = {}
    for n in nodes:
        p = pos[id(n)]
        v = world_to_camera_view(sc, camo, Vector((p.x, p.y, 0.19)))
        if a.plate:
            ax, ay = (v.x * a.w - (a.w - a.h * 16 / 9) / 2) * 1600 / (a.h * 16 / 9), (1 - v.y) * 900
        else:
            ax, ay = v.x * 1600, (1 - v.y) * 900
        anchors[str(n['key'])] = [round(ax, 1), round(ay, 1), 'R' if n['red'] else 'B']
    json.dump(anchors, open(a.out + '.anchors.json', 'w'))
    print('ANCHORS', anchors)
    t = time.time()
    L.render_with_mask(a.out)
    print('RENDER_SECONDS', round(time.time() - t, 1))
