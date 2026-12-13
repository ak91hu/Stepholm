"""Combined, resumable full-quality art build for Sprints 2-4 (A2 rail menu / sort variant / sector map, A3 dispatch,
A4 warehouse and post office). One command renders every plate (5 world states), every sprite, the sprite indexes, the
manifest and (with --gates) the photoreal gates. Decision record: docs/decisions/0010-combined-render-s2-s4.md.

Usage (bpy 5.0.1, Python 3.11; run from the repository root):
  python tools/art/build_all.py -- [--only s2,s3,s4 | rail_menu,map,...] [--phase plates,sprites,manifest,gates]
                                   [--tiles 6] [--samples 40] [--sprite-samples 32] [--w 3200] [--h 1440]
                                   [--worlds 1,2,3,4,5] [--limit N] [--root DIR] [--no-gates] [--plan]
Resume: every finished plate strip, plate and sprite is kept (build/art/<dir>/tiles, build/art/state, assets/...); a restart
skips them when the scene scripts' hash and the render settings match. Each sector-world job runs in its own child process
(memory is returned to the OS between jobs). Progress lines carry timestamps and the ETA; per-asset seconds go to
build/art/times.json ("items"). Gates afterwards (or alone): python tools/art/gate/gate_s2s4.py
"""
import json
import os
import subprocess
import sys
import time

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(os.path.dirname(HERE))
sys.path.insert(0, HERE)
import artkit as K  # noqa: E402
import sectors as SEC  # noqa: E402


class P:
    root = REPO

    @classmethod
    def plates(cls, sector):
        return os.path.join(cls.root, 'assets', 'plates', SEC.SECTORS[sector]['plate_dir'])

    @classmethod
    def sprites(cls, sector):
        return os.path.join(cls.root, 'assets', 'sprites', SEC.SECTORS[sector]['sprite_dir'])

    @classmethod
    def work(cls, sector):
        return os.path.join(cls.root, 'build', 'art', SEC.SECTORS[sector]['plate_dir'])

    @classmethod
    def state(cls):
        return os.path.join(cls.root, 'build', 'art', 'state')

    @classmethod
    def times(cls):
        return os.path.join(cls.root, 'build', 'art', 'times.json')


def _args(argv=None):
    import argparse
    ap = argparse.ArgumentParser()
    ap.add_argument('--only', default='s2,s3,s4')
    ap.add_argument('--phase', default='plates,sprites,manifest,gates')
    ap.add_argument('--samples', type=int, default=40)
    ap.add_argument('--sprite-samples', type=int, default=32)
    ap.add_argument('--w', type=int, default=3200)
    ap.add_argument('--h', type=int, default=1440)
    ap.add_argument('--tiles', type=int, default=6)
    ap.add_argument('--worlds', default='')
    ap.add_argument('--limit', type=int, default=0, help='render at most N missing sprites per sector-world job (tests)')
    ap.add_argument('--root', default=REPO)
    ap.add_argument('--no-gates', action='store_true')
    ap.add_argument('--plan', action='store_true', help='print the pending jobs and the ETA, render nothing')
    ap.add_argument('--child', default='')
    if argv is None:
        argv = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else sys.argv[1:]
    return ap.parse_args(argv)


def _sectors(only):
    out = []
    for tok in only.split(','):
        tok = tok.strip()
        if tok.startswith('s') and tok[1:].isdigit():
            out += SEC.SPRINT_SECTORS[int(tok[1:])]
        elif tok in SEC.SECTORS:
            out.append(tok)
    return [s for s in SEC.ORDER if s in out]


def _hash(sector):
    return K.scripts_hash(SEC.SECTORS[sector]['scripts'])


def _render_key(a, sprite=False):
    return dict(w=a.w, h=a.h, samples=a.sprite_samples if sprite else a.samples)


def _plate_outputs(sector, pid):
    d = P.plates(sector)
    out = [os.path.join(d, '%s_%s.jpg' % (pid, lv)) for lv in K.SIZES] + [os.path.join(d, '%s_%s_blur.jpg' % (pid, lv)) for lv in K.SIZES]
    return out + [os.path.join(d, '%s_alpha.png' % pid), os.path.join(d, '%s.anchors.json' % pid)]


def plate_done(sector, world, a, h=None):
    pid = SEC.plate_id(sector, world)
    sp = os.path.join(P.state(), pid + '.json')
    if not os.path.exists(sp):
        return False
    st = json.load(open(sp, encoding='utf-8'))
    if st.get('script_sha256') != (h or _hash(sector)) or st.get('render') != _render_key(a):
        return False
    return all(os.path.exists(p) for p in _plate_outputs(sector, pid))


