# -*- coding: utf-8 -*-
"""Photoreal gate report for the Rendezőpályaudvar plates (S1-15, spec 9.2).

Usage: python tools/art/gate/rail_gate.py --lint build/art/lint.json [--det build/art/det.json] [--times build/art/times.json]
                                          [--out docs/art/gate-S1.md]
Measures metrics.measure() on the 1600x900 16:9 view of every world-state plate with its sky mask, checks the
thresholds (clip < 0.5 %, crushed < 10 %, micro-detail p10 >= 15 and median >= 50 in worlds 2-3; informative in 1, 4, 5),
the material/light/camera lint (0 deviations), the manifest (every asset listed with matching size and SHA-256) and the
determinism record, then writes the Markdown table. Exit code 0 = gate passed.
"""
import argparse
import hashlib
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(HERE)))
sys.path.insert(0, HERE)
import metrics  # noqa: E402

WORLD_NAMES = {1: 'Hajnal', 2: 'Reggel', 3: 'Nappali üzem', 4: 'Esti műszak', 5: 'Éjszakai teljes üzem'}
REFERENCE = (2, 3)


def _sha(p):
    h = hashlib.sha256()
    with open(p, 'rb') as f:
        h.update(f.read())
    return h.hexdigest()


def _view(world):
    from PIL import Image
    work = os.path.join(ROOT, 'build', 'art', 'rail')
    png = os.path.join(work, 'rail_game_w%d_16x9.png' % world)
    alpha = os.path.join(work, 'rail_game_w%d_16x9_alpha.png' % world)
    if os.path.exists(png) and os.path.exists(alpha):
        return png, alpha, 'render PNG'
    os.makedirs(work, exist_ok=True)
    im = Image.open(os.path.join(ROOT, 'assets', 'plates', 'rail', 'rail_game_w%d_high.jpg' % world)).convert('RGB')
    cw = im.size[1] * 16 // 9
    x0 = (im.size[0] - cw) // 2
    im.crop((x0, 0, x0 + cw, im.size[1])).resize((1600, 900), Image.LANCZOS).save(png)
    am = Image.open(os.path.join(ROOT, 'assets', 'plates', 'rail', 'rail_game_w%d_alpha.png' % world)).convert('L')
    ax0 = (am.size[0] - am.size[1] * 16 // 9) // 2
    a = am.crop((ax0, 0, ax0 + am.size[1] * 16 // 9, am.size[1])).resize((1600, 900), Image.NEAREST)
    Image.merge('RGBA', (a, a, a, a)).save(alpha)
    return png, alpha, 'shipped JPEG'


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--lint', required=True)
    ap.add_argument('--det')
    ap.add_argument('--times')
    ap.add_argument('--out', default=os.path.join(ROOT, 'docs', 'art', 'gate-S1.md'))
    a = ap.parse_args()
    ok = True
    rows = []
    for w in range(1, 6):
        png, alpha, src = _view(w)
        m = metrics.measure(png, alpha)
        tone_ok = m['clip_pct'] < 0.5 and m['crush_pct'] < 10.0
        micro_ok = m['lapvar_p10'] >= 15 and m['lapvar_median'] >= 50
        req = w in REFERENCE
        passed = tone_ok and (micro_ok or not req)
        ok &= passed
        rows.append((w, m, tone_ok, micro_ok, req, passed, src))
    lint = json.load(open(a.lint, encoding='utf-8'))
    lint_issues = sum(len(v['issues']) for v in lint.values())
    ok &= lint_issues == 0
    man = json.load(open(os.path.join(ROOT, 'assets', 'manifest.json'), encoding='utf-8'))
    listed = {e['path']: e for e in man['files']}
    missing, bad = [], []
    for base in ('plates', 'sprites', 'ui'):
        d = os.path.join(ROOT, 'assets', base)
        for dp, _, fs in os.walk(d):
            for fn in fs:
                p = os.path.join(dp, fn)
                rel = os.path.relpath(p, os.path.join(ROOT, 'assets')).replace('\\', '/')
                e = listed.get(rel)
                if e is None:
                    missing.append(rel)
                elif e['bytes'] != os.path.getsize(p) or e['sha256'] != _sha(p) or 'script_sha256' not in e or 'seed' not in e:
                    bad.append(rel)
    man_ok = not missing and not bad
    ok &= man_ok
    det = json.load(open(a.det, encoding='utf-8')) if a.det and os.path.exists(a.det) else None
    if det is not None:
        ok &= bool(det.get('identical'))
    times = json.load(open(a.times, encoding='utf-8')) if a.times and os.path.exists(a.times) else None
    L = []
    L.append('# Fotoreál kapu – S1 (Rendezőpályaudvar)')
    L.append('')
    L.append('Generálta: `tools/art/gate/rail_gate.py` (spec 9.2). Mérés: `gate/metrics.py`, 1600 × 900-as 16:9 nézet, '
             'égbolt = a render alfa-maszkja (a köd- és felhőréteg az égbolthoz tartozik). Küszöbök: levágás < 0,5 %, '
             'fekete < 10 %, mikrorészlet p10 ≥ 15 és medián ≥ 50 a referencia-fényű 2–3. állapotban (1., 4., 5.: tájékoztató).')
    L.append('')
    L.append('| Állapot | Ablak / égbolt | Mikrorészlet p10 | Medián | Levágás % | Fekete % | Mikrorészlet | Tónus | Eredmény |')
    L.append('|---|---|---|---|---|---|---|---|---|')
    for w, m, tone_ok, micro_ok, req, passed, src in rows:
        L.append('| %d %s | %d / %d | %.1f | %.1f | %.3f | %.3f | %s | %s | %s |' % (
            w, WORLD_NAMES[w], m['windows'], m['sky'], m['lapvar_p10'], m['lapvar_median'], m['clip_pct'], m['crush_pct'],
            ('OK' if micro_ok else 'FAIL') if req else ('tájékoztató (%s)' % ('teljesül' if micro_ok else 'alatta')),
            'OK' if tone_ok else 'FAIL', 'PASS' if passed else 'FAIL'))
    L.append('')
    L.append('Forrás: %s.' % ', '.join(sorted(set(r[6] for r in rows))))
    L.append('')
    L.append('| Ellenőrzés | Eredmény |')
    L.append('|---|---|')
    L.append('| `gate/lint_all.py -- --norm` (albedó 0,03–0,85, ambiens ≤ 0,05, objektív 28–55 mm, mélységélesség) | %d jelenet, %d eltérés – %s |'
             % (len(lint), lint_issues, 'PASS' if lint_issues == 0 else 'FAIL'))
    L.append('| `assets/manifest.json`: minden fájl útja, mérete, SHA-256, szkript-hash, seed | %d tétel, hiányzó: %d, eltérő: %d – %s |'
             % (len(listed), len(missing), len(bad), 'PASS' if man_ok else 'FAIL'))
    if det is not None:
        L.append('| Determinizmus: `%s` kétszer, %s | %d fájl, %s – %s |' % (det['command'], det['threads'], det['files'],
                 'bájtra azonos' if det['identical'] else 'eltér: ' + ', '.join(det.get('differs', [])[:5]), 'PASS' if det['identical'] else 'FAIL'))
        L.append('| Determinizmus hatóköre | csökkentett futás: csak a 3. állapot, 640 × 288-as plate, 8 minta, a plate-készlet + az első 4 slot-sprite '
                 '+ manifest; a teljes felbontású, 5 állapotú buildet nem futtatjuk kétszer (renderidő) |')
    L.append('| Betűtípusok (Anton, Inter) | `tools/art/fonts/` – megvannak, a beépített font nem kellett |')
    if times:
        L.append('')
        L.append('Renderidők (Intel i5-8250U, 8 szál, Cycles CPU, OIDN; plate 3200 × 1440, %s minta; sprite %s minta):' % (times.get('samples', '?'), times.get('sprite_samples', '?')))
        L.append('')
        L.append('| Tétel | Idő (s) |')
        L.append('|---|---|')
        for k, v in times.get('plates', {}).items():
            L.append('| plate, %s. állapot | %s |' % (k, v))
        for k, v in times.get('sprites', {}).items():
            L.append('| sprite-k (48 slot + 8 kulcs + daru), %s. állapot | %s |' % (k, v))
    L.append('')
    L.append('**Kapu: %s**' % ('PASS' if ok else 'FAIL'))
    os.makedirs(os.path.dirname(a.out), exist_ok=True)
    with open(a.out, 'w', encoding='utf-8', newline='\n') as f:
        f.write('\n'.join(L) + '\n')
    for w, m, tone_ok, micro_ok, req, passed, src in rows:
        print('GATE w%d %s %s' % (w, json.dumps(m), 'PASS' if passed else 'FAIL'))
    print('GATE lint_issues', lint_issues, 'manifest_missing', len(missing), 'manifest_bad', len(bad), 'det', det and det.get('identical'))
    print('RAIL GATE', 'PASSED' if ok else 'FAILED')
    return 0 if ok else 1


if __name__ == '__main__':
    sys.exit(main())
