# -*- coding: utf-8 -*-
"""A 2–9. szektor teljes hangkészlete: 32 ütemes zene 5 rétegben és 5 állapotban, jelzések, diegetikus hangok, ambiensek.

Használat: python tools/audio/build_sectors.py <kimeneti mappa> [--only 2,3] [--publish <assets/audio>]
Szektoronként: gate_<előtag>.json (a gate.py szabályaival mérve), master/*.pcm16.wav a fejlesztői lejátszáshoz.
A --publish a kiadási fájlokat a meglévő készlethez adja, és frissíti a provenance.json tételeit. Egy fájl csak arra a
platformra kerül, amelyik lejátssza: Android az öt réteget, a web az állapot-ágyakat és a dallamréteget kapja (spec 8A.6).
"""
import json
import os
import shutil
import sys

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import build_reference as B     # noqa: E402
import gate as G                # noqa: E402
import music as M               # noqa: E402
import sectors as X             # noqa: E402
import synth as S               # noqa: E402


def platforms(name):
    """A tételt lejátszó platformok."""
    tail = name.rsplit('_', 1)[-1]
    if name.startswith('mus_') and tail.startswith('state'):
        return ('web',)
    if name.startswith('mus_') and tail in ('L0', 'L1', 'L3', 'L4'):
        return ('android',)
    return ('android', 'web')


def build(root, sector):
    prefix, sounds, ambience = X.SECTORS[sector]
    out = B.Out(root)
    cfg = M.SECTOR_MUSIC[sector]
    score = M.Score(cfg)
    stems = M.render_stems(score)
    again = M.render_stems(M.Score(cfg, bars=1))
    res = dict(targets={k: dict(mode=v[0], target=v[1], tp_ceiling=v[2]) for k, v in B.TARGET.items()},
               determinism=dict(L0_equal=bool(np.array_equal(again['L0'], M.render_stems(M.Score(cfg, bars=1))['L0']))))
    bar = int(round(score.bar_s * S.FS))
    gain = 10 ** ((B.TARGET['music'][1] - S.loudness(M.state_mix(stems, 5))['I']) / 20)
    for layer in M.LAYERS:
        out.write('mus_%s_%s' % (prefix, layer), stems[layer] * gain, 'music',
                  'music.render_stems(sector=%d).%s' % (sector, layer), cfg['seed'], loop=True, extra=dict(layer=layer), grid=bar)
    for state in range(1, 6):
        out.write('mus_%s_state%d' % (prefix, state), M.state_mix(stems, state) * gain, 'music',
                  'music.state_mix(sector=%d, state=%d)' % (sector, state), cfg['seed'], loop=True, extra=dict(state=state), grid=bar)
    del stems
    for kind in ('correct', 'streak', 'mastery', 'worldstate'):
        out.write('stg_%s_%s' % (prefix, kind), B.normalize(M.stinger(cfg, kind), 'stinger'), 'stinger',
                  'music.stinger(sector=%d, kind=%s)' % (sector, kind), cfg['seed'])
    for name, (make, desc) in sounds.items():
        loop = name.endswith('_loop')
        cat = 'loop_sfx' if loop else 'diegetic'
        out.write(name, B.normalize(make(np.random.default_rng(B.seed_of(name))), cat), cat, 'sectors.%s' % name,
                  B.seed_of(name), loop=loop, extra=dict(desc=desc))
    for state in (1, 3, 5):
        name = 'amb_%s_state%d' % (prefix, state)
        out.write(name, B.normalize(ambience(np.random.default_rng(B.seed_of(name)), state), 'ambience'), 'ambience',
                  'sectors.ambience_%s(state=%d)' % (prefix, state), B.seed_of(name), loop=True, extra=dict(state=state))
    res['mp3_calibration'] = B.mp3_calibration(root)
    res['crosscheck'] = []
    for name in ('mus_%s_state5' % prefix, 'amb_%s_state3' % prefix):
        mine = [i for i in out.items if i['id'] == name][0]
        other = B.ffmpeg_ebur128(os.path.join(root, 'master', name + '.wav'))
        res['crosscheck'].append(dict(id=name, ours_I=mine['I'], ffmpeg_I=other['I'], ours_TP=mine['TP'], ffmpeg_TP=other['TP']))
    res['items'] = out.items
    ok, report, glob = G.evaluate(res, 'mus_%s_state' % prefix)
    res['gate'] = dict(ok=ok, report=report, glob=glob)
    B.write_json(os.path.join(root, 'gate_%s.json' % prefix), res)
    for r in report:
        if not r['ok']:
            print('FAIL %-28s %s' % (r['id'], '; '.join(r['failed'])))
    print('SECTOR GATE %s %s %s' % (prefix, 'PASSED' if ok else 'FAILED', json.dumps(glob, ensure_ascii=False)), flush=True)
    for f in os.listdir(os.path.join(root, 'master')):      # a 24/32 bites mesterek nagyok, a 16 bites elég a lejátszáshoz
        if f.endswith('.wav') and not f.endswith('.pcm16.wav'):
            os.remove(os.path.join(root, 'master', f))
    return ok


def publish(root, dest):
    """A szektorok fájljai a meglévő készlet mellé; a pályaudvar platformon fel nem használt fájljai kimaradnak."""
    path = os.path.join(dest, 'provenance.json')
    entries = {e['id']: e for e in json.load(open(path, encoding='utf-8'))}
    for prefix, _, _ in X.SECTORS.values():
        if not os.path.exists(os.path.join(root, 'gate_%s.json' % prefix)):     # ebben a mappában nem készült el
            continue
        res = json.load(open(os.path.join(root, 'gate_%s.json' % prefix), encoding='utf-8'))
        if not res['gate']['ok']:
            raise RuntimeError('gate_%s.json did not pass' % prefix)
        for e in B.provenance(root, res['items'], os.path.join(root, 'release'), res['mp3_calibration']):
            if e['id'] == B.CALIB:
                continue
            entries[e['id']] = e
            for sub, ext in (('android', 'ogg'), ('web', 'mp3')):
                name = '%s.%s' % (e['id'], ext)
                shutil.copyfile(os.path.join(root, 'release', sub, name), os.path.join(dest, sub, name))
    for e in entries.values():
        for sub, ext in (('android', 'ogg'), ('web', 'mp3')):
            if e['id'] != B.CALIB and sub not in platforms(e['id']):
                e.pop('file_' + sub, None)
                e.pop('sha256_' + sub, None)
                unused = os.path.join(dest, sub, '%s.%s' % (e['id'], ext))
                if os.path.exists(unused):
                    os.remove(unused)
    B.write_json(path, list(entries.values()))
    return len(entries)


if __name__ == '__main__':
    args = sys.argv[1:]
    folder = args[0]
    if '--publish' in args:
        print('published', publish(folder, args[args.index('--publish') + 1]), 'items')
    else:
        only = [int(s) for s in args[args.index('--only') + 1].split(',')] if '--only' in args else list(X.SECTORS)
        sys.exit(0 if all([build(folder, s) for s in only]) else 1)
