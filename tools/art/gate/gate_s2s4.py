# -*- coding: utf-8 -*-
"""Photoreal gate for the S2-S4 sectors (spec 9.2), the generalised rail_gate.py. Writes docs/art/gate-S2.md, gate-S3.md,
gate-S4.md. Exit code 0 = every requested sprint gate passed.

Usage (bpy python, repository root):
  python tools/art/gate/gate_s2s4.py [--sprints 2,3,4] [--skip-lint] [--skip-det]
Steps: lint (gate/lint_s2s4.py --norm, 0 deviations), determinism (gate/det_s2s4.py, reduced run twice, byte-identical),
metrics.measure on the 1600 x 900 16:9 view of every plate with its sky mask (clip < 0.5 %, crushed < 10 %; micro-detail
p10 >= 15 and median >= 50 in the reference-light states 2-3 and on the diorama), sprite format (premultiplied: RGB <= A,
no colour under A = 0; additive: opaque), anchors (every slot anchor inside the 16:9 action-safe view; diorama labels inside
the 20:9 and the 4:3 crop), manifest (every asset listed with size, SHA-256, script hash, seed), render times.
"""
import argparse
import json
import os
import subprocess
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(HERE)))
sys.path.insert(0, HERE)
sys.path.insert(0, os.path.dirname(HERE))
import metrics  # noqa: E402
import sectors as SEC  # noqa: E402
import artkit as K  # noqa: E402


