# -*- coding: utf-8 -*-
"""Determinism check for the S2-S4 build (like determinism.py): the same reduced build_all run twice into two scratch roots,
every output compared byte for byte. Usage: <bpy-python> tools/art/gate/det_s2s4.py [out.json] [--sectors a,b]"""
import hashlib
import json
import os
import shutil
import subprocess
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(os.path.dirname(HERE)))
ARGS = ['--worlds', '3', '--w', '640', '--h', '288', '--samples', '8', '--sprite-samples', '8', '--limit', '2', '--tiles', '2',
        '--phase', 'plates,sprites,manifest', '--no-gates']


def tree_hashes(d):
    out = {}
    for dp, _, fs in os.walk(d):
        for fn in fs:
            p = os.path.join(dp, fn)
            with open(p, 'rb') as f:
                out[os.path.relpath(p, d).replace('\\', '/')] = hashlib.sha256(f.read()).hexdigest()
    return out


def main(out_json, sectors):
    roots = [os.path.join(ROOT, 'build', 'det2', k) for k in ('a', 'b')]
    args = ['--only', sectors] + ARGS
    for r in roots:
        shutil.rmtree(r, ignore_errors=True)
        os.makedirs(r)
        cmd = [sys.executable, os.path.join(ROOT, 'tools', 'art', 'build_all.py'), '--'] + args + ['--root', r]
        subprocess.run(cmd, check=True, cwd=ROOT, stdout=subprocess.DEVNULL)
    ha, hb = (tree_hashes(os.path.join(r, 'assets')) for r in roots)
    differs = sorted(k for k in set(ha) | set(hb) if ha.get(k) != hb.get(k))
    import re
    with open(os.path.join(ROOT, 'tools', 'art', 'lib3d.py'), encoding='utf-8') as f:
        threads = re.search(r'RENDER_THREADS = (\d+)', f.read()).group(1)
    res = dict(command='build_all.py -- ' + ' '.join(args), threads='%s fixed render threads, seed 0' % threads,
               scope='reduced run: world 3 (map: the diorama), 640 x 288 plate in 2 strips, 8 samples, plate set + anchors + the first 2 '
                     'sprites of every sector + manifest; the full-resolution build is not run twice (render time)',
               files=len(ha), identical=not differs, differs=differs)
    with open(out_json, 'w', encoding='utf-8') as f:
        json.dump(res, f, indent=1)
    print('DETERMINISM', 'IDENTICAL' if not differs else 'DIFFERS', len(ha), 'files', differs[:5])
    return 0 if not differs else 1


if __name__ == '__main__':
    a = sys.argv[1:]
    secs = 's2,s3,s4'
    if '--sectors' in a:
        i = a.index('--sectors')
        secs = a[i + 1]
        a = a[:i] + a[i + 2:]
    sys.exit(main(a[0] if a else os.path.join(ROOT, 'build', 'art', 'det_s2s4.json'), secs))
