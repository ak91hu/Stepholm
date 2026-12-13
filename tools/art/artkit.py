"""Shared render pipeline for the S2-S4 sectors (build_all.py): resumable tiled plate renders, plate JPEG sets,
anchors projection, sprite rendering (shadow catcher / light-only emission) with premultiplied alpha.

bpy is imported lazily: the orchestrator and the gates import this module without Blender.
"""
import develop
import hashlib
import json
import math
import os
import time

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(os.path.dirname(HERE))
SIZES = {'high': (3200, 1440), 'mid': (2400, 1080), 'low': (1600, 720)}
BLUR_W = {'high': 800, 'mid': 600, 'low': 400}
SEED = 0


def stamp():
    return time.strftime('%H:%M:%S')


def log(*a):
    print('[%s]' % stamp(), *a, flush=True)


def sha_file(path):
    h = hashlib.sha256()
    with open(path, 'rb') as f:
        for chunk in iter(lambda: f.read(1 << 20), b''):
            h.update(chunk)
    return h.hexdigest()


def scripts_hash(scripts):
    h = hashlib.sha256()
    for s in scripts:
        p = os.path.join(REPO, s)
        if os.path.exists(p):
            with open(p, 'rb') as f:
                h.update(s.encode('utf-8') + b'\0' + f.read().replace(b'\r\n', b'\n'))
    return h.hexdigest()


def scripts_hash_raw(scripts):
    """build_rail.py's hash (raw bytes): stamps the S1 rail and UI assets."""
    h = hashlib.sha256()
    for s in scripts:
        p = os.path.join(REPO, s)
        if os.path.exists(p):
            with open(p, 'rb') as f:
                h.update(s.encode('utf-8') + b'\0' + f.read())
    return h.hexdigest()


def renderer():
    import re
    with open(os.path.join(HERE, 'lib3d.py'), encoding='utf-8') as f:
        threads = re.search(r'RENDER_THREADS = (\d+)', f.read()).group(1)
    return 'Blender 5.0.1 Cycles CPU, %s threads, seed %d, OpenImageDenoise, AgX' % (threads, SEED)


def sprite_file(base, world, base_world=3):
    """Sprite naming as build_rail: the base world has no suffix; world 0 = world-less sector (map)."""
    return base + ('' if world in (0, base_world) else '_w%d' % world) + '.png'


# ---------------------------------------------------------------- projection and anchors

def project(points):
    """World points -> pixel coordinates (x right, y down) on the current render size."""
    import bpy
    from bpy_extras.object_utils import world_to_camera_view
    from mathutils import Vector
    sc = bpy.context.scene
    bpy.context.view_layer.update()
    w, h = sc.render.resolution_x, sc.render.resolution_y
    out = []
    for p in points:
        c = world_to_camera_view(sc, sc.camera, Vector(p))
        out.append((c.x * w, (1.0 - c.y) * h))
    return out


def design(px, w, h):
    """Plate pixel -> 1600 x 900 design view (16:9 middle of the 20:9 plate), y down."""
    x0 = (w - h * 16 / 9) / 2
    s = 900.0 / h
    return [round((px[0] - x0) * s, 1), round(px[1] * s, 1)]


def pt(p):
    return [round(p[0], 1), round(p[1], 1)]


def view_meta(w, h):
    x0 = (w - h * 16 / 9) / 2
    return dict(x0=round(x0, 1), width=round(h * 16 / 9, 1), scale=round(1600.0 / (h * 16 / 9), 5))


# ---------------------------------------------------------------- plates

def set_border(x0, y0, x1, y1):
    import lib3d as L
    L.set_border(x0, y0, x1, y1)


def clear_border():
    import bpy
    sc = bpy.context.scene
    sc.render.use_border = False
    sc.render.use_crop_to_border = False


