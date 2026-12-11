"""Rendezőpályaudvar asset build (S1-15): plates in 5 world states, slot sprites, key and crane sprites, manifest.

Usage (bpy 5.0.1, Python 3.11):
  python tools/art/build_rail.py -- [--only plates|sprites|manifest|all] [--worlds 1,2,3,4,5]
                                    [--samples 40] [--sprite-samples 32] [--w 3200] [--h 1440] [--root <dir>] [--force]

Outputs (relative to --root, default: the repository):
  assets/plates/rail/rail_game_w{N}_{low,mid,high}.jpg, rail_game_w{N}_{low,mid,high}_blur.jpg,
  rail_game_w{N}_alpha.png, rail_game_w{N}.anchors.json
  assets/sprites/rail/slot{i}_v{v}.png, key_v{v}.png, crane.png          (world 3, the game's base state)
  assets/sprites/rail/slot{i}_v{v}_w{N}.png, key_v{v}_w{N}.png, crane_w{N}.png   (N = 1, 2, 4, 5)
  every sprite: premultiplied-alpha PNG + <name>.json (pixel offset on the high plate); sprites/rail/sprites.json index
  assets/manifest.json
Determinism: Cycles CPU with a fixed thread count and seed (lib3d.render_setup); same command -> same bytes.
"""
import hashlib
import json
import math
import os
import sys
import time

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(os.path.dirname(HERE))
sys.path.insert(0, HERE)

SIZES = {'high': (3200, 1440), 'mid': (2400, 1080), 'low': (1600, 720)}
BLUR_W = {'high': 800, 'mid': 600, 'low': 400}
SLOTS = 6
VALUES = range(1, 9)
KEY_SLOT = 3
KEY_Z = 5.05
SEED = 0
SCRIPTS = ['tools/art/lib3d.py', 'tools/art/railyard.py', 'tools/art/build_rail.py']
UI_SCRIPTS = ['tools/art/lib3d.py', 'tools/art/ui_kit.py', 'tools/art/gate/ui_gate.py', 'tools/art/ui_assets.py']


class P:
    root = REPO

    @classmethod
    def plates(cls):
        return os.path.join(cls.root, 'assets', 'plates', 'rail')

    @classmethod
    def sprites(cls):
        return os.path.join(cls.root, 'assets', 'sprites', 'rail')

    @classmethod
    def work(cls):
        return os.path.join(cls.root, 'build', 'art', 'rail')


def _args(argv=None):
    import argparse
    ap = argparse.ArgumentParser()
    ap.add_argument('--only', default='all')
    ap.add_argument('--worlds', default='1,2,3,4,5')
    ap.add_argument('--samples', type=int, default=40)
    ap.add_argument('--sprite-samples', type=int, default=32)
    ap.add_argument('--w', type=int, default=3200)
    ap.add_argument('--h', type=int, default=1440)
    ap.add_argument('--root', default=REPO)
    ap.add_argument('--force', action='store_true', help='re-render sprites that already exist')
    ap.add_argument('--tiles', type=int, default=0, help='plate render strips (lib3d.TILES); more strips = less denoiser memory')
    ap.add_argument('--limit', type=int, default=0, help='render only the first N missing sprites per world (tests)')
    if argv is None:
        argv = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else sys.argv[1:]
    return ap.parse_args(argv)


def _project(points):
    """World points -> pixel coordinates (x right, y down) on the current render size."""
    import bpy
    from bpy_extras.object_utils import world_to_camera_view
    from mathutils import Vector
    sc = bpy.context.scene
    bpy.context.view_layer.update()
    cam = sc.camera
    w, h = sc.render.resolution_x, sc.render.resolution_y
    out = []
    for p in points:
        c = world_to_camera_view(sc, cam, Vector(p))
        out.append((c.x * w, (1.0 - c.y) * h))
    return out


