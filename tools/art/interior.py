"""Shared props and lighting for the interior sectors (Diszpécserközpont, Raktárváros, Postahivatal): motivated light
fixtures (fluorescent troffer, pendant bulb, desk lamp, high-bay lamp, beacon), a sun beam through a dusty volume, and
window daylight. Every emitter is a physical object with its own light; no ambient fill (lint: world <= 0.05).
"""
import math

import lib3d as L


def mat_glow(name, hexcolor, strength):
    return L.mat_simple(name, '#f2f0ea', rough=0.3, emission=hexcolor, strength=strength)


def fluorescent(x, y, z, on, mats, name='fx', length=2.8, energy=170, colour='#e9efff'):
    """Ceiling troffer: steel housing, opal diffuser (emissive when on), area light below it."""
    L.box(name + '_house', (length + 0.2, 0.42, 0.12), (x, y, z), mats['housing'], bevel=0.02)
    glow = mats['tube_on'] if on else mats['tube_off']
    L.box(name + '_diff', (length, 0.3, 0.02), (x, y, z - 0.07), glow, bevel=0.004)
    if on:
        L.area((x, y, z - 0.1), (x, y, 0), length, energy, colour, size_y=0.3)


def pendant(x, y, z, drop, on, mats, name='pend', energy=60, colour='#ffc884'):
    """Enamel shade on a cloth cord with a bare bulb."""
    L.rod(name + '_cord', (x, y, z), (x, y, z - drop + 0.25), 0.007, mats['cord'], verts=8)
    L.cyl(name + '_shade', 0.26, 0.18, (x, y, z - drop + 0.15), mats['shade'], verts=32, r2=0.07)
    L.sphere(name + '_bulb', 0.055, (x, y, z - drop + 0.03), mats['bulb_on'] if on else mats['bulb_off'], sub=2)
    if on:
        L.point((x, y, z - drop - 0.02), energy, colour, 0.04)


def desk_lamp(x, y, z, on, mats, name='lamp', target=None, energy=45, shade=None):
    """Banker's-style lamp: brass base and stem, coloured glass shade, warm bulb and spot."""
    L.cyl(name + '_base', 0.11, 0.03, (x, y, z + 0.015), mats['brass'], verts=32)
    L.rod(name + '_stem', (x, y, z + 0.03), (x, y, z + 0.36), 0.012, mats['brass'])
    sh = L.cyl(name + '_shade', 0.1, 0.36, (x, y - 0.06, z + 0.42), shade or mats['shade'], rot=(0, math.pi / 2, 0), verts=32)
    sh.scale = (1.0, 0.75, 1.0)
    L.sphere(name + '_bulb', 0.035, (x, y - 0.06, z + 0.38), mats['bulb_on'] if on else mats['bulb_off'], sub=2)
    if on:
        L.spot((x, y - 0.06, z + 0.37), target or (x, y - 0.6, z), energy, angle=110, blend=0.8, color='#ffd39a', radius=0.05)
        L.point((x, y - 0.06, z + 0.37), energy * 0.15, '#ffd39a', 0.04)


def highbay(x, y, z, on, mats, name='hb', energy=900, colour='#ffffff'):
    """Industrial high-bay lamp: aluminium reflector bell with an emissive lens and a wide spot."""
    L.rod(name + '_rod', (x, y, z + 0.9), (x, y, z + 0.3), 0.015, mats['housing'])
    L.cyl(name + '_bell', 0.32, 0.36, (x, y, z), mats['alu'], verts=40, r2=0.12)
    L.cyl(name + '_lens', 0.29, 0.02, (x, y, z - 0.18), mats['hb_on'] if on else mats['tube_off'], verts=40)
    if on:
        L.spot((x, y, z - 0.22), (x, y, 0), energy, angle=120, blend=0.6, color=colour, radius=0.2)


def beacon(x, y, z, on, mats, name='beacon'):
    L.cyl(name + '_base', 0.07, 0.05, (x, y, z), mats['housing'], verts=24)
    L.cyl(name + '_dome', 0.06, 0.12, (x, y, z + 0.08), mats['beacon_on'] if on else mats['beacon_off'], verts=24)
    if on:
        L.point((x, y, z + 0.1), 25, '#ff8a1c', 0.05)


def dust_beam(origin, target, radius, density, name='dust'):
    """A shaft of sunlight through dusty air: a sky-layer volume cylinder along the beam (spec 9.3 'por a fénysávban')."""
    import bpy
    from mathutils import Vector
    fog = bpy.data.materials.new(name)
    fog.use_nodes = True
    nt = fog.node_tree
    for n in list(nt.nodes):
        if n.type == 'BSDF_PRINCIPLED':
            nt.nodes.remove(n)
    vol = nt.nodes.new('ShaderNodeVolumePrincipled')
    vol.inputs['Density'].default_value = density
    vol.inputs['Color'].default_value = (0.9, 0.88, 0.84, 1)
    vol.inputs['Anisotropy'].default_value = 0.45
    nt.links.new(vol.outputs[0], nt.nodes['Material Output'].inputs['Volume'])
    a, b = Vector(origin), Vector(target)
    ob = L.rod(name, a, b, radius, fog, verts=24)
    ob['sky_layer'] = True
    ob.visible_shadow = False
    return ob


def mats_common():
    return dict(
        housing=L.mat_paint('housing', '#d9d6cf', rust=0.0, dirt=0.3, rough=0.4, scale=6, metallic=0.2, wear=0.2, streaks=0.1),
        alu=L.mat_metal('alu', '#b8bcc0', rough=0.3),
        brass=L.mat_metal('brass', '#c9a05a', rough=0.25),
        cord=L.mat_simple('cord', '#2b2723', rough=0.6),
        shade=L.mat_simple('shade', '#2d4a3a', rough=0.3, coat=0.5),
        tube_on=L.mat_simple('tube_on', '#f2f2ee', emission='#eef2ff', strength=3.5),
        tube_off=L.mat_simple('tube_off', '#cfcdc6', rough=0.25, coat=0.2),
        hb_on=L.mat_simple('hb_on', '#f2f2ee', emission='#ffd9a0', strength=14),
        bulb_on=L.mat_simple('bulb_on', '#fff1d8', emission='#ffd9a0', strength=14),
        bulb_off=L.mat_simple('bulb_off', '#d8d2c4', rough=0.1, coat=0.6),
        beacon_on=L.mat_simple('beacon_on', '#ff8a1c', rough=0.2, emission='#ff8a1c', strength=12),
        beacon_off=L.mat_simple('beacon_off', '#a65a1c', rough=0.2, coat=0.5),
    )
