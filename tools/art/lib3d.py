import os
import bpy, bmesh, math, random
from mathutils import Vector

_FONT_DIR = os.environ.get('CODEWORLD_FONTS', os.path.join(os.path.dirname(os.path.abspath(__file__)), 'fonts'))
FONT_ANTON = os.path.join(_FONT_DIR, 'Anton-Regular.ttf')
FONT_INTER_B = os.path.join(_FONT_DIR, 'Inter-Bold.otf')
FONT_INTER_SB = os.path.join(_FONT_DIR, 'Inter-SemiBold.otf')
FONT_MONO = os.path.join(_FONT_DIR, 'DejaVuSansMono.ttf')
MISSING_FONTS = set()
_fonts = {}


def srgb(h):
    h = h.lstrip('#')
    c = [int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)]
    return tuple(x / 12.92 if x <= 0.04045 else ((x + 0.055) / 1.055) ** 2.4 for x in c) + (1.0,)


def reset():
    bpy.ops.wm.read_factory_settings(use_empty=True)


RENDER_THREADS = 8
RENDER_SEED = 0


def render_setup(w=1600, h=900, samples=64, exposure=0.0, look='AgX - Medium High Contrast', bounces=6, normalize=True):
    sc = bpy.context.scene
    if normalize:
        print('NORMALIZED', normalize_materials())
    sc.render.engine = 'CYCLES'
    sc.cycles.device = 'CPU'
    # determinism: fixed thread count, sampling seed and CPU denoiser (same command -> same bytes)
    sc.render.threads_mode = 'FIXED'
    sc.render.threads = RENDER_THREADS
    sc.cycles.seed = RENDER_SEED
    sc.cycles.use_animated_seed = False
    sc.cycles.samples = samples
    sc.cycles.use_adaptive_sampling = True
    sc.cycles.adaptive_threshold = 0.05
    sc.cycles.use_denoising = True
    sc.cycles.denoiser = 'OPENIMAGEDENOISE'
    sc.cycles.denoising_use_gpu = False
    sc.cycles.denoising_prefilter = 'ACCURATE'
    sc.cycles.max_bounces = bounces
    sc.cycles.diffuse_bounces = 2
    sc.cycles.glossy_bounces = 3
    sc.cycles.transmission_bounces = 6
    sc.cycles.transparent_max_bounces = 8
    sc.cycles.caustics_reflective = False
    sc.cycles.caustics_refractive = False
    sc.cycles.blur_glossy = 1.0
    sc.render.resolution_x = w
    sc.render.resolution_y = h
    sc.render.resolution_percentage = 100
    sc.view_settings.view_transform = 'AgX'
    try:
        sc.view_settings.look = look
    except Exception:
        pass
    sc.view_settings.exposure = exposure
    sc.render.image_settings.file_format = 'PNG'
    sc.render.image_settings.color_depth = '8'
    sc.render.film_transparent = False
    return sc


def link(ob):
    bpy.context.scene.collection.objects.link(ob)
    return ob


# ---------------------------------------------------------------- materials

def _nodes(name):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    nt = m.node_tree
    for n in list(nt.nodes):
        nt.nodes.remove(n)
    out = nt.nodes.new('ShaderNodeOutputMaterial')
    bsdf = nt.nodes.new('ShaderNodeBsdfPrincipled')
    nt.links.new(bsdf.outputs[0], out.inputs[0])
    return m, nt, bsdf


def _noise(nt, scale, detail=8, rough=0.6, coord='Object'):
    tc = nt.nodes.new('ShaderNodeTexCoord')
    nz = nt.nodes.new('ShaderNodeTexNoise')
    nz.inputs['Scale'].default_value = scale
    nz.inputs['Detail'].default_value = min(detail, 6)   # finer octaves are far below a pixel and only cost time
    nz.inputs['Roughness'].default_value = rough
    nt.links.new(tc.outputs[coord], nz.inputs['Vector'])
    return nz, tc


def _ramp(nt, inp, a, b, ca=(0, 0, 0, 1), cb=(1, 1, 1, 1)):
    r = nt.nodes.new('ShaderNodeValToRGB')
    r.color_ramp.elements[0].position = a
    r.color_ramp.elements[0].color = ca
    r.color_ramp.elements[1].position = b
    r.color_ramp.elements[1].color = cb
    nt.links.new(inp, r.inputs[0])
    return r


def _mix(nt, fac, c1, c2, blend='MIX'):
    mx = nt.nodes.new('ShaderNodeMix')
    mx.data_type = 'RGBA'
    mx.blend_type = blend
    for src, dst in ((fac, mx.inputs[0]), (c1, mx.inputs[6]), (c2, mx.inputs[7])):
        if isinstance(src, (int, float)):
            dst.default_value = src
        elif isinstance(src, tuple):
            dst.default_value = src
        else:
            nt.links.new(src, dst)
    return mx.outputs[2]


def _bump(nt, height, strength, distance=0.02, normal=None):
    b = nt.nodes.new('ShaderNodeBump')
    b.inputs['Strength'].default_value = strength
    b.inputs['Distance'].default_value = distance
    nt.links.new(height, b.inputs['Height'])
    if normal is not None:
        nt.links.new(normal, b.inputs['Normal'])
    return b.outputs[0]


def _math(nt, op, a, b=None, clamp=False):
    n = nt.nodes.new('ShaderNodeMath')
    n.operation = op
    n.use_clamp = clamp
    for src, dst in ((a, n.inputs[0]), (b, n.inputs[1])):
        if src is None:
            continue
        if isinstance(src, (int, float)):
            dst.default_value = src
        else:
            nt.links.new(src, dst)
    return n.outputs[0]


def edge_mask(nt, radius=0.035, samples=4):
    """Convex/concave edge factor (0 on flat faces): 1 - dot(bevel normal, shading normal)."""
    bv = nt.nodes.new('ShaderNodeBevel')
    bv.samples = samples
    bv.inputs['Radius'].default_value = radius
    geo = nt.nodes.new('ShaderNodeNewGeometry')
    dp = nt.nodes.new('ShaderNodeVectorMath')
    dp.operation = 'DOT_PRODUCT'
    nt.links.new(bv.outputs['Normal'], dp.inputs[0])
    nt.links.new(geo.outputs['Normal'], dp.inputs[1])
    return _math(nt, 'SUBTRACT', 1.0, dp.outputs['Value'])


def _streak_noise(nt, tc, scale):
    """Vertically stretched noise (object space): run-off streaks below edges and fixings."""
    mp = nt.nodes.new('ShaderNodeMapping')
    mp.inputs['Scale'].default_value = (scale, scale, scale * 0.06)
    nt.links.new(tc.outputs['Object'], mp.inputs['Vector'])
    sn = nt.nodes.new('ShaderNodeTexNoise')
    sn.inputs['Scale'].default_value = 1.0
    sn.inputs['Detail'].default_value = 5
    sn.inputs['Roughness'].default_value = 0.55
    nt.links.new(mp.outputs[0], sn.inputs['Vector'])
    return sn