def sprite_base_world(sector):
    return 0 if SEC.SECTORS[sector]['worlds'] == [0] else 3


def sprite_path(sector, name, world):
    return os.path.join(P.sprites(sector), K.sprite_file(name, world, sprite_base_world(sector)))


def sprite_done(sector, spec, world, a, h):
    p = sprite_path(sector, spec['name'], world)
    j = p[:-4] + '.json'
    if not (os.path.exists(p) and os.path.exists(j)):
        return False
    try:
        m = json.load(open(j, encoding='utf-8'))
    except ValueError:
        return False
    return m.get('script_sha256') == h and m.get('render') == _render_key(a, True)


def jobs(a, secs):
    out = []
    worlds = [int(x) for x in a.worlds.split(',')] if a.worlds else None
    for s in secs:
        cfg = SEC.SECTORS[s]
        h = _hash(s)
        for w in cfg['worlds']:
            if worlds is None or w in worlds or w == 0:
                out.append(dict(kind='plate', sector=s, world=w, hash=h))
        if cfg.get('sprite_dir'):
            for w in SEC.sprite_worlds(s):
                if worlds is None or w in worlds or w == 0:
                    out.append(dict(kind='sprites', sector=s, world=w, hash=h))
    return out


def pending(job, a):
    if job['kind'] == 'plate':
        return 0 if plate_done(job['sector'], job['world'], a, job['hash']) else 1
    specs = SEC.sprite_specs(job['sector'])
    n = sum(1 for sp in specs if not sprite_done(job['sector'], sp, job['world'], a, job['hash']))
    return min(n, a.limit) if a.limit else n


def estimate(job, n, a):
    cfg = SEC.SECTORS[job['sector']]
    if job['kind'] == 'plate':
        return cfg['est_plate'][job['world']] * (a.w * a.h * a.samples) / (3200 * 1440 * 40) if n else 0
    k = max(0.2, (a.w * a.h) / (3200 * 1440)) * max(0.25, a.sprite_samples / 32)
    return n * cfg['est_sprite'] * k