def _plate_rows(sector):
    cfg = SEC.SECTORS[sector]
    rows = []
    for w in cfg['worlds']:
        pid = SEC.plate_id(sector, w)
        work = os.path.join(ROOT, 'build', 'art', cfg['plate_dir'])
        png = os.path.join(work, pid + '_16x9.png')
        alpha = os.path.join(work, pid + '_16x9_alpha.png')
        if not os.path.exists(png):
            hi = os.path.join(ROOT, 'assets', 'plates', cfg['plate_dir'], pid + '_high.jpg')
            if not os.path.exists(hi):
                rows.append(dict(world=w, pid=pid, missing=True, passed=False))
                continue
            from PIL import Image
            im = Image.open(hi).convert('RGB')
            cw = im.size[1] * 16 // 9
            x0 = (im.size[0] - cw) // 2
            os.makedirs(work, exist_ok=True)
            im.crop((x0, 0, x0 + cw, im.size[1])).resize((1600, 900), Image.LANCZOS).save(png)
            am = Image.open(os.path.join(ROOT, 'assets', 'plates', cfg['plate_dir'], pid + '_alpha.png')).convert('L')
            ax0 = (am.size[0] - am.size[1] * 16 // 9) // 2
            a = am.crop((ax0, 0, ax0 + am.size[1] * 16 // 9, am.size[1])).resize((1600, 900), Image.NEAREST)
            Image.merge('RGBA', (a, a, a, a)).save(alpha)
        m = metrics.measure(png, alpha)
        tone_ok = m['clip_pct'] < 0.5 and m['crush_pct'] < 10.0
        micro_ok = m['lapvar_p10'] >= 15 and m['lapvar_median'] >= 50
        req = w in SEC.REFERENCE
        rows.append(dict(world=w, pid=pid, m=m, tone_ok=tone_ok, micro_ok=micro_ok, req=req, passed=tone_ok and (micro_ok or not req)))
    return rows


def _inside(p, rect):
    return rect[0] <= p[0] <= rect[2] and rect[1] <= p[1] <= rect[3]


def _anchor_checks(sector):
    """Every slot-like anchor inside the 16:9 view; diorama labels inside the 20:9 plate and its 4:3 crop."""
    cfg = SEC.SECTORS[sector]
    bad = []
    n = 0
    for w in cfg['worlds']:
        pid = SEC.plate_id(sector, w)
        p = os.path.join(ROOT, 'assets', 'plates', cfg['plate_dir'], pid + '.anchors.json')
        if not os.path.exists(p):
            bad.append(pid + ': missing')
            continue
        a = json.load(open(p, encoding='utf-8'))
        W, H = a['size']
        safe = ((W - H * 16 / 9) / 2, 0, (W + H * 16 / 9) / 2, H)
        c43 = ((W - H * 4 / 3) / 2, 0, (W + H * 4 / 3) / 2, H)
        groups = [a.get('slots', [])] + list(a.get('sidings', {}).values()) + [a.get('bins', []), a.get('tree', [])]
        for g in groups:
            for e in g:
                for key in ('base', 'top', 'index_label', 'bulb', 'tag', 'opening', 'next_hook', 'prev_hook', 'key_label', 'digit'):
                    if key in e:
                        n += 1
                        if not _inside(e[key], safe):
                            bad.append('%s %s %s' % (pid, e.get('slot', e.get('bin', e.get('index'))), key))
        for e in a.get('sectors', []):
            n += 2
            if not _inside(e['label'], (0, 0, W, H)):
                bad.append('%s sector %d label outside 20:9' % (pid, e['sector']))
            if not _inside(e['label'], c43):
                bad.append('%s sector %d label outside 4:3' % (pid, e['sector']))
    return n, bad


def _sprite_checks(sector):
    import numpy as np
    from PIL import Image
    cfg = SEC.SECTORS[sector]
    if not cfg.get('sprite_dir'):
        return 0, [], 0
    d = os.path.join(ROOT, 'assets', 'sprites', cfg['sprite_dir'])
    n, bad = 0, []
    expected = 0
    for w in SEC.sprite_worlds(sector):
        for sp in SEC.sprite_specs(sector):
            expected += 1
            f = os.path.join(d, K.sprite_file(sp['name'], w, 0 if w == 0 else 3))
            if not os.path.exists(f) or not os.path.exists(f[:-4] + '.json'):
                bad.append('missing ' + os.path.basename(f))
                continue
            n += 1
            meta = json.load(open(f[:-4] + '.json', encoding='utf-8'))
            a = np.asarray(Image.open(f).convert('RGBA')).astype(int)
            if list(a.shape[1::-1]) != meta['size']:
                bad.append('size ' + os.path.basename(f))
            if meta.get('blend') == 'additive':
                if (a[..., 3] != 255).any():
                    bad.append('additive alpha ' + os.path.basename(f))
            else:
                if (a[..., :3].max(axis=-1) > a[..., 3]).any() or (a[a[..., 3] == 0][:, :3] != 0).any():
                    bad.append('premultiplied ' + os.path.basename(f))
    return n, bad, expected


def _manifest():
    man = json.load(open(os.path.join(ROOT, 'assets', 'manifest.json'), encoding='utf-8'))
    listed = {e['path']: e for e in man['files']}
    missing, bad = [], []
    for base in ('plates', 'sprites', 'ui'):
        for dp, _, fs in os.walk(os.path.join(ROOT, 'assets', base)):
            for fn in fs:
                p = os.path.join(dp, fn)
                rel = os.path.relpath(p, os.path.join(ROOT, 'assets')).replace('\\', '/')
                e = listed.get(rel)
                if e is None:
                    missing.append(rel)
                elif e['bytes'] != os.path.getsize(p) or e['sha256'] != K.sha_file(p) or 'script_sha256' not in e or 'seed' not in e:
                    bad.append(rel)
    return len(listed), missing, bad


def _bpy(script, args):
    return subprocess.run([sys.executable, os.path.join(HERE, script)] + args, cwd=ROOT).returncode


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--sprints', default='2,3,4')
    ap.add_argument('--skip-lint', action='store_true')
    ap.add_argument('--skip-det', action='store_true')
    a = ap.parse_args()
    sprints = [int(x) for x in a.sprints.split(',')]
    secs = [s for sp in sprints for s in SEC.SPRINT_SECTORS[sp]]
    lint_p = os.path.join(ROOT, 'build', 'art', 'lint_s2s4.json')
    det_p = os.path.join(ROOT, 'build', 'art', 'det_s2s4.json')
    if not a.skip_lint:
        _bpy('lint_s2s4.py', ['--', '--norm', '--sectors', ','.join(secs), lint_p])
    if not a.skip_det:
        _bpy('det_s2s4.py', [det_p, '--sectors', ','.join(secs)])
    lint = json.load(open(lint_p, encoding='utf-8')) if os.path.exists(lint_p) else {}
    det = json.load(open(det_p, encoding='utf-8')) if os.path.exists(det_p) else None
    times = json.load(open(os.path.join(ROOT, 'build', 'art', 'times.json'), encoding='utf-8')).get('items', {}) \
        if os.path.exists(os.path.join(ROOT, 'build', 'art', 'times.json')) else {}
    n_listed, man_missing, man_bad = _manifest()
    man_ok = not man_missing and not man_bad
    all_ok = True
    for sp in sprints:
        ok = True
        out = ['# Fotoreál kapu – S%d (%s)' % (sp, ', '.join(SEC.SECTORS[s]['title'] for s in SEC.SPRINT_SECTORS[sp])), '',
               'Generálta: `tools/art/gate/gate_s2s4.py` (spec 9.2), a `tools/art/build_all.py` kombinált S2–S4-renderjéből. Mérés: '
               '`gate/metrics.py`, 1600 × 900-as 16:9 nézet, égbolt = a render alfa-maszkja. Küszöbök: levágás < 0,5 %, fekete < 10 %, '
               'mikrorészlet p10 ≥ 15 és medián ≥ 50 a referencia-fényű 2–3. állapotban és a diorámán (1., 4., 5.: tájékoztató).', '']
        for s in SEC.SPRINT_SECTORS[sp]:
            rows = _plate_rows(s)
            out += ['## %s' % SEC.SECTORS[s]['title'], '',
                    '| Plate | Állapot | Ablak / égbolt | Mikrorészlet p10 | Medián | Levágás % | Fekete % | Mikrorészlet | Tónus | Eredmény |',
                    '|---|---|---|---|---|---|---|---|---|---|']
            for r in rows:
                if r.get('missing'):
                    out.append('| `%s` | %d %s | – | – | – | – | – | – | – | FAIL (hiányzik) |' % (r['pid'], r['world'], SEC.WORLD_NAMES[r['world']]))
                    ok = False
                    continue
                m = r['m']
                out.append('| `%s` | %d %s | %d / %d | %.1f | %.1f | %.3f | %.3f | %s | %s | %s |' % (
                    r['pid'], r['world'], SEC.WORLD_NAMES[r['world']], m['windows'], m['sky'], m['lapvar_p10'], m['lapvar_median'], m['clip_pct'],
                    m['crush_pct'], ('OK' if r['micro_ok'] else 'FAIL') if r['req'] else ('tájékoztató (%s)' % ('teljesül' if r['micro_ok'] else 'alatta')),
                    'OK' if r['tone_ok'] else 'FAIL', 'PASS' if r['passed'] else 'FAIL'))
                ok &= r['passed']
            na, abad = _anchor_checks(s)
            ns, sbad, nexp = _sprite_checks(s)
            ok &= not abad and not sbad
            out += ['', '| Ellenőrzés | Eredmény |', '|---|---|',
                    '| Horgonyok: slot-, csomópont- és edénypontok a 16:9 akció-biztos nézetben; dioráma-címkék a 20:9 és 4:3 kivágásban | %d pont, %d eltérés – %s |'
                    % (na, len(abad), 'PASS' if not abad else 'FAIL: ' + '; '.join(abad[:6]))]
            if nexp:
                out.append('| Sprite-ok: megvannak, előszorzott alfa (RGB ≤ A, A = 0 alatt nincs szín), additív = átlátszatlan | %d / %d, %d eltérés – %s |'
                           % (ns, nexp, len(sbad), 'PASS' if not sbad else 'FAIL: ' + '; '.join(sbad[:6])))
            sl = {k: v for k, v in lint.items() if any(k == SEC.plate_id(s, w) for w in SEC.SECTORS[s]['worlds'])}
            li = sum(len(v['issues']) for v in sl.values())
            lint_ok = len(sl) == len(SEC.SECTORS[s]['worlds']) and li == 0
            ok &= lint_ok
            out.append('| `gate/lint_s2s4.py -- --norm` (albedó 0,03–0,85, ambiens ≤ 0,05, objektív 28–55 mm, mélységélesség; a sprite-objektumokkal) | '
                       '%d jelenet, %d eltérés – %s |' % (len(sl), li, 'PASS' if lint_ok else 'FAIL'))
            pt = [(k.split('/', 1)[1], v) for k, v in sorted(times.items()) if k.startswith('plate/') and any(k == 'plate/' + SEC.plate_id(s, w) for w in SEC.SECTORS[s]['worlds'])]
            st = [v for k, v in times.items() if k.startswith('sprite/%s/' % s)]
            if pt or st:
                out += ['', 'Renderidők (i5-8250U, 8 szál, Cycles CPU, OIDN; plate 3200 × 1440, 40 minta; sprite 32 minta):', '', '| Tétel | Idő (s) |', '|---|---|']
                out += ['| plate `%s` | %.1f |' % (k, v) for k, v in pt]
                if st:
                    out.append('| %d sprite összesen (átlag %.1f s) | %.1f |' % (len(st), sum(st) / len(st), sum(st)))
            out.append('')
        out += ['## Közös ellenőrzések', '', '| Ellenőrzés | Eredmény |', '|---|---|',
                '| `assets/manifest.json`: minden fájl útja, mérete, SHA-256, szkript-hash, seed | %d tétel, hiányzó: %d, eltérő: %d – %s |'
                % (n_listed, len(man_missing), len(man_bad), 'PASS' if man_ok else 'FAIL')]
        ok &= man_ok
        if det is not None:
            out.append('| Determinizmus: `%s` kétszer, %s | %d fájl, %s – %s |' % (det['command'], det['threads'], det['files'],
                       'bájtra azonos' if det['identical'] else 'eltér: ' + ', '.join(det.get('differs', [])[:5]), 'PASS' if det['identical'] else 'FAIL'))
            out.append('| Determinizmus hatóköre | %s |' % det['scope'])
            ok &= bool(det['identical'])
        else:
            out.append('| Determinizmus | nincs futtatva – FAIL |')
            ok = False
        out += ['', '**Kapu: %s**' % ('PASS' if ok else 'FAIL'), '']
        p = os.path.join(ROOT, 'docs', 'art', 'gate-S%d.md' % sp)
        os.makedirs(os.path.dirname(p), exist_ok=True)
        with open(p, 'w', encoding='utf-8', newline='\n') as f:
            f.write('\n'.join(out))
        print('GATE S%d' % sp, 'PASSED' if ok else 'FAILED', '->', os.path.relpath(p, ROOT), flush=True)
        all_ok &= ok
    return 0 if all_ok else 1


if __name__ == '__main__':
    sys.exit(main())