def mat_paint(name, hexcolor, rust=0.25, dirt=0.45, rough=0.42, scale=3.0, corrugate=0.0, rib=0.12, axis='X', metallic=0.15, ao=True,
              wear=0.5, streaks=0.35, fade=0.12):
    """Painted metal/wood: sun-faded patches, fine grime, run-off streaks, edge wear (chipped paint -> primer/rust),
    sparse rust spots, AO-driven dirt in creases (spec 9.2)."""
    m, nt, bsdf = _nodes(name)
    paint = srgb(hexcolor)
    nz, tc = _noise(nt, scale, 10, 0.62)
    nz2, _ = _noise(nt, scale * 9, 6, 0.7)
    lo = tuple(c * (1 - fade) for c in paint[:3]) + (1,)
    hi = tuple(min(1.0, c * (1 + fade) + 0.012 * fade / 0.12) for c in paint[:3]) + (1,)
    faded = _ramp(nt, nz.outputs['Fac'], 0.3, 0.72, lo, hi)
    grime = _ramp(nt, nz2.outputs['Fac'], 0.35, 0.75, (0.62, 0.59, 0.55, 1), (1, 1, 1, 1))
    col = _mix(nt, 1.0, faded.outputs[0], grime.outputs[0], 'MULTIPLY')
    if streaks > 0:
        sn = _streak_noise(nt, tc, scale * 6)
        st = _ramp(nt, sn.outputs['Fac'], 0.48, 0.78, (1, 1, 1, 1), (1 - 0.42 * streaks, 1 - 0.47 * streaks, 1 - 0.56 * streaks, 1))
        col = _mix(nt, 1.0, col, st.outputs[0], 'MULTIPLY')
    spots = _ramp(nt, nz.outputs['Fac'], 0.71 - rust * 0.22, 0.74 - rust * 0.22)
    if wear > 0:
        nzc, _ = _noise(nt, scale * 16, 8, 0.72)
        e = _math(nt, 'MULTIPLY', edge_mask(nt), 6.0 + 14.0 * wear)
        chip = _math(nt, 'MULTIPLY', e, nzc.outputs['Fac'])
        chipm = _ramp(nt, chip, 0.42, 0.5)
        rust_mask = _math(nt, 'MAXIMUM', chipm.outputs[0], spots.outputs[0])
    else:
        rust_mask = spots.outputs[0]
    rustcol = _ramp(nt, nz2.outputs['Fac'], 0.38, 0.66, srgb('#4b2716'), srgb('#8a4b24'))
    primer = _mix(nt, nz.outputs['Fac'], srgb('#6e6a63'), rustcol.outputs[0])
    col = _mix(nt, rust_mask, col, primer)
    if ao and dirt > 0:
        aon = nt.nodes.new('ShaderNodeAmbientOcclusion')
        aon.samples = 6
        aon.inputs['Distance'].default_value = 0.35
        aor = _ramp(nt, aon.outputs['AO'], 0.15, 0.95, (1 - dirt, 1 - dirt * 1.05, 1 - dirt * 1.15, 1), (1, 1, 1, 1))
        col = _mix(nt, 1.0, col, aor.outputs[0], 'MULTIPLY')
    nt.links.new(col, bsdf.inputs['Base Color'])
    rr = _ramp(nt, rust_mask, 0.0, 1.0, (rough, rough, rough, 1), (0.85, 0.85, 0.85, 1))
    rg = _ramp(nt, nz2.outputs['Fac'], 0.3, 0.8, (0.9, 0.9, 0.9, 1), (1.15, 1.15, 1.15, 1))
    rough_s = _mix(nt, 1.0, rr.outputs[0], rg.outputs[0], 'MULTIPLY')
    nt.links.new(rough_s, bsdf.inputs['Roughness'])
    bsdf.inputs['Metallic'].default_value = metallic
    height = nz2.outputs['Fac']
    normal = _bump(nt, height, 0.08, 0.01)
    if corrugate > 0:
        wv = nt.nodes.new('ShaderNodeTexWave')
        wv.wave_type = 'BANDS'
        wv.bands_direction = axis
        wv.wave_profile = 'SIN'
        wv.inputs['Scale'].default_value = 2 * math.pi / (20 * rib)
        nt.links.new(tc.outputs['Object'], wv.inputs['Vector'])
        normal = _bump(nt, wv.outputs['Fac'], corrugate, 0.03, normal)
    rb = _bump(nt, rust_mask, 0.3, 0.004, normal)
    nt.links.new(rb, bsdf.inputs['Normal'])
    return m


def mat_metal(name, hexcolor, rough=0.3, rust=0.0, aniso=0.0, scale=6):
    m, nt, bsdf = _nodes(name)
    bsdf.inputs['Metallic'].default_value = 1.0
    nz, tc = _noise(nt, scale, 10, 0.6)
    smudge = _ramp(nt, nz.outputs['Fac'], 0.3, 0.75, (rough * 0.7, 0, 0, 1), (min(1, rough * 1.6), 0, 0, 1))
    sep = nt.nodes.new('ShaderNodeSeparateColor')
    nt.links.new(smudge.outputs[0], sep.inputs[0])
    nt.links.new(sep.outputs[0], bsdf.inputs['Roughness'])
    base = srgb(hexcolor)
    if rust > 0:
        rm = _ramp(nt, nz.outputs['Fac'], 0.66 - rust * 0.3, 0.72 - rust * 0.3)
        col = _mix(nt, rm.outputs[0], base, srgb('#6b3a1e'))
        nt.links.new(col, bsdf.inputs['Base Color'])
    else:
        bsdf.inputs['Base Color'].default_value = base
    if aniso > 0:
        bsdf.inputs['Anisotropic'].default_value = aniso
    nt.links.new(_bump(nt, nz.outputs['Fac'], 0.05, 0.005), bsdf.inputs['Normal'])
    return m