def _anchors(world, w, h):
    import railyard as R
    design_x0 = (w - h * 16 / 9) / 2
    scale = 1600.0 / (h * 16 / 9)
    slots = []
    for i in range(1, SLOTS + 1):
        x = R.slot_x(i, SLOTS)
        (bx, by), (tx, ty), (ix, iy) = _project([(x, -1.25, R.DECK_Z), (x, -1.25, R.DECK_Z + 2.59), (x, -2.2, 0.55)])
        slots.append(dict(slot=i, base=[round(bx, 1), round(by, 1)], top=[round(tx, 1), round(ty, 1)],
                          index_label=[round(ix, 1), round(iy, 1)],
                          design_base=[round((bx - design_x0) * scale, 1), round(by * scale, 1)]))
    (kx, ky), = _project([(R.slot_x(KEY_SLOT, SLOTS), -1.25, KEY_Z)])
    return dict(plate='rail_game_w%d' % world, world=world, size=[w, h],
                design_view=dict(x0=round(design_x0, 1), width=round(h * 16 / 9, 1), scale=round(scale, 5)),
                slots=slots, key=dict(slot=KEY_SLOT, base=[round(kx, 1), round(ky, 1)], slot_dx_px=round(slots[1]['base'][0] - slots[0]['base'][0], 1)))


def _save_jpeg_set(src_png, world):
    from PIL import Image, ImageFilter
    im = Image.open(src_png).convert('RGB')
    for level, size in SIZES.items():
        r = im if im.size == size else im.resize(size, Image.LANCZOS)
        r.save(os.path.join(P.plates(), 'rail_game_w%d_%s.jpg' % (world, level)), quality=85, progressive=True, optimize=True)
        bw = BLUR_W[level]
        b = im.resize((bw, round(bw * size[1] / size[0])), Image.LANCZOS).filter(ImageFilter.GaussianBlur(radius=bw / 160.0))
        b.save(os.path.join(P.plates(), 'rail_game_w%d_%s_blur.jpg' % (world, level)), quality=80, progressive=True, optimize=True)
    am = Image.open(src_png[:-4] + '_alpha.png').convert('RGBA')
    am.resize(SIZES['low'], Image.NEAREST).split()[3].save(os.path.join(P.plates(), 'rail_game_w%d_alpha.png' % world), optimize=True)
    cw = im.size[1] * 16 // 9
    x0 = (im.size[0] - cw) // 2
    im.crop((x0, 0, x0 + cw, im.size[1])).resize((1600, 900), Image.LANCZOS).save(os.path.join(P.work(), 'rail_game_w%d_16x9.png' % world))
    am.crop((x0, 0, x0 + cw, am.size[1])).resize((1600, 900), Image.NEAREST).save(os.path.join(P.work(), 'rail_game_w%d_16x9_alpha.png' % world))


def plates(args):
    import lib3d as L
    import railyard as R
    times = {}
    for world in [int(w) for w in args.worlds.split(',')]:
        t = time.time()
        R.build([None] * SLOTS, cam='game', world=world)
        L.render_setup(args.w, args.h, args.samples, exposure=R.WORLDS[world]['exposure'])
        L.plate_camera()
        png = os.path.join(P.work(), 'rail_game_w%d.png' % world)
        L.render_with_mask(png)
        with open(os.path.join(P.plates(), 'rail_game_w%d.anchors.json' % world), 'w', encoding='utf-8') as f:
            json.dump(_anchors(world, args.w, args.h), f, indent=1)
        _save_jpeg_set(png, world)
        times[world] = round(time.time() - t, 1)
        print('PLATE', world, times[world], 's', flush=True)
    return times


# ---------------------------------------------------------------- sprites

def _new_objects(before):
    import bpy
    return [o for o in bpy.data.objects if o.name not in before]


def _light_dir(world):
    import railyard as R
    el, az = R.WORLDS[world]['sun'][:2]
    e, a = math.radians(el), math.radians(az)
    return (-math.cos(e) * math.sin(a), math.cos(e) * math.cos(a), -math.sin(e))