def render_tiled_cached(path, tiles, cache_dir, key, overlap=48, on_tile=None):
    """Full-frame render in vertical strips (as lib3d.render_tiled), but every finished strip is kept in cache_dir
    under a key-stamped name, so an interrupted plate resumes at the next strip."""
    import bpy
    import lib3d as L
    import numpy as np
    from PIL import Image
    sc = bpy.context.scene
    w, h = sc.render.resolution_x, sc.render.resolution_y
    os.makedirs(cache_dir, exist_ok=True)
    keep = (sc.render.use_border, sc.render.use_crop_to_border, sc.render.use_persistent_data)
    sc.render.use_persistent_data = True
    acc = np.zeros((h, w, 4))
    wsum = np.zeros((h, w, 1))
    base = os.path.splitext(os.path.basename(path))[0]
    for i in range(tiles):
        a, b = round(i * w / tiles), round((i + 1) * w / tiles)
        x0, x1 = (max(0, a - overlap), min(w, b + overlap)) if tiles > 1 else (0, w)
        tp = os.path.join(cache_dir, '%s_%s_t%dof%d.png' % (base, key[:12], i + 1, tiles))
        if os.path.exists(tp):
            log('TILE', base, '%d/%d' % (i + 1, tiles), 'cached')
        else:
            t = time.time()
            L.set_border(x0, 0, x1, h)
            tmp = tp[:-4] + '.part.png'
            L.render(tmp)
            os.replace(tmp, tp)
            log('TILE', base, '%d/%d' % (i + 1, tiles), round(time.time() - t, 1), 's')
            if on_tile:
                on_tile(i + 1, tiles, time.time() - t)
        im = np.asarray(Image.open(tp).convert('RGBA')).astype(np.float64)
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
    Image.fromarray(out[..., :3], 'RGB').save(path)
    sc.render.use_border, sc.render.use_crop_to_border, sc.render.use_persistent_data = keep
    clear_border()


def render_mask(path):
    """1-sample transparent-film pass: alpha = sky mask (sky_layer objects belong to the sky), as lib3d.render_with_mask."""
    import bpy
    import lib3d as L
    sc = bpy.context.scene
    keep = (sc.cycles.samples, sc.cycles.use_denoising, sc.render.film_transparent, sc.render.image_settings.color_mode)
    sc.cycles.samples, sc.cycles.use_denoising, sc.render.film_transparent = 1, False, True
    sc.render.image_settings.color_mode = 'RGBA'
    sky_layer = [o for o in sc.objects if o.get('sky_layer') and not o.hide_render]
    for o in sky_layer:
        o.hide_render = True
    clear_border()
    L.render(path)
    for o in sky_layer:
        o.hide_render = False
    sc.cycles.samples, sc.cycles.use_denoising, sc.render.film_transparent, sc.render.image_settings.color_mode = keep


def save_plate_set(src_png, alpha_png, plate_dir, work_dir, name):
    """JPEG q85 progressive in 3 sizes, blurred q80 versions, low-res sky alpha, and the 1600 x 900 16:9 gate view."""
    from PIL import Image, ImageFilter
    im = develop.plate(Image.open(src_png).convert('RGB'), name)
    outs = []
    for level, size in SIZES.items():
        r = im if im.size == size else im.resize(size, Image.LANCZOS)
        p = os.path.join(plate_dir, '%s_%s.jpg' % (name, level))
        r.save(p, quality=85, progressive=True, optimize=True)
        bw = BLUR_W[level]
        b = im.resize((bw, round(bw * size[1] / size[0])), Image.LANCZOS).filter(ImageFilter.GaussianBlur(radius=bw / 160.0))
        pb = os.path.join(plate_dir, '%s_%s_blur.jpg' % (name, level))
        b.save(pb, quality=80, progressive=True, optimize=True)
        outs += [p, pb]
    am = Image.open(alpha_png).convert('RGBA')
    pa = os.path.join(plate_dir, '%s_alpha.png' % name)
    am.resize(SIZES['low'], Image.NEAREST).split()[3].save(pa, optimize=True)
    outs.append(pa)
    cw = im.size[1] * 16 // 9
    x0 = (im.size[0] - cw) // 2
    im.crop((x0, 0, x0 + cw, im.size[1])).resize((1600, 900), Image.LANCZOS).save(os.path.join(work_dir, '%s_16x9.png' % name))
    am.crop((x0, 0, x0 + cw, am.size[1])).resize((1600, 900), Image.NEAREST).save(os.path.join(work_dir, '%s_16x9_alpha.png' % name))
    return outs


# ---------------------------------------------------------------- sprites

def new_objects(before):
    import bpy
    return [o for o in bpy.data.objects if o.name not in before]