def mat_wood(name, light='#8a6844', dark='#4a3220', rough=0.7, scale=2.0, weather=0.3):
    m, nt, bsdf = _nodes(name)
    tc = nt.nodes.new('ShaderNodeTexCoord')
    mp = nt.nodes.new('ShaderNodeMapping')
    mp.inputs['Scale'].default_value = (1, 8, 8)
    nt.links.new(tc.outputs['Object'], mp.inputs['Vector'])
    wv = nt.nodes.new('ShaderNodeTexWave')
    wv.wave_type = 'RINGS'
    wv.inputs['Scale'].default_value = scale
    wv.inputs['Distortion'].default_value = 6
    wv.inputs['Detail'].default_value = 4
    nt.links.new(mp.outputs[0], wv.inputs['Vector'])
    nz = nt.nodes.new('ShaderNodeTexNoise')
    nz.inputs['Scale'].default_value = 25
    nz.inputs['Detail'].default_value = 8
    nt.links.new(mp.outputs[0], nz.inputs['Vector'])
    grain = _mix(nt, 0.5, wv.outputs['Fac'], nz.outputs['Fac'])
    r = _ramp(nt, grain, 0.2, 0.8, srgb(dark), srgb(light))
    col = r.outputs[0]
    if weather > 0:
        col = _mix(nt, weather, col, srgb('#77736b'))
        # worn, silver-grey arrises: edge wear on timber (spec 9.2)
        e = _math(nt, 'MULTIPLY', edge_mask(nt, 0.03), 9.0, clamp=True)
        col = _mix(nt, _math(nt, 'MULTIPLY', e, weather), col, srgb('#8c877d'))
    aon = nt.nodes.new('ShaderNodeAmbientOcclusion')
    aon.samples = 6
    aon.inputs['Distance'].default_value = 0.25
    aor = _ramp(nt, aon.outputs['AO'], 0.2, 0.95, (0.55, 0.52, 0.48, 1), (1, 1, 1, 1))
    col = _mix(nt, 1.0, col, aor.outputs[0], 'MULTIPLY')
    nt.links.new(col, bsdf.inputs['Base Color'])
    bsdf.inputs['Roughness'].default_value = rough
    nt.links.new(_bump(nt, grain, 0.35, 0.01), bsdf.inputs['Normal'])
    return m


def mat_gravel(name, c1='#5d5a55', c2='#8d877d', c3='#3b3936', scale=55, strength=0.9):
    m, nt, bsdf = _nodes(name)
    tc = nt.nodes.new('ShaderNodeTexCoord')
    vor = nt.nodes.new('ShaderNodeTexVoronoi')
    vor.inputs['Scale'].default_value = scale
    nt.links.new(tc.outputs['Object'], vor.inputs['Vector'])
    vor2 = nt.nodes.new('ShaderNodeTexVoronoi')
    vor2.feature = 'DISTANCE_TO_EDGE'
    vor2.inputs['Scale'].default_value = scale
    nt.links.new(tc.outputs['Object'], vor2.inputs['Vector'])
    r = _ramp(nt, vor.outputs['Color'], 0.0, 1.0, srgb(c3), srgb(c2))
    nz, _ = _noise(nt, 4, 6)
    col = _mix(nt, nz.outputs['Fac'], r.outputs[0], srgb(c1))
    nt.links.new(col, bsdf.inputs['Base Color'])
    bsdf.inputs['Roughness'].default_value = 0.9
    edge = _ramp(nt, vor2.outputs['Distance'], 0.0, 0.12)
    nt.links.new(_bump(nt, edge.outputs[0], strength, 0.04), bsdf.inputs['Normal'])
    return m


def mat_concrete(name, hexcolor='#8f8c86', scale=3, rough=0.85, stains=0.4):
    m, nt, bsdf = _nodes(name)
    nz, tc = _noise(nt, scale, 12, 0.65)
    nz2, _ = _noise(nt, 60, 6, 0.6)
    r = _ramp(nt, nz.outputs['Fac'], 0.35, 0.7, srgb('#5f5c58'), srgb(hexcolor))
    col = _mix(nt, stains * 0.5, r.outputs[0], nz2.outputs['Color'], 'MULTIPLY')
    nt.links.new(col, bsdf.inputs['Base Color'])
    bsdf.inputs['Roughness'].default_value = rough
    nt.links.new(_bump(nt, nz2.outputs['Fac'], 0.25, 0.01), bsdf.inputs['Normal'])
    return m