def _fmt(sec):
    sec = int(sec)
    return '%dh%02dm' % (sec // 3600, sec % 3600 // 60)


def times_update(items):
    tp = P.times()
    os.makedirs(os.path.dirname(tp), exist_ok=True)
    t = json.load(open(tp, encoding='utf-8')) if os.path.exists(tp) else {}
    t.setdefault('items', {}).update(items)
    tmp = tp + '.tmp'
    with open(tmp, 'w', encoding='utf-8') as f:
        json.dump(t, f, indent=1, sort_keys=True)
    os.replace(tmp, tp)


# ---------------------------------------------------------------- child: one plate or one sector-world sprite job (bpy)

def _module(sector):
    import importlib
    return importlib.import_module(SEC.SECTORS[sector]['module'])


def child_plate(job, a):
    import bpy  # noqa: F401
    import lib3d as L
    sector, world = job['sector'], job['world']
    cfg = SEC.SECTORS[sector]
    pid = SEC.plate_id(sector, world)
    for d in (P.plates(sector), P.work(sector), P.state()):
        os.makedirs(d, exist_ok=True)
    t0 = time.time()
    mod = _module(sector)
    K.log('PLATE_BUILD', pid)
    ctx = mod.build(world, cfg['variant'])
    L.render_setup(a.w, a.h, a.samples, exposure=mod.exposure(world))
    L.plate_camera()
    png = os.path.join(P.work(sector), pid + '.png')
    est = cfg['est_plate'][world] * (a.w * a.h * a.samples) / (3200 * 1440 * 40)

    def on_tile(i, n, dt):
        K.log('PLATE_PROGRESS', pid, '%d/%d strips' % (i, n), 'plate ETA %s' % _fmt(max(0.0, est - (time.time() - t0))))
    K.render_tiled_cached(png, a.tiles, os.path.join(P.work(sector), 'tiles'), job['hash'] + '_%dx%d_%d' % (a.w, a.h, a.samples), on_tile=on_tile)
    alpha = png[:-4] + '_alpha.png'
    K.render_mask(alpha)
    anc = mod.anchors(ctx, a.w, a.h)
    with open(os.path.join(P.plates(sector), pid + '.anchors.json'), 'w', encoding='utf-8') as f:
        json.dump(anc, f, indent=1)
    K.save_plate_set(png, alpha, P.plates(sector), P.work(sector), pid)
    dt = round(time.time() - t0, 1)
    with open(os.path.join(P.state(), pid + '.json'), 'w', encoding='utf-8') as f:
        json.dump(dict(plate=pid, sector=sector, world=world, script_sha256=job['hash'], render=_render_key(a), seconds=dt, tiles=a.tiles), f, indent=1)
    times_update({'plate/' + pid: dt})
    K.log('PLATE_DONE', pid, dt, 's')


def _emissive(o):
    for sl in getattr(o, 'material_slots', []):
        m = sl.material
        if m and m.use_nodes:
            for n in m.node_tree.nodes:
                if n.type == 'BSDF_PRINCIPLED' and (n.inputs['Emission Strength'].default_value > 0 and not n.inputs['Emission Strength'].is_linked):
                    if sum(n.inputs['Emission Color'].default_value[:3]) > 0:
                        return True
                if n.type == 'EMISSION':
                    return True
    return False


def child_sprites(job, a):
    import bpy
    import lib3d as L
    from mathutils import Vector
    sector, world = job['sector'], job['world']
    cfg = SEC.SECTORS[sector]
    os.makedirs(P.sprites(sector), exist_ok=True)
    specs = SEC.sprite_specs(sector)
    todo = [sp for sp in specs if not sprite_done(sector, sp, world, a, job['hash'])]
    if a.limit:
        todo = todo[:a.limit]
    if not todo:
        return
    mod = _module(sector)
    t_job = time.time()
    K.log('SPRITES_BUILD', sector, 'world', world, len(todo), 'to render')
    ctx = mod.build(world, cfg['variant'])
    base_objs = set(o.name for o in bpy.data.objects)
    groups = {}
    for sp in specs:                                     # full list in fixed order: the scene does not depend on resume state
        before = set(o.name for o in bpy.data.objects)
        info = mod.add_sprite(ctx, sp)
        info['objs'] = K.new_objects(before)
        groups[sp['name']] = info
    L.render_setup(a.w, a.h, a.sprite_samples, exposure=mod.exposure(world))
    L.plate_camera()
    sc = bpy.context.scene
    sc.render.use_persistent_data = False                # BVH re-use across hide_render toggles is not deterministic
    sc.render.film_transparent = True
    sc.render.image_settings.color_mode = 'RGBA'
    sprite_objs = set(o.name for info in groups.values() for o in info['objs'])
    catchers, emitters = [], []
    for o in sc.objects:
        if o.name in sprite_objs:
            o.hide_render = True
        elif o.get('sky_layer'):
            o.hide_render = True
        elif o.type in ('MESH', 'FONT', 'CURVE'):
            o.is_shadow_catcher = True
            catchers.append(o)
            if _emissive(o):
                emitters.append(o)
    plate_png = os.path.join(P.plates(sector), SEC.plate_id(sector, world) + '_high.jpg')
    fog = mod.fog(ctx, plate_png) if hasattr(mod, 'fog') else None
    cam = Vector(sc.camera.location)
    w, h = sc.render.resolution_x, sc.render.resolution_y
    done_n = 0
    for sp in todo:
        t = time.time()
        info = groups[sp['name']]
        out = sprite_path(sector, sp['name'], world)
        x0, y0, x1, y1 = K.crop(info['points'], margin=info.get('margin', 10))
        L.set_border(x0, y0, x1, y1)
        objs = info['objs']
        if info['mode'] == 'emission':
            # light-only pass: only this sprite's lights, no sky, receivers rendered normally (additive sprite)
            world_bg = sc.world.node_tree.nodes.get('Background') if sc.world and sc.world.use_nodes else None
            keep_bg = world_bg.inputs[1].default_value if world_bg else None
            if world_bg:
                world_bg.inputs[1].default_value = 0.0
            lights = [o for o in sc.objects if o.type == 'LIGHT' and not o.hide_render and o.name not in sprite_objs]
            for o in lights + emitters:
                o.hide_render = True
            for o in catchers:
                o.is_shadow_catcher = False
            sc.render.film_transparent = False
            for o in objs:
                o.hide_render = False
            L.render(out)
            for o in objs:
                o.hide_render = True
            sc.render.film_transparent = True
            for o in catchers:
                o.is_shadow_catcher = True
            for o in lights + emitters:
                o.hide_render = False
            if world_bg:
                world_bg.inputs[1].default_value = keep_bg
            meta = K.finish_sprite(out, x0, y0, (w, h), {}, additive=True)
        else:
            for o in objs:
                o.hide_render = False
                o.is_shadow_catcher = False
            L.render(out)
            for o in objs:
                o.hide_render = True
            dist = (Vector(info['centre']) - cam).length
            meta = K.finish_sprite(out, x0, y0, (w, h), {}, fog=fog, dist=dist)
        extra = dict(name=sp['name'], world=world, script_sha256=job['hash'], render=_render_key(a, True),
                     params={k: v for k, v in sp.items() if k != 'name'})
        if info.get('anchors'):
            extra['anchors'] = {k: K.pt(p) for k, p in zip(info['anchors'].keys(), K.project(list(info['anchors'].values())))}
        meta.update(extra)
        with open(out[:-4] + '.json', 'w', encoding='utf-8') as f:
            json.dump(meta, f, indent=1)
        dt = round(time.time() - t, 1)
        done_n += 1
        times_update({'sprite/%s/%s' % (sector, os.path.basename(out)): dt})
        rate = (time.time() - t_job) / done_n
        K.log('SPRITE', sector, 'w%d' % world, sp['name'], dt, 's', '[%d/%d, job ETA %s]' % (done_n, len(todo), _fmt(rate * (len(todo) - done_n))))
    sc.render.use_border = False
    K.log('SPRITES_DONE', sector, 'world', world, round(time.time() - t_job, 1), 's')


# ---------------------------------------------------------------- parent: indexes, manifest

def write_index(sector):
    cfg = SEC.SECTORS[sector]
    if not cfg.get('sprite_dir'):
        return
    d = P.sprites(sector)
    entries = []
    share = cfg.get('sprite_worlds', {})
    for w in cfg['worlds']:
        src = share.get(w, w)
        for sp in SEC.sprite_specs(sector):
            j = sprite_path(sector, sp['name'], src)[:-4] + '.json'
            if os.path.exists(j):
                m = json.load(open(j, encoding='utf-8'))
                entries.append(dict(world=w, rendered_world=src, name=sp['name'], file=m['file'], offset=m['offset'], size=m['size'],
                                    blend=m.get('blend', 'premultiplied'), params=m.get('params', {}), anchors=m.get('anchors', {})))
    if not entries:
        return
    os.makedirs(d, exist_ok=True)
    with open(os.path.join(d, 'sprites.json'), 'w', encoding='utf-8') as f:
        json.dump(dict(sector=sector, plate_size=list(K.SIZES['high']), premultiplied=True,
                       note='offsets are pixels on the high plate (3200x1440); scale by plate_width/3200 for mid/low. '
                            'rendered_world: worlds with alike light share one render (spec 13).',
                       sprites=entries), f, indent=1)


RAIL_S1 = ['tools/art/lib3d.py', 'tools/art/railyard.py', 'tools/art/build_rail.py']
UI = ['tools/art/lib3d.py', 'tools/art/ui_kit.py', 'tools/art/gate/ui_gate.py', 'tools/art/ui_assets.py']


def _owner(rel):
    for s, cfg in SEC.SECTORS.items():
        pid = cfg['plate'].split('{')[0].rstrip('_')
        if rel.startswith('plates/%s/%s' % (cfg['plate_dir'], pid)) and (s != 'rail_sort' or '/rail_sort_' in rel) and (s != 'rail_menu' or '/rail_menu_' in rel):
            return s
        if cfg.get('sprite_dir') and rel.startswith('sprites/%s/' % cfg['sprite_dir']):
            return s
    return None


def manifest():
    """assets/manifest.json: every plate, sprite and UI file with size and SHA-256 and its generator. S1 rail and UI entries are
    kept from the existing manifest while the file is unchanged (their generators are not part of this build)."""
    mp = os.path.join(P.root, 'assets', 'manifest.json')
    old = {}
    if os.path.exists(mp):
        old = {e['path']: e for e in json.load(open(mp, encoding='utf-8'))['files']}
    hashes = {s: _hash(s) for s in SEC.SECTORS}
    rail_h = K.scripts_hash_raw(RAIL_S1)
    ui_h = K.scripts_hash_raw(UI)
    entries = []
    for base in ('assets/plates', 'assets/sprites', 'assets/ui'):
        d = os.path.join(P.root, base)
        if not os.path.isdir(d):
            continue
        for dp, _, fs in os.walk(d):
            for fn in sorted(fs):
                p = os.path.join(dp, fn)
                rel = os.path.relpath(p, os.path.join(P.root, 'assets')).replace('\\', '/')
                size, sha = os.path.getsize(p), K.sha_file(p)
                s = _owner(rel)
                if s:
                    entries.append(dict(path=rel, bytes=size, sha256=sha, generator='+'.join(SEC.SECTORS[s]['scripts'] + ['tools/art/build_all.py']),
                                        script_sha256=hashes[s], seed=K.SEED))
                elif rel in old and old[rel]['sha256'] == sha and old[rel]['bytes'] == size:
                    entries.append(old[rel])
                else:
                    ui = rel.startswith('ui/')
                    entries.append(dict(path=rel, bytes=size, sha256=sha, generator='+'.join(UI if ui else RAIL_S1),
                                        script_sha256=ui_h if ui else rail_h, seed=K.SEED))
    entries.sort(key=lambda e: e['path'])
    with open(mp, 'w', encoding='utf-8') as f:
        json.dump(dict(version=2, renderer=K.renderer(), files=entries), f, indent=1)
    print('MANIFEST', len(entries), 'files', flush=True)


# ---------------------------------------------------------------- main

def main(argv=None):
    a = _args(argv)
    P.root = os.path.abspath(a.root)
    if a.child:
        job = json.loads(a.child)
        (child_plate if job['kind'] == 'plate' else child_sprites)(job, a)
        return 0
    secs = _sectors(a.only)
    phases = a.phase.split(',')
    js = [j for j in jobs(a, secs) if (j['kind'] == 'plate' and 'plates' in phases) or (j['kind'] == 'sprites' and 'sprites' in phases)]
    todo = []
    for j in js:
        n = pending(j, a)
        if n:
            todo.append((j, n, estimate(j, n, a)))
    total = sum(e for _, _, e in todo)
    K.log('BUILD_ALL', 'sectors=%s' % ','.join(secs), 'jobs=%d pending of %d' % (len(todo), len(js)),
          'render %dx%d %d/%d samples, %d strips' % (a.w, a.h, a.samples, a.sprite_samples, a.tiles), 'ETA %s' % _fmt(total))
    for j, n, e in todo:
        K.log('  pending', j['kind'], j['sector'], 'w%d' % j['world'], '%d item(s)' % n, '~%s' % _fmt(e))
    if a.plan:
        return 0
    spent_est, spent_real = 0.0, 0.0
    child_args = ['--samples', str(a.samples), '--sprite-samples', str(a.sprite_samples), '--w', str(a.w), '--h', str(a.h),
                  '--tiles', str(a.tiles), '--limit', str(a.limit), '--root', P.root]
    for k, (j, n, e) in enumerate(todo):
        left = sum(x for _, _, x in todo[k:])
        f = spent_real / spent_est if spent_est > 0 else 1.0
        K.log('JOB %d/%d' % (k + 1, len(todo)), j['kind'], j['sector'], 'w%d' % j['world'], '(%d item(s), ~%s)' % (n, _fmt(e * f)),
              'total ETA %s, done at %s' % (_fmt(left * f), time.strftime('%a %H:%M', time.localtime(time.time() + left * f))))
        t = time.time()
        cmd = [sys.executable, os.path.abspath(__file__), '--'] + child_args + ['--child', json.dumps({k2: v for k2, v in j.items()})]
        for attempt in (1, 2):
            r = subprocess.run(cmd, cwd=REPO)
            if r.returncode == 0 and (a.limit or not pending(j, a)):
                break
            K.log('JOB_FAILED', j['kind'], j['sector'], 'w%d' % j['world'], 'exit', r.returncode, 'attempt', attempt)
            if attempt == 2:
                K.log('STOP: restart the same command to resume (finished items are kept)')
                return 1
        spent_real += time.time() - t
        spent_est += e
    for s in secs:
        write_index(s)
    if 'manifest' in phases:
        manifest()
    if 'gates' in phases and not a.no_gates and os.path.abspath(P.root) == os.path.abspath(REPO):
        sprints = sorted(set(SEC.SECTORS[s]['sprint'] for s in secs))
        r = subprocess.run([sys.executable, os.path.join(HERE, 'gate', 'gate_s2s4.py'), '--sprints', ','.join(map(str, sprints))], cwd=REPO)
        return r.returncode
    K.log('BUILD_ALL_DONE')
    return 0


if __name__ == '__main__':
    sys.exit(main())