def crop(points, margin=10):
    import bpy
    sc = bpy.context.scene
    w, h = sc.render.resolution_x, sc.render.resolution_y
    ps = project(points)
    x0 = max(0, int(min(p[0] for p in ps)) - margin)
    x1 = min(w, int(max(p[0] for p in ps)) + margin)
    y0 = max(0, int(min(p[1] for p in ps)) - margin)
    y1 = min(h, int(max(p[1] for p in ps)) + margin + 6)
    return x0, y0, max(x1, x0 + 2), max(y1, y0 + 2)


def box_points(c, half, extra=()):
    """Corners of an axis-aligned box (centre, half extents) plus extra points (shadow footprint)."""
    cx, cy, cz = c
    hx, hy, hz = half
    pts = [(cx + sx * hx, cy + sy * hy, cz + sz * hz) for sx in (-1, 1) for sy in (-1, 1) for sz in (-1, 1)]
    return pts + list(extra)


def shadow_points(c, half, light_dir, floor_z, reach=4.0):
    """Footprint of a box's shadow on a floor plane for a directional light (clamped to reach metres)."""
    cx, cy, cz = c
    hx, hy, hz = half
    d = light_dir
    if d[2] >= -1e-3:
        return []
    out = []
    top = cz + hz
    t = (top - floor_z) / -d[2]
    k = min(1.0, reach / max(1e-6, t * math.hypot(d[0], d[1])))
    for sx in (-1, 1):
        for sy in (-1, 1):
            out.append((cx + sx * hx + d[0] * t * k, cy + sy * hy + d[1] * t * k, top + d[2] * t * k))
    return out


def sample_plate_colour(plate_png, point, radius=6):
    """Mean colour (0..1) of the plate around a projected world point (aerial-perspective in-scatter for sprites)."""
    import bpy
    from PIL import Image
    im = Image.open(plate_png).convert('RGB')
    (fx, fy), = project([point])
    sc = bpy.context.scene
    sx, sy = im.size[0] / sc.render.resolution_x, im.size[1] / sc.render.resolution_y
    fx, fy = int(fx * sx), int(fy * sy)
    r = max(2, int(radius * sx))
    reg = im.crop((fx - r, fy - r, fx + r + 1, fy + r + 1)).resize((1, 1), Image.BOX).getpixel((0, 0))
    return tuple(c / 255.0 for c in reg)


def finish_sprite(png, x0, y0, plate_size, meta_extra, fog=None, dist=0.0, additive=False):
    """Premultiply (alpha sprites) with an optional aerial-perspective term, zero the RGB of transparent pixels,
    write <name>.json (offset on the plate, size, flags). Additive (emission) sprites keep RGB, alpha = 255."""
    import numpy as np
    from PIL import Image
    a = np.asarray(Image.open(png).convert('RGBA')).astype(np.float64) / 255.0
    if additive:
        rgb = a[..., :3]
        out = np.concatenate([rgb, np.ones_like(rgb[..., :1])], axis=-1)
        out = np.round(out * 255).astype(np.uint8)
        T = 1.0
    else:
        alpha = a[..., 3:4]
        T = 1.0
        prem = a[..., :3] * alpha
        if fog is not None:
            dens, F = fog
            T = math.exp(-dens * dist)
            prem = prem * T + alpha * np.array(F) * (1.0 - T)
        out = np.concatenate([np.minimum(prem, alpha), alpha], axis=-1)
        out = np.round(out * 255).astype(np.uint8)
        out[out[..., 3] == 0] = 0
    Image.fromarray(out, 'RGBA').save(png, optimize=True)
    meta = dict(file=os.path.basename(png), offset=[x0, y0], size=[int(out.shape[1]), int(out.shape[0])],
                plate_size=list(plate_size), premultiplied=not additive, blend='additive' if additive else 'premultiplied',
                fog_transmittance=round(T, 4))
    meta.update(meta_extra)
    if 'world' in meta:
        develop.sprite(png, meta, '%s_w%d' % (os.path.basename(os.path.dirname(png)), meta['world']))
    with open(png[:-4] + '.json', 'w', encoding='utf-8') as f:
        json.dump(meta, f, indent=1)
    return meta