def mat_apron(name, base='#8b877f', base2='#77736b', slab=(4.0, 3.0), joint=0.03, oil=0.5, cracks=0.6, wet=0.0, scale=1.0):
    """Cast concrete apron: per-slab tone, sealed joints, hairline cracks, oil and tyre stains, aggregate,
    puddles in the low spots (wet 0..1: share of standing water and damp sheen)."""
    m, nt, bsdf = _nodes(name)
    tc = nt.nodes.new('ShaderNodeTexCoord')
    br = nt.nodes.new('ShaderNodeTexBrick')
    br.offset = 0.0
    br.offset_frequency = 1
    br.inputs['Scale'].default_value = 1.0
    br.inputs['Mortar Size'].default_value = joint
    br.inputs['Mortar Smooth'].default_value = 0.2
    br.inputs['Brick Width'].default_value = slab[0]
    br.inputs['Row Height'].default_value = slab[1]
    br.inputs['Color1'].default_value = (0.15, 0.15, 0.15, 1)
    br.inputs['Color2'].default_value = (0.85, 0.85, 0.85, 1)
    br.inputs['Mortar'].default_value = (0.5, 0.5, 0.5, 1)
    nt.links.new(tc.outputs['Object'], br.inputs['Vector'])
    tone = _mix(nt, br.outputs['Color'], srgb(base), srgb(base2))
    nzL = nt.nodes.new('ShaderNodeTexNoise')
    nzL.inputs['Scale'].default_value = 0.11 * scale
    nzL.inputs['Detail'].default_value = 5
    nzL.inputs['Roughness'].default_value = 0.62
    nt.links.new(tc.outputs['Object'], nzL.inputs['Vector'])
    stain = _ramp(nt, nzL.outputs['Fac'], 0.35, 0.68, (0.66, 0.64, 0.6, 1), (1, 1, 1, 1))
    col = _mix(nt, 1.0, tone, stain.outputs[0], 'MULTIPLY')
    vor = nt.nodes.new('ShaderNodeTexVoronoi')
    vor.inputs['Scale'].default_value = 160
    nt.links.new(tc.outputs['Object'], vor.inputs['Vector'])
    agg = _ramp(nt, vor.outputs['Distance'], 0.0, 0.9, (0.78, 0.77, 0.75, 1), (1.04, 1.03, 1.02, 1))
    col = _mix(nt, 1.0, col, agg.outputs[0], 'MULTIPLY')
    nzF, _ = _noise(nt, 38 * scale, 8, 0.7)
    fine = _ramp(nt, nzF.outputs['Fac'], 0.3, 0.75, (0.84, 0.83, 0.82, 1), (1.05, 1.05, 1.05, 1))
    col = _mix(nt, 1.0, col, fine.outputs[0], 'MULTIPLY')
    # hairline cracks: distorted Voronoi cell edges, only partly present
    nzD, _ = _noise(nt, 0.9, 4, 0.5)
    off = nt.nodes.new('ShaderNodeVectorMath')
    off.operation = 'MULTIPLY_ADD'
    nt.links.new(nzD.outputs['Color'], off.inputs[0])
    off.inputs[1].default_value = (0.35, 0.35, 0.35)
    nt.links.new(tc.outputs['Object'], off.inputs[2])
    cv = nt.nodes.new('ShaderNodeTexVoronoi')
    cv.feature = 'DISTANCE_TO_EDGE'
    cv.inputs['Scale'].default_value = 0.55
    nt.links.new(off.outputs[0], cv.inputs['Vector'])
    cline = _ramp(nt, cv.outputs['Distance'], 0.0, 0.007, (1, 1, 1, 1), (0, 0, 0, 1))
    nzC, _ = _noise(nt, 0.35, 3, 0.5)
    cpart = _ramp(nt, nzC.outputs['Fac'], 0.64 - cracks * 0.1, 0.68 - cracks * 0.1)
    crack = _math(nt, 'MULTIPLY', cline.outputs[0], cpart.outputs[0])
    col = _mix(nt, _math(nt, 'MULTIPLY', crack, 0.75), col, srgb('#46433d'))
    jm = _ramp(nt, br.outputs['Fac'], 0.3, 0.7)
    col = _mix(nt, jm.outputs[0], col, srgb('#37342f'))
    nzO, _ = _noise(nt, 0.42 * scale, 4, 0.55)
    oilm = _ramp(nt, nzO.outputs['Fac'], 0.71 - oil * 0.06, 0.75 - oil * 0.06)
    col = _mix(nt, _math(nt, 'MULTIPLY', oilm.outputs[0], 0.85), col, srgb('#2b2824'))
    nzP, _ = _noise(nt, 0.16 * scale, 3, 0.45)
    pud = _ramp(nt, nzP.outputs['Fac'], 0.66 - wet * 0.11, 0.672 - wet * 0.11)
    damp = _ramp(nt, nzP.outputs['Fac'], 0.6 - wet * 0.14, 0.66 - wet * 0.11)
    col = _mix(nt, _math(nt, 'MULTIPLY', damp.outputs[0], 0.45 + 0.2 * wet), col, (0.5, 0.48, 0.46, 1), 'MULTIPLY')
    nt.links.new(col, bsdf.inputs['Base Color'])
    r0 = 0.86 - 0.3 * wet
    rgh = _ramp(nt, nzF.outputs['Fac'], 0.3, 0.8, (r0 - 0.06, 0, 0, 1), (r0 + 0.06, 0, 0, 1))
    rgh = _mix(nt, oilm.outputs[0], rgh.outputs[0], (0.42, 0, 0, 1))
    rgh = _mix(nt, damp.outputs[0], rgh, (0.32, 0, 0, 1))
    rgh = _mix(nt, pud.outputs[0], rgh, (0.03, 0, 0, 1))
    sep = nt.nodes.new('ShaderNodeSeparateColor')
    nt.links.new(rgh, sep.inputs[0])
    nt.links.new(sep.outputs[0], bsdf.inputs['Roughness'])
    hgt = _math(nt, 'ADD', _math(nt, 'MULTIPLY', vor.outputs['Distance'], 0.4), nzF.outputs['Fac'])
    hgt = _math(nt, 'SUBTRACT', hgt, _math(nt, 'MULTIPLY', jm.outputs[0], 1.2))
    hgt = _math(nt, 'SUBTRACT', hgt, crack)
    bs = _math(nt, 'MULTIPLY', _math(nt, 'SUBTRACT', 1.0, pud.outputs[0]), 0.35)
    b = nt.nodes.new('ShaderNodeBump')
    b.inputs['Distance'].default_value = 0.006
    nt.links.new(bs, b.inputs['Strength'])
    nt.links.new(hgt, b.inputs['Height'])
    nt.links.new(b.outputs[0], bsdf.inputs['Normal'])
    return m


def mat_brick(name, c1='#7b3b2a', c2='#9a5a3f', mortar='#8f8a80', grime=0.5):
    m, nt, bsdf = _nodes(name)
    tc = nt.nodes.new('ShaderNodeTexCoord')
    mp = nt.nodes.new('ShaderNodeMapping')
    nt.links.new(tc.outputs['Object'], mp.inputs['Vector'])
    mp.inputs['Rotation'].default_value = (math.pi / 2, 0, 0)       # wall faces -Y: brick pattern in the XZ plane
    br = nt.nodes.new('ShaderNodeTexBrick')
    br.offset = 0.5
    br.inputs['Scale'].default_value = 1.0
    br.inputs['Mortar Size'].default_value = 0.011
    br.inputs['Brick Width'].default_value = 0.25
    br.inputs['Row Height'].default_value = 0.077
    br.inputs['Color1'].default_value = (0.1, 0.1, 0.1, 1)
    br.inputs['Color2'].default_value = (0.9, 0.9, 0.9, 1)
    nt.links.new(mp.outputs[0], br.inputs['Vector'])
    col = _mix(nt, br.outputs['Color'], srgb(c1), srgb(c2))
    nz, _ = _noise(nt, 30, 6, 0.6)
    spec = _ramp(nt, nz.outputs['Fac'], 0.3, 0.75, (0.8, 0.8, 0.8, 1), (1.05, 1.03, 1.0, 1))
    col = _mix(nt, 1.0, col, spec.outputs[0], 'MULTIPLY')
    jm = _ramp(nt, br.outputs['Fac'], 0.3, 0.7)
    col = _mix(nt, jm.outputs[0], col, srgb(mortar))
    sn = _streak_noise(nt, tc, 4)
    st = _ramp(nt, sn.outputs['Fac'], 0.45, 0.8, (1, 1, 1, 1), (1 - 0.5 * grime, 1 - 0.52 * grime, 1 - 0.55 * grime, 1))
    col = _mix(nt, 1.0, col, st.outputs[0], 'MULTIPLY')
    aon = nt.nodes.new('ShaderNodeAmbientOcclusion')
    aon.samples = 6
    aon.inputs['Distance'].default_value = 0.6
    aor = _ramp(nt, aon.outputs['AO'], 0.2, 0.95, (0.6, 0.58, 0.55, 1), (1, 1, 1, 1))
    col = _mix(nt, 1.0, col, aor.outputs[0], 'MULTIPLY')
    nt.links.new(col, bsdf.inputs['Base Color'])
    bsdf.inputs['Roughness'].default_value = 0.88
    h = _math(nt, 'SUBTRACT', nz.outputs['Fac'], jm.outputs[0])
    nt.links.new(_bump(nt, h, 0.6, 0.01), bsdf.inputs['Normal'])
    return m