def _box_points(x, z, world, y=0.0, W=3.0, D=2.44, H=2.59, floor=None, shadow=True):
    pts = []
    for dx in (-W / 2 - 0.15, W / 2 + 0.15):
        for dy in (-D / 2 - 0.2, D / 2 + 0.2):
            for zz in (z - 0.15, z + H + 0.1):
                pts.append((x + dx, y + dy, zz))
    if shadow and world in (2, 3):            # sun shadow footprint on the deck / ground (clamped to 4 m)
        d = _light_dir(world)
        fz = z if floor is None else floor
        for dx in (-W / 2, W / 2):
            for dy in (-D / 2, D / 2):
                t = (z + H - fz) / -d[2]
                k = min(1.0, 4.0 / max(1e-6, t * math.hypot(d[0], d[1])))
                pts.append((x + dx + d[0] * t * k, y + dy + d[1] * t * k, z + H + d[2] * t * k))
    return pts


def _crop(points, margin=10):
    import bpy
    sc = bpy.context.scene
    w, h = sc.render.resolution_x, sc.render.resolution_y
    pts = _project(points)
    x0 = max(0, int(min(p[0] for p in pts)) - margin)
    x1 = min(w, int(max(p[0] for p in pts)) + margin)
    y0 = max(0, int(min(p[1] for p in pts)) - margin)
    y1 = min(h, int(max(p[1] for p in pts)) + margin + 6)
    return x0, y0, x1, y1


def _fog(world):
    """Aerial-perspective term for sprites (the plate already contains it): transmittance per metre and in-scatter
    colour sampled from the plate where the haze is saturated (far horizon seen through the yard gap)."""
    import railyard as R
    from PIL import Image
    im = Image.open(os.path.join(P.plates(), 'rail_game_w%d_high.jpg' % world)).convert('RGB')
    (fx, fy), = _project([(-110.0, 250.0, 8.6)])
    import bpy
    sx, sy = im.size[0] / bpy.context.scene.render.resolution_x, im.size[1] / bpy.context.scene.render.resolution_y
    fx, fy = int(fx * sx), int(fy * sy)
    r = max(2, int(6 * sx))
    reg = im.crop((fx - r, fy - r, fx + r + 1, fy + r + 1)).resize((1, 1), Image.BOX).getpixel((0, 0))
    return R.WORLDS[world]['haze'], tuple(c / 255.0 for c in reg)


def _finish_sprite(png, x0, y0, plate_size, world, dist, fog):
    import numpy as np
    from PIL import Image
    a = np.asarray(Image.open(png).convert('RGBA')).astype(np.float64) / 255.0
    alpha = a[..., 3:4]
    dens, F = fog
    T = math.exp(-dens * dist)
    prem = a[..., :3] * alpha * T + alpha * np.array(F) * (1.0 - T)
    out = np.concatenate([np.minimum(prem, alpha), alpha], axis=-1)
    out = np.round(out * 255).astype(np.uint8)
    out[out[..., 3] == 0] = 0
    Image.fromarray(out, 'RGBA').save(png, optimize=True)
    meta = dict(file=os.path.basename(png), world=world, offset=[x0, y0], size=[int(out.shape[1]), int(out.shape[0])], plate_size=list(plate_size),
                premultiplied=True, fog_transmittance=round(T, 4))
    with open(png[:-4] + '.json', 'w', encoding='utf-8') as f:
        json.dump(meta, f, indent=1)
    return meta


def _sprite_name(base, world):
    return base + ('' if world == 3 else '_w%d' % world) + '.png'


