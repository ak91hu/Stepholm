# -*- coding: utf-8 -*-
"""Determinism check (S1-15): runs the same build_rail command twice into two scratch roots and compares every
output byte for byte. Usage: <bpy-python> tools/art/gate/determinism.py [out.json]"""
import hashlib
import json
import os
import shutil
import subprocess
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(HERE)))
ARGS = ['--only', 'all', '--worlds', '3', '--w', '640', '--h', '288', '--samples', '8', '--sprite-samples', '8', '--limit', '4']


def tree_hashes(d):
    out = {}
    for dp, _, fs in os.walk(d):
        for fn in fs:
            p = os.path.join(dp, fn)
            out[os.path.relpath(p, d).replace('\\', '/')] = hashlib.sha256(open(p, 'rb').read()).hexdigest()
    return out


def main(out_json):
    roots = [os.path.join(ROOT, 'build', 'det', k) for k in ('a', 'b')]
    for r in roots:
        shutil.rmtree(r, ignore_errors=True)
        os.makedirs(r)
        cmd = [sys.executable, os.path.join(ROOT, 'tools', 'art', 'build_rail.py'), '--'] + ARGS + ['--root', r]
        subprocess.run(cmd, check=True, cwd=ROOT, stdout=subprocess.DEVNULL)
    ha, hb = (tree_hashes(os.path.join(r, 'assets')) for r in roots)
    differs = sorted(k for k in set(ha) | set(hb) if ha.get(k) != hb.get(k))
    res = dict(command='build_rail.py -- ' + ' '.join(ARGS), threads='%s fixed render threads, seed 0' % __import__('re').search(
        r'RENDER_THREADS = (\d+)', open(os.path.join(ROOT, 'tools', 'art', 'lib3d.py'), encoding='utf-8').read()).group(1),
        scope='reduced run: world 3 only, 640 x 288 plate, 8 samples, plate set + the first 4 slot sprites + manifest; '
              'the full-resolution 5-world build is not compared twice (render time)',
        files=len(ha), identical=not differs, differs=differs)
    json.dump(res, open(out_json, 'w', encoding='utf-8'), indent=1)
    print('DETERMINISM', 'IDENTICAL' if not differs else 'DIFFERS', len(ha), 'files', differs[:5])
    return 0 if not differs else 1


if __name__ == '__main__':
    sys.exit(main(sys.argv[1] if len(sys.argv) > 1 else os.path.join(ROOT, 'build', 'art', 'det.json')))
