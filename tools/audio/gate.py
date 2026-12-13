# -*- coding: utf-8 -*-
"""Hangkapu (spec 12.8): a build_reference / build_all mérési JSON-ját szabályok szerint értékeli.

Használat: python3 tools/audio/gate.py out/gate_audio.json  → kilépési kód 0 = PASS, 1 = FAIL
"""
import json
import sys

TOL = 0.5          # LU, hangosság-tűrés a célértékhez


def _loud_ok(i, t):
    """A célérték a kész keverékre vonatkozik: zenénél az 5. állapotra és a szektortémákra;
    a rétegeket és az alacsonyabb állapotokat a globális állapot-szabályok mérik."""
    if i['category'] == 'music' and (i.get('layer') is not None or i.get('state', 5) != 5):
        return True
    c = t[i['category']]
    return abs(i[c['mode']] - c['target']) <= TOL


RULES = [
    ('hangosság a cél ±0,5 LU-n belül', _loud_ok),
    ('valódi csúcs ≤ a kategória plafonja', lambda i, t: i['TP'] <= t[i['category']]['tp_ceiling'] + 0.05),
    ('valódi csúcs dekódolás után ≤ −1 dBTP', lambda i, t: i['ogg_TP'] <= -1.0),
    ('kodek-eltérés |ΔI| ≤ 0,3 LU', lambda i, t: abs(i['ogg_dI']) <= 0.3),
    ('egyenáram ≤ 0,001', lambda i, t: i['DC'] <= 0.001),
    ('mono-veszteség ≤ 3 LU', lambda i, t: i['mono_loss'] <= 3.0),
    ('ütés-jellegű hang késése ≤ 5 ms', lambda i, t: i['category'] != 'diegetic' or i['lead_ms'] <= 5.0),
    ('startle-korlát: M ≤ −12 LUFS', lambda i, t: i['M'] <= -12.0),
    ('varrat: ugrás', lambda i, t: not i['loop'] or i['seam_z'] <= max(4.0, 1.25 * i['seam_z_ref'])),
    ('varrat: spektrális fluxus ≤ 1,25 × belső max.', lambda i, t: not i['loop'] or i['seam_flux'] <= 1.25),
]


def evaluate(res, states='mus_rail_state'):
    """states: az állapot-keverékek azonosító-előtagja; a játékkeverék szabálya csak ott él, ahol a készlet tartalmazza."""
    t = res['targets']
    report = []
    for it in res['items']:
        bad = [name for name, f in RULES if not f(it, t)]
        report.append(dict(id=it['id'], ok=not bad, failed=bad))
    st = [i for i in res['items'] if i['id'].startswith(states)]
    st.sort(key=lambda i: i['state'])
    steps = [round(b['I'] - a['I'], 2) for a, b in zip(st, st[1:])]
    glob = dict(
        state_monotonic=all(s > 0 for s in steps), state_steps=steps, state_step_ok=all(0 < s <= 2.5 for s in steps),
        state1_floor_ok=st[0]['I'] >= -25.0 if st else True,
        determinism_ok=all(res['determinism'].values()),
        mp3_offset=res['mp3_calibration']['offset'],
        crosscheck_ok=all(abs(c['ours_I'] - c['ffmpeg_I']) <= 0.1 and abs(c['ours_TP'] - c['ffmpeg_TP']) <= 0.2 for c in res['crosscheck']),
    )
    sim = res.get('gameplay_sim')
    glob['gameplay_ok'] = sim is None or (abs(sim['post']['I'] + 18.0) <= 2.0 and sim['post']['TP'] <= -1.0)
    if sim is not None:
        glob['gameplay_I'] = sim['post']['I']
    ok = all(r['ok'] for r in report) and glob['state_monotonic'] and glob['state_step_ok'] and glob['state1_floor_ok'] \
        and glob['gameplay_ok'] and glob['determinism_ok'] and glob['crosscheck_ok']
    return ok, report, glob


if __name__ == '__main__':
    res = json.load(open(sys.argv[1], encoding='utf-8'))
    ok, report, glob = evaluate(res)
    for r in report:
        if not r['ok']:
            print('FAIL %-24s %s' % (r['id'], '; '.join(r['failed'])))
    print(json.dumps(glob, ensure_ascii=False))
    print('AUDIO GATE', 'PASSED' if ok else 'FAILED', '(%d tétel)' % len(report))
    res['gate'] = dict(ok=ok, report=report, glob=glob, rules=[n for n, _ in RULES])
    json.dump(res, open(sys.argv[1], 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
    sys.exit(0 if ok else 1)
