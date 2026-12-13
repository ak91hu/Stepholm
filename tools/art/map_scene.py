"""Sector map (S03): the nine-sector diorama on the table without glass domes (plate) and one dome sprite per lockable
sector (dome_s2..dome_s9), rendered with the plate camera so the gdx layer lifts a dome off its plinth when it unlocks.
The diorama models come from scenes2.diorama; the camera is pulled back so that every label anchor stays inside the 4:3
crop of the 20:9 plate.

Usage (preview): python tools/art/map_scene.py -- --out build/art/prev/map.png [--w 800 --h 360 --samples 16] [--domes]
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import lib3d as L  # noqa: E402
import scenes2 as S  # noqa: E402
import artkit as K  # noqa: E402

POS = [(-3.2, -1.6), (-1.1, -2.1), (1.1, -1.7), (3.2, -1.2), (-2.4, 0.4), (0.0, 0.0), (2.3, 0.6), (-1.0, 2.1), (1.3, 2.4)]
TOP = 0.36
CAMERA = dict(loc=(0.0, -9.6, 8.3), target=(0.0, 0.25, 0.2), lens=38, fstop=4.0, focus=(0, -0.3, 0.3))


def exposure(world):
    return 0.0


def build(world, variant):
    import bpy
    _GLASS.clear()
    S.diorama(cam=None, locked_from=99)
    # the room around the model table: plastered wall with wainscot, parquet floor, table legs
    oak = L.mat_wood('mapoak', '#6e4e30', '#3a2614', rough=0.4, scale=1.6, weather=0.1)
    L.box('map_wall', (30, 0.2, 7), (0, 7.2, 2.6), S.mat_plaster('mapplaster', '#b3a58c'), bevel=0)
    L.box('map_wainscot', (30, 0.06, 1.0), (0, 7.07, -0.4), oak, bevel=0.005)
    L.box('map_rail', (30, 0.1, 0.07), (0, 7.05, 0.12), oak, bevel=0.01)
    L.box('map_floor', (30, 30, 0.1), (0, 0, -0.95), L.mat_wood('mapparquet', '#6a4b2e', '#2e1e10', rough=0.28, scale=1.2), bevel=0)
    for sx in (-6.6, 6.6):
        for sy in (-4.6, 4.6):
            L.box('map_leg', (0.16, 0.16, 0.75), (sx, sy, -0.55), oak, bevel=0.01)
    c = CAMERA
    L.camera(c['loc'], c['target'], lens=c['lens'], fstop=c['fstop'], focus=c['focus'])
    bpy.context.view_layer.update()
    return dict(world=0, variant=variant, mats={})


def anchors(ctx, w, h):
    out = dict(plate='diorama', world=0, size=[w, h], design_view=K.view_meta(w, h), slots=[])
    secs = []
    for i, (x, y) in enumerate(POS):
        (lx, ly), (cx, cy) = K.project([(x, y - 1.05, 0.02), (x, y, TOP + 0.4)])
        pts = K.project([(x + dx * 0.86, y + dy * 0.86, TOP + dz * 0.78) for dx in (-1, 1) for dy in (-1, 1) for dz in (0, 1)])
        rect = [round(min(p[0] for p in pts), 1), round(min(p[1] for p in pts), 1), round(max(p[0] for p in pts), 1), round(max(p[1] for p in pts), 1)]
        secs.append(dict(sector=i + 1, label=K.pt((lx, ly)), centre=K.pt((cx, cy)), dome_rect=rect, design_label=K.design((lx, ly), w, h)))
    out['sectors'] = secs
    return out


_GLASS = {}


def add_sprite(ctx, spec):
    """Glass dome with its brass ring over sector spec['sector'] (2-9)."""
    if 'g' not in _GLASS:
        _GLASS['g'] = (L.mat_thin_glass('dome', '#ffffff', rough=0.03, ior=1.3, refl=0.45), L.mat_metal('domering', '#b9b2a4', 0.3))
    glass, ring = _GLASS['g']
    i = spec['sector'] - 1
    x, y = POS[i]
    d = L.sphere('dome%d' % i, 0.85, (x, y, TOP), glass, sub=4)
    d.scale = (1, 1, 0.9)
    L.torus('domering%d' % i, 0.86, 0.025, (x, y, TOP + 0.01), ring)
    c = (x, y, TOP + 0.38)
    return dict(points=K.box_points(c, (0.92, 0.92, 0.42)), centre=c, mode='shadow', margin=12)


def fog(ctx, plate_png):
    return None


if __name__ == '__main__':
    import argparse
    import time
    ap = argparse.ArgumentParser()
    ap.add_argument('--out', required=True)
    ap.add_argument('--w', type=int, default=800)
    ap.add_argument('--h', type=int, default=360)
    ap.add_argument('--samples', type=int, default=16)
    ap.add_argument('--domes', action='store_true')
    a = ap.parse_args(sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else sys.argv[1:])
    _GLASS.clear()
    ctx = build(0, 'map')
    if a.domes:
        for s in range(3, 10):
            add_sprite(ctx, dict(sector=s))
    L.render_setup(a.w, a.h, a.samples)
    L.plate_camera()
    t = time.time()
    L.render_with_mask(a.out)
    print('RENDER_SECONDS', round(time.time() - t, 1))