def sprites(args):
    import bpy
    import lib3d as L
    import railyard as R
    from mathutils import Vector
    index = []
    times = {}
    for world in [int(w) for w in args.worlds.split(',')]:
        t_world = time.time()
        jobs = []
        for i in range(1, SLOTS + 1):
            for v in VALUES:
                jobs.append(('slot', i, v, _sprite_name('slot%d_v%d' % (i, v), world)))
        for v in VALUES:
            jobs.append(('key', KEY_SLOT, v, _sprite_name('key_v%d' % v, world)))
        jobs.append(('crane', KEY_SLOT, 0, _sprite_name('crane', world)))
        todo = [j for j in jobs if args.force or not (os.path.exists(os.path.join(P.sprites(), j[3])) and os.path.exists(os.path.join(P.sprites(), j[3][:-4] + '.json')))]
        if args.limit:
            todo = todo[:args.limit]
        if not todo:
            for j in jobs:
                with open(os.path.join(P.sprites(), j[3][:-4] + '.json'), encoding='utf-8') as f:
                    index.append(dict(json.load(f), kind=j[0], slot=j[1], value=j[2]))
            continue
        mats = R.build([None] * SLOTS, cam='game', world=world)
        base_objs = set(o.name for o in bpy.data.objects)
        groups = {}
        for kind, i, v, _ in jobs:
            before = set(o.name for o in bpy.data.objects)
            if kind == 'slot':
                R.container(R.slot_x(i, SLOTS), 0, R.DECK_Z, v, mats, name='s%d_%d_' % (i, v))
            elif kind == 'key':
                R.container(R.slot_x(KEY_SLOT, SLOTS), 0, KEY_Z, v, mats, name='k%d_' % v, rust=0.06)
            else:
                R.crane(R.slot_x(KEY_SLOT, SLOTS), mats, None, hook_z=KEY_Z, prefix='crane_')
            groups[(kind, i, v)] = _new_objects(before)
        L.render_setup(args.w, args.h, args.sprite_samples, exposure=R.WORLDS[world]['exposure'])
        L.plate_camera()
        sc = bpy.context.scene
        # no persistent data: re-using the BVH across hide_render toggles made sprites differ between identical runs
        sc.render.use_persistent_data = False
        sc.render.film_transparent = True
        sc.render.image_settings.color_mode = 'RGBA'
        for o in sc.objects:
            if o.name in base_objs:
                if o.get('sky_layer'):
                    o.hide_render = True
                elif o.type in ('MESH', 'FONT', 'CURVE'):
                    o.is_shadow_catcher = True
            else:
                o.hide_render = True
        fog = _fog(world)
        cam = Vector(sc.camera.location)
        for kind, i, v, fname in jobs:
            out = os.path.join(P.sprites(), fname)
            if (kind, i, v, fname) not in todo:
                if os.path.exists(out[:-4] + '.json'):
                    with open(out[:-4] + '.json', encoding='utf-8') as f:
                        index.append(dict(json.load(f), kind=kind, slot=i, value=v))
                continue
            t = time.time()
            objs = groups[(kind, i, v)]
            x = R.slot_x(i, SLOTS)
            if kind == 'slot':
                pts, centre = _box_points(x, R.DECK_Z, world), (x, 0, R.DECK_Z + 1.3)
            elif kind == 'key':
                # the key travels between slots under the drawn rig: bare box, no crane parts, no ground shadow
                pts, centre = _box_points(x, KEY_Z, world, shadow=False), (x, 0, KEY_Z + 1.3)
            else:
                pts = [(x + dx, dy, z) for dx in (-2.0, 2.0) for dy in (-4.6, 4.6) for z in (0.0, 10.7)]
                centre = (x, -3.9, 5.0)
            for o in objs:
                o.hide_render = False
                o.is_shadow_catcher = False
            x0, y0, x1, y1 = _crop(pts)
            w, h = sc.render.resolution_x, sc.render.resolution_y
            L.set_border(x0, y0, x1, y1)
            L.render(out)
            for o in objs:
                o.hide_render = True
            dist = (Vector(centre) - cam).length
            meta = _finish_sprite(out, x0, y0, (w, h), world, dist, fog)
            if meta['size'] != [x1 - x0, y1 - y0]:
                print('WARN sprite size', fname, meta['size'], [x1 - x0, y1 - y0], flush=True)
            index.append(dict(meta, kind=kind, slot=i, value=v))
            print('SPRITE', world, kind, i, v, round(time.time() - t, 1), 's', flush=True)
        times[world] = round(time.time() - t_world, 1)
        print('SPRITES_WORLD', world, times[world], 's', flush=True)
    index.sort(key=lambda e: (e['world'], e['kind'], e['slot'], e['value']))
    with open(os.path.join(P.sprites(), 'sprites.json'), 'w', encoding='utf-8') as f:
        json.dump(dict(plate_size=list(SIZES['high']), premultiplied=True, key_slot=KEY_SLOT,
                       note='offsets are pixels on the high plate (3200x1440); scale by plate_width/3200 for mid/low',
                       sprites=index), f, indent=1)
    return times