def mat_grass(name, green='#556325', dry='#8b7c45'):
    """Weeds in joints and ballast shoulders: per-instance hue between green and straw, thin-leaf translucency."""
    m, nt, bsdf = _nodes(name)
    oi = nt.nodes.new('ShaderNodeObjectInfo')
    col = _mix(nt, oi.outputs['Random'], srgb(green), srgb(dry))
    tc = nt.nodes.new('ShaderNodeTexCoord')
    nz = nt.nodes.new('ShaderNodeTexNoise')
    nz.inputs['Scale'].default_value = 40
    nt.links.new(tc.outputs['Object'], nz.inputs['Vector'])
    var = _ramp(nt, nz.outputs['Fac'], 0.3, 0.7, (0.75, 0.75, 0.72, 1), (1.05, 1.05, 1.0, 1))
    col = _mix(nt, 1.0, col, var.outputs[0], 'MULTIPLY')
    nt.links.new(col, bsdf.inputs['Base Color'])
    bsdf.inputs['Roughness'].default_value = 0.6
    out = [n for n in nt.nodes if n.type == 'OUTPUT_MATERIAL'][0]
    tr = nt.nodes.new('ShaderNodeBsdfTranslucent')
    nt.links.new(col, tr.inputs['Color'])
    mx = nt.nodes.new('ShaderNodeMixShader')
    mx.inputs[0].default_value = 0.3
    nt.links.new(bsdf.outputs[0], mx.inputs[1])
    nt.links.new(tr.outputs[0], mx.inputs[2])
    nt.links.new(mx.outputs[0], out.inputs[0])
    return m


def tuft_mesh(name, seed, blades=11, h=(0.1, 0.32), spread=0.05, mat=None):
    """A clump of tapered, bent grass blades (metres)."""
    rnd = random.Random(seed)
    me = bpy.data.meshes.new(name)
    bm = bmesh.new()
    for _ in range(blades):
        a = rnd.uniform(0, 2 * math.pi)
        r = rnd.uniform(0, spread)
        x0, y0 = r * math.cos(a), r * math.sin(a)
        hh = rnd.uniform(*h)
        lean = rnd.uniform(0.15, 0.8)
        la = rnd.uniform(0, 2 * math.pi)
        w = rnd.uniform(0.004, 0.009)
        px, py = -math.sin(la + 0.7), math.cos(la + 0.7)
        prev = None
        n = 4
        for k in range(n + 1):
            t = k / n
            cx = x0 + math.cos(la) * lean * hh * t * t
            cy = y0 + math.sin(la) * lean * hh * t * t
            cz = hh * t * (1 - 0.25 * lean * t)
            ww = w * (1 - t) + 0.0005
            v1 = bm.verts.new((cx - px * ww, cy - py * ww, cz))
            v2 = bm.verts.new((cx + px * ww, cy + py * ww, cz))
            if prev:
                bm.faces.new((prev[0], prev[1], v2, v1))
            prev = (v1, v2)
    bm.to_mesh(me)
    bm.free()
    if mat:
        me.materials.append(mat)
    for p in me.polygons:
        p.use_smooth = True
    return me


def rock_mesh(name, seed, mat=None, sub=1):
    rnd = random.Random(seed)
    me = bpy.data.meshes.new(name)
    bm = bmesh.new()
    bmesh.ops.create_icosphere(bm, subdivisions=sub, radius=1)
    for v in bm.verts:
        v.co *= 0.7 + rnd.random() * 0.55
    bm.to_mesh(me)
    bm.free()
    if mat:
        me.materials.append(mat)
    return me


def instance(name, me, loc, scale=(1, 1, 1), rot=(0, 0, 0)):
    ob = link(bpy.data.objects.new(name, me))
    ob.location = loc
    ob.scale = scale
    ob.rotation_euler = rot
    return ob


def extrude_x(name, profile, x0, x1, mat=None, loc_y=0.0):
    """Prism along X from a closed (y, z) profile - ballast beds, kerbs, gutters."""
    me = bpy.data.meshes.new(name)
    bm = bmesh.new()
    a = [bm.verts.new((x0, loc_y + y, z)) for y, z in profile]
    b = [bm.verts.new((x1, loc_y + y, z)) for y, z in profile]
    n = len(profile)
    for i in range(n):
        j = (i + 1) % n
        bm.faces.new((a[i], a[j], b[j], b[i]))
    bm.faces.new(list(reversed(a)))
    bm.faces.new(b)
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    bm.to_mesh(me)
    bm.free()
    ob = link(bpy.data.objects.new(name, me))
    if mat:
        me.materials.append(mat)
    return ob


def mat_simple(name, hexcolor, rough=0.5, metallic=0.0, emission=None, strength=0.0, transmission=0.0, ior=1.45, alpha=1.0, coat=0.0, sss=0.0):
    m, nt, bsdf = _nodes(name)
    bsdf.inputs['Base Color'].default_value = srgb(hexcolor)
    bsdf.inputs['Roughness'].default_value = rough
    bsdf.inputs['Metallic'].default_value = metallic
    bsdf.inputs['IOR'].default_value = ior
    if transmission:
        bsdf.inputs['Transmission Weight'].default_value = transmission
    if emission:
        bsdf.inputs['Emission Color'].default_value = srgb(emission)
        bsdf.inputs['Emission Strength'].default_value = strength
    if alpha < 1:
        bsdf.inputs['Alpha'].default_value = alpha
    if coat:
        bsdf.inputs['Coat Weight'].default_value = coat
    if sss:
        bsdf.inputs['Subsurface Weight'].default_value = sss
    return m


def mat_paper(name, hexcolor='#efe6d2', rough=0.8, fibers=0.15):
    m, nt, bsdf = _nodes(name)
    nz, tc = _noise(nt, 80, 6, 0.55)
    r = _ramp(nt, nz.outputs['Fac'], 0.3, 0.8, srgb('#d8ccb2'), srgb(hexcolor))
    nt.links.new(r.outputs[0], bsdf.inputs['Base Color'])
    bsdf.inputs['Roughness'].default_value = rough
    bsdf.inputs['Subsurface Weight'].default_value = 0.05
    nt.links.new(_bump(nt, nz.outputs['Fac'], fibers, 0.002), bsdf.inputs['Normal'])
    return m


def mat_moss(name):
    m, nt, bsdf = _nodes(name)
    nz, tc = _noise(nt, 6, 12, 0.7)
    nz2, _ = _noise(nt, 90, 8, 0.7)
    r = _ramp(nt, nz.outputs['Fac'], 0.35, 0.7, srgb('#2c3016'), srgb('#5f6e2c'))
    nz3, _ = _noise(nt, 2.2, 8, 0.6)
    litter = _ramp(nt, nz3.outputs['Fac'], 0.45, 0.62, (0, 0, 0, 1), (1, 1, 1, 1))
    col = _mix(nt, litter.outputs[0], r.outputs[0], srgb('#5a4126'))
    col = _mix(nt, 0.3, col, nz2.outputs['Color'], 'OVERLAY')
    nt.links.new(col, bsdf.inputs['Base Color'])
    bsdf.inputs['Roughness'].default_value = 0.95
    nt.links.new(_bump(nt, nz2.outputs['Fac'], 0.8, 0.03), bsdf.inputs['Normal'])
    return m


def mat_bark(name):
    m, nt, bsdf = _nodes(name)
    tc = nt.nodes.new('ShaderNodeTexCoord')
    mp = nt.nodes.new('ShaderNodeMapping')
    mp.inputs['Scale'].default_value = (6, 6, 1.2)
    nt.links.new(tc.outputs['Object'], mp.inputs['Vector'])
    vor = nt.nodes.new('ShaderNodeTexVoronoi')
    vor.feature = 'DISTANCE_TO_EDGE'
    vor.inputs['Scale'].default_value = 5
    nt.links.new(mp.outputs[0], vor.inputs['Vector'])
    nz = nt.nodes.new('ShaderNodeTexNoise')
    nz.inputs['Scale'].default_value = 12
    nz.inputs['Detail'].default_value = 10
    nt.links.new(mp.outputs[0], nz.inputs['Vector'])
    h = _mix(nt, 0.5, vor.outputs['Distance'], nz.outputs['Fac'])
    r = _ramp(nt, h, 0.05, 0.6, srgb('#24190f'), srgb('#6e5a44'))
    nt.links.new(r.outputs[0], bsdf.inputs['Base Color'])
    bsdf.inputs['Roughness'].default_value = 0.92
    nt.links.new(_bump(nt, h, 1.0, 0.04), bsdf.inputs['Normal'])
    return m


# ---------------------------------------------------------------- geometry

def _finish(ob, mat, bevel, seg, smooth=True):
    if mat is not None:
        ob.data.materials.append(mat)
    if bevel:
        md = ob.modifiers.new('bevel', 'BEVEL')
        md.width = bevel
        md.segments = seg
        md.limit_method = 'ANGLE'
        md.harden_normals = True
        for p in ob.data.polygons:
            p.use_smooth = True
    elif smooth:
        for p in ob.data.polygons:
            p.use_smooth = True
    return ob


def box(name, dims, loc, mat=None, bevel=0.02, rot=(0, 0, 0), seg=2):
    me = bpy.data.meshes.new(name)
    bm = bmesh.new()
    bmesh.ops.create_cube(bm, size=1.0)
    for v in bm.verts:
        v.co.x *= dims[0]
        v.co.y *= dims[1]
        v.co.z *= dims[2]
    bm.to_mesh(me)
    bm.free()
    ob = link(bpy.data.objects.new(name, me))
    ob.location = loc
    ob.rotation_euler = rot
    return _finish(ob, mat, bevel, seg, smooth=False)


def cyl(name, r, depth, loc, mat=None, rot=(0, 0, 0), verts=40, bevel=0.0, seg=2, r2=None):
    me = bpy.data.meshes.new(name)
    bm = bmesh.new()
    bmesh.ops.create_cone(bm, cap_ends=True, cap_tris=False, segments=verts, radius1=r, radius2=r if r2 is None else r2, depth=depth)
    bm.to_mesh(me)
    bm.free()
    ob = link(bpy.data.objects.new(name, me))
    ob.location = loc
    ob.rotation_euler = rot
    _finish(ob, mat, bevel, seg, smooth=True)
    if not bevel:
        md = ob.modifiers.new('wn', 'WEIGHTED_NORMAL')
        md.keep_sharp = True
    return ob


def prism(name, r, depth, loc, sides=6, mat=None, rot=(0, 0, 0), bevel=0.02):
    return cyl(name, r, depth, loc, mat, rot, verts=sides, bevel=bevel, seg=3)


def sphere(name, r, loc, mat=None, sub=4):
    me = bpy.data.meshes.new(name)
    bm = bmesh.new()
    bmesh.ops.create_icosphere(bm, subdivisions=sub, radius=r)
    bm.to_mesh(me)
    bm.free()
    ob = link(bpy.data.objects.new(name, me))
    ob.location = loc
    return _finish(ob, mat, 0, 0, smooth=True)


def torus(name, R, r, loc, mat=None, rot=(0, 0, 0)):
    bpy.ops.mesh.primitive_torus_add(major_radius=R, minor_radius=r, major_segments=64, minor_segments=16, location=loc, rotation=rot)
    ob = bpy.context.active_object
    ob.name = name
    if mat:
        ob.data.materials.append(mat)
    for p in ob.data.polygons:
        p.use_smooth = True
    return ob


def rod(name, a, b, r, mat=None, verts=16):
    a, b = Vector(a), Vector(b)
    d = b - a
    ob = cyl(name, r, d.length, (a + b) / 2, mat, verts=verts)
    ob.rotation_mode = 'QUATERNION'
    ob.rotation_quaternion = d.to_track_quat('Z', 'Y')
    return ob


def text(name, body, size, loc, rot=(math.pi / 2, 0, 0), font=FONT_ANTON, mat=None, extrude=0.004, align='CENTER', valign='CENTER', spacing=1.0):
    cu = bpy.data.curves.new(name, 'FONT')
    cu.body = body
    try:
        _fonts[font].name
    except (KeyError, ReferenceError):
        if os.path.exists(font):
            _fonts[font] = bpy.data.fonts.load(font)
        else:
            MISSING_FONTS.add(os.path.basename(font))
            _fonts[font] = None
    if _fonts.get(font) is not None:
        cu.font = _fonts[font]
    cu.size = size
    cu.extrude = extrude
    cu.align_x = align
    cu.align_y = valign
    cu.space_character = spacing
    ob = link(bpy.data.objects.new(name, cu))
    ob.location = loc
    ob.rotation_euler = rot
    if mat:
        cu.materials.append(mat)
    return ob


def plane(name, sx, sy, loc, mat=None, rot=(0, 0, 0)):
    return box(name, (sx, sy, 0.001), loc, mat, bevel=0, rot=rot)


# ---------------------------------------------------------------- lights & camera

def sky(strength=0.35, elev=18, rot=-35, air=1.0, dust=1.0, ozone=1.0, sun_disc=False):
    sc = bpy.context.scene
    w = bpy.data.worlds.new('world')
    sc.world = w
    w.use_nodes = True
    nt = w.node_tree
    bg = nt.nodes['Background']
    s = nt.nodes.new('ShaderNodeTexSky')
    s.sky_type = 'MULTIPLE_SCATTERING'
    s.sun_elevation = math.radians(elev)
    s.sun_rotation = math.radians(rot)
    s.sun_disc = sun_disc
    for attr, val in (('air_density', air), ('aerosol_density', dust), ('dust_density', dust), ('ozone_density', ozone)):
        if hasattr(s, attr):
            setattr(s, attr, val)
    nt.links.new(s.outputs[0], bg.inputs[0])
    bg.inputs[1].default_value = strength
    return s