# ---------------------------------------------------------------- manifest

def _sha(path):
    h = hashlib.sha256()
    with open(path, 'rb') as f:
        for chunk in iter(lambda: f.read(1 << 20), b''):
            h.update(chunk)
    return h.hexdigest()


def _scripts_hash(scripts):
    h = hashlib.sha256()
    for s in scripts:
        p = os.path.join(REPO, s)
        if os.path.exists(p):
            h.update(s.encode('utf-8') + b'\0' + open(p, 'rb').read())
    return h.hexdigest()


def manifest():
    import lib3d as L
    rail_hash = _scripts_hash(SCRIPTS)
    ui_hash = _scripts_hash(UI_SCRIPTS)
    entries = []
    for base in ('assets/plates', 'assets/sprites', 'assets/ui'):
        d = os.path.join(P.root, base)
        if not os.path.isdir(d):
            continue
        for dirpath, _, files in os.walk(d):
            for fn in sorted(files):
                p = os.path.join(dirpath, fn)
                rel = os.path.relpath(p, os.path.join(P.root, 'assets')).replace('\\', '/')
                ui = rel.startswith('ui/')
                entries.append(dict(path=rel, bytes=os.path.getsize(p), sha256=_sha(p),
                                    generator='+'.join(UI_SCRIPTS if ui else SCRIPTS),
                                    script_sha256=ui_hash if ui else rail_hash, seed=SEED))
    entries.sort(key=lambda e: e['path'])
    with open(os.path.join(P.root, 'assets', 'manifest.json'), 'w', encoding='utf-8') as f:
        json.dump(dict(version=2, renderer='Blender 5.0.1 Cycles CPU, %d threads, seed %d, OpenImageDenoise, AgX' % (L.RENDER_THREADS, SEED),
                       files=entries), f, indent=1)
    print('MANIFEST', len(entries), 'files')


def main(argv=None):
    a = _args(argv)
    if a.tiles:
        import lib3d as L
        L.TILES = a.tiles
    P.root = os.path.abspath(a.root)
    for d in (P.plates(), P.sprites(), P.work()):
        os.makedirs(d, exist_ok=True)
    tp = os.path.join(P.root, 'build', 'art', 'times.json')
    times = json.load(open(tp, encoding='utf-8')) if os.path.exists(tp) else {}
    if a.only in ('plates', 'all'):
        t = plates(a)
        print('PLATE_TIMES', json.dumps(t))
        times.setdefault('plates', {}).update({str(k): v for k, v in t.items()})
        times['samples'] = a.samples
    if a.only in ('sprites', 'all'):
        t = sprites(a)
        print('SPRITE_TIMES', json.dumps(t))
        times.setdefault('sprites', {}).update({str(k): v for k, v in t.items()})
        times['sprite_samples'] = a.sprite_samples
    with open(tp, 'w', encoding='utf-8') as f:
        json.dump(times, f, indent=1)
    if a.only in ('manifest', 'all'):
        manifest()


if __name__ == '__main__':
    main()