def world_color(hexcolor, strength=1.0):
    sc = bpy.context.scene
    w = bpy.data.worlds.new('world')
    sc.world = w
    w.use_nodes = True
    bg = w.node_tree.nodes['Background']
    bg.inputs[0].default_value = srgb(hexcolor)
    bg.inputs[1].default_value = strength
    return w


def sun(elev, azim, strength=4.0, angle=1.5, color='#fff1dc'):
    ld = bpy.data.lights.new('sun', 'SUN')
    ld.energy = strength
    ld.angle = math.radians(angle)
    ld.color = srgb(color)[:3]
    ob = link(bpy.data.objects.new('sun', ld))
    ob.rotation_euler = (math.radians(90 - elev), 0, math.radians(azim))
    return ob


def area(loc, target, size, energy, color='#ffffff', shape='RECTANGLE', size_y=None):
    ld = bpy.data.lights.new('area', 'AREA')
    ld.energy = energy
    ld.shape = shape
    ld.size = size
    if size_y:
        ld.size_y = size_y
    ld.color = srgb(color)[:3]
    ob = link(bpy.data.objects.new('area', ld))
    ob.location = loc
    look(ob, target)
    return ob


def spot(loc, target, energy, angle=30, blend=0.4, color='#ffffff', radius=0.05):
    ld = bpy.data.lights.new('spot', 'SPOT')
    ld.energy = energy
    ld.spot_size = math.radians(angle)
    ld.spot_blend = blend
    ld.shadow_soft_size = radius
    ld.color = srgb(color)[:3]
    ob = link(bpy.data.objects.new('spot', ld))
    ob.location = loc
    look(ob, target)
    return ob


def point(loc, energy, color='#ffffff', radius=0.1):
    ld = bpy.data.lights.new('pt', 'POINT')
    ld.energy = energy
    ld.shadow_soft_size = radius
    ld.color = srgb(color)[:3]
    ob = link(bpy.data.objects.new('pt', ld))
    ob.location = loc
    return ob


def look(ob, target):
    d = Vector(target) - Vector(ob.location)
    ob.rotation_mode = 'QUATERNION'
    ob.rotation_quaternion = d.to_track_quat('-Z', 'Y')


def camera(loc, target, lens=40, fstop=None, focus=None, ortho=None, shift_y=0.0):
    cd = bpy.data.cameras.new('cam')
    cd.lens = lens
    cd.clip_end = 60000.0
    cd.shift_y = shift_y
    if ortho:
        cd.type = 'ORTHO'
        cd.ortho_scale = ortho
    ob = link(bpy.data.objects.new('cam', cd))
    ob.location = loc
    look(ob, target)
    bpy.context.scene.camera = ob
    if fstop:
        cd.dof.use_dof = True
        cd.dof.aperture_fstop = fstop
        cd.dof.focus_distance = (Vector(focus or target) - Vector(loc)).length
    return ob


def scatter_rocks(n, xr, yr, z, size=(0.03, 0.09), mat=None, seed=1):
    random.seed(seed)
    me = bpy.data.meshes.new('rock')
    bm = bmesh.new()
    bmesh.ops.create_icosphere(bm, subdivisions=1, radius=1)
    for v in bm.verts:
        v.co *= 0.75 + random.random() * 0.5
    bm.to_mesh(me)
    bm.free()
    if mat:
        me.materials.append(mat)
    for i in range(n):
        ob = link(bpy.data.objects.new('rock%d' % i, me))
        s = size[0] + random.random() * (size[1] - size[0])
        ob.scale = (s * (0.8 + random.random() * 0.5), s * (0.8 + random.random() * 0.5), s * (0.5 + random.random() * 0.4))
        ob.location = (random.uniform(*xr), random.uniform(*yr), z)
        ob.rotation_euler = (random.random() * 6.28, random.random() * 6.28, random.random() * 6.28)


def render(path):
    sc = bpy.context.scene
    sc.render.filepath = path
    bpy.ops.render.render(write_still=True)


def mat_thin_glass(name, tint='#ffffff', rough=0.02, ior=1.45, refl=1.0):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    nt = m.node_tree
    for n in list(nt.nodes):
        nt.nodes.remove(n)
    out = nt.nodes.new('ShaderNodeOutputMaterial')
    tr = nt.nodes.new('ShaderNodeBsdfTransparent')
    tr.inputs[0].default_value = srgb(tint)
    gl = nt.nodes.new('ShaderNodeBsdfGlossy')
    gl.inputs['Roughness'].default_value = rough
    fr = nt.nodes.new('ShaderNodeFresnel')
    fr.inputs['IOR'].default_value = ior
    mx = nt.nodes.new('ShaderNodeMixShader')
    mul = nt.nodes.new('ShaderNodeMath')
    mul.operation = 'MULTIPLY'
    mul.inputs[1].default_value = refl
    nt.links.new(fr.outputs[0], mul.inputs[0])
    nt.links.new(mul.outputs[0], mx.inputs[0])
    nt.links.new(tr.outputs[0], mx.inputs[1])
    nt.links.new(gl.outputs[0], mx.inputs[2])
    nt.links.new(mx.outputs[0], out.inputs[0])
    return m


# ---------------------------------------------------------------- v3.2: plate framing, sky mask, material lint

def plate_camera():
    """20:9 plate with the same vertical FOV as the 16:9 design framing (sensor 36 mm wide at 16:9)."""
    cam = bpy.context.scene.camera
    if cam and cam.data.type != 'ORTHO':
        cam.data.sensor_fit = 'VERTICAL'
        cam.data.sensor_height = 36.0 * 9 / 16
    elif cam:
        cam.data.sensor_fit = 'VERTICAL'
        cam.data.ortho_scale = cam.data.ortho_scale * 9 / 16


def set_border(x0, y0, x1, y1):
    """Render border in pixels (x right, y down; x1/y1 exclusive). The +0.25 px keeps Blender's float->int
    truncation on the intended pixel, so the crop offset is exact."""
    sc = bpy.context.scene
    w, h = sc.render.resolution_x, sc.render.resolution_y
    sc.render.use_border = True
    sc.render.use_crop_to_border = True
    sc.render.border_min_x, sc.render.border_max_x = (x0 + 0.25) / w, (x1 + 0.25) / w
    sc.render.border_min_y, sc.render.border_max_y = (h - y1 + 0.25) / h, (h - y0 + 0.25) / h


TILES = 3


def render_tiled(path, tiles=None, overlap=48):
    """Full-frame render in vertical strips (each denoised on its own: OpenImageDenoise needs far less memory),
    cross-faded in the overlaps. Persistent data keeps the BVH between strips."""
    import numpy as np
    from PIL import Image
    tiles = tiles or TILES
    sc = bpy.context.scene
    w, h = sc.render.resolution_x, sc.render.resolution_y
    if tiles <= 1:
        render(path)
        return
    keep = (sc.render.use_border, sc.render.use_crop_to_border, sc.render.use_persistent_data)
    sc.render.use_persistent_data = True
    acc = np.zeros((h, w, 4))
    wsum = np.zeros((h, w, 1))
    for i in range(tiles):
        a, b = round(i * w / tiles), round((i + 1) * w / tiles)
        x0, x1 = max(0, a - overlap), min(w, b + overlap)
        set_border(x0, 0, x1, h)
        tp = path[:-4] + '_tile%d.png' % i
        render(tp)
        im = np.asarray(Image.open(tp).convert('RGBA')).astype(np.float64)
        os.remove(tp)
        assert im.shape[1] == x1 - x0 and im.shape[0] == h, (im.shape, x0, x1)
        xs = np.arange(x0, x1)
        wt = np.ones(x1 - x0)
        if x0 > 0:
            wt = np.minimum(wt, np.clip((xs - x0 + 0.5) / (2 * overlap), 0, 1))
        if x1 < w:
            wt = np.minimum(wt, np.clip((x1 - xs - 0.5) / (2 * overlap), 0, 1))
        acc[:, x0:x1] += im * wt[None, :, None]
        wsum[:, x0:x1] += wt[None, :, None]
    out = np.round(acc / np.maximum(wsum, 1e-9)).clip(0, 255).astype(np.uint8)
    mode = 'RGBA' if sc.render.image_settings.color_mode == 'RGBA' else 'RGB'
    Image.fromarray(out if mode == 'RGBA' else out[..., :3], mode).save(path)
    sc.render.use_border, sc.render.use_crop_to_border, sc.render.use_persistent_data = keep


def render_with_mask(path):
    """Beauty render, then a 1-sample transparent-film pass whose alpha is the sky mask (gate input)."""
    import time
    sc = bpy.context.scene
    t0 = time.time()
    render_tiled(path)
    print('BEAUTY_SECONDS', round(time.time() - t0, 1))
    keep = (sc.cycles.samples, sc.cycles.use_denoising, sc.render.film_transparent, sc.render.image_settings.color_mode)
    sc.cycles.samples, sc.cycles.use_denoising, sc.render.film_transparent = 1, False, True
    sc.render.image_settings.color_mode = 'RGBA'
    sky_layer = [o for o in sc.objects if o.get('sky_layer') and not o.hide_render]   # haze volume, cloud deck: part of the sky
    for o in sky_layer:
        o.hide_render = True
    render(path[:-4] + '_alpha.png')
    for o in sky_layer:
        o.hide_render = False
    sc.cycles.samples, sc.cycles.use_denoising, sc.render.film_transparent, sc.render.image_settings.color_mode = keep


def _lin_lum(c):
    return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2]


def _camera_visible_materials():
    mats = set()
    for o in bpy.data.objects:
        if o.type not in ('MESH', 'FONT', 'CURVE') or not o.visible_camera:
            continue
        for sl in o.material_slots:
            if sl.material:
                mats.add(sl.material.name)
        if o.data and hasattr(o.data, 'materials'):
            for mm in o.data.materials:
                if mm:
                    mats.add(mm.name)
    return mats


def _albedo_sources(bsdf):
    """Yield (kind, holder) for every constant colour that ends up as albedo: ('elem', ramp element) or ('sock', socket)."""
    seen, stack = set(), [bsdf.inputs['Base Color']]
    while stack:
        sock = stack.pop()
        if not sock.is_linked:
            dv = getattr(sock, 'default_value', None)
            try:
                if dv is not None and len(dv) >= 3:
                    yield ('sock', sock)
            except TypeError:
                pass
            continue
        for lk in sock.links:
            n = lk.from_node
            if n.name in seen:
                continue
            seen.add(n.name)
            if n.type == 'VALTORGB':
                for e in n.color_ramp.elements:
                    yield ('elem', e)
            elif n.type == 'MIX':
                stack += [n.inputs[6], n.inputs[7]] if n.blend_type == 'MIX' else [n.inputs[6]]
            elif n.type == 'RGB':
                yield ('sock', n.outputs[0])


def _dielectric_bsdfs(m):
    for bsdf in [n for n in m.node_tree.nodes if n.type == 'BSDF_PRINCIPLED']:
        if bsdf.inputs['Metallic'].default_value > 0.5 or bsdf.inputs['Metallic'].is_linked:
            continue
        if bsdf.inputs['Transmission Weight'].default_value > 0.5 or bsdf.inputs['Emission Strength'].default_value > 0.5:
            continue
        yield bsdf


def normalize_materials(lo=0.03, hi=0.85):
    """Pipeline step before every render: base-colour luminance (linear) is scaled into [lo, hi]."""
    n = 0
    for m in bpy.data.materials:
        if not m.use_nodes:
            continue
        for bsdf in _dielectric_bsdfs(m):
            for kind, h in _albedo_sources(bsdf):
                c = list(h.color if kind == 'elem' else h.default_value)
                lum = _lin_lum(c)
                tgt = min(max(lum, lo), hi)
                if abs(tgt - lum) < 1e-6:
                    continue
                if lum < 1e-6:
                    c[:3] = [tgt, tgt, tgt]
                else:
                    k = tgt / lum
                    c[:3] = [min(1.0, ch * k) for ch in c[:3]]
                if kind == 'elem':
                    h.color = c
                else:
                    h.default_value = c
                n += 1
    return n


def lint(lo=0.03, hi=0.85):
    """5.12 material and light lint. Returns list of (kind, name, detail)."""
    issues = []
    vis = _camera_visible_materials()
    for m in bpy.data.materials:
        if not m.use_nodes or m.name not in vis:
            continue
        for bsdf in _dielectric_bsdfs(m):
            for kind, h in _albedo_sources(bsdf):
                L_ = _lin_lum(h.color if kind == 'elem' else h.default_value)
                if L_ < lo - 1e-4 or L_ > hi + 1e-4:
                    issues.append(('albedo', m.name, round(L_, 4)))
                    break
    lights = [o for o in bpy.data.objects if o.type == 'LIGHT']
    w = bpy.context.scene.world
    amb = None
    if w and w.use_nodes and 'Background' in w.node_tree.nodes:
        bg = w.node_tree.nodes['Background']
        if not bg.inputs[0].is_linked:
            amb = _lin_lum(tuple(bg.inputs[0].default_value)) * bg.inputs[1].default_value
            if amb > 0.05:
                issues.append(('ambient', 'world', round(amb, 4)))
    cam = bpy.context.scene.camera
    if cam and cam.data.type == 'PERSP' and not (28 <= cam.data.lens <= 55):
        issues.append(('lens', cam.name, cam.data.lens))
    if cam and cam.data.type == 'PERSP' and not cam.data.dof.use_dof:
        issues.append(('dof', cam.name, 'off'))
    return issues, len(lights)
