# -*- coding: utf-8 -*-
"""Referencia-hangkészlet: a Rendezőpályaudvar teljes zenéje (5 réteg, 5 világállapot), jelzések,
diegetikus hangok, ambiensek, mind a 9 szektor 8 ütemes témája, és egy szimulált játékkeverék.

Használat: python3 tools/audio/build_reference.py <kimeneti mappa> [--reencode] [--publish <assets/audio>]
Kimenet: master/*.wav (24 bit), release/android/*.ogg, release/web/*.mp3, gate_audio.json, provenance.json
  --reencode  nincs újraszintézis: a meglévő master/*.pcm16.wav fájlokból (sha256_pcm16-ellenőrzéssel) újrakódol
  --publish   a kiadási fájlokat a megadott mappa android/ és web/ alá másolja, és oda is megírja a provenance.json-t
"""
import hashlib
import json
import os
import platform
import shutil
import subprocess
import sys
import zlib

import numpy as np
import scipy
import scipy.io.wavfile as W

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import synth as S       # noqa: E402
import music as M       # noqa: E402
import sfx as X         # noqa: E402

# Célértékek (spec 12.7). M = max. momentán hangosság (400 ms), I = integrált.
TARGET = {
    'music': ('I', -18.0, -1.0),      # teljes zenei keverék (5. állapot)
    'stinger': ('M', -15.0, -1.0),
    'diegetic': ('M', -16.0, -3.0),
    'loop_sfx': ('I', -22.0, -3.0),
    'ambience': ('I', -28.0, -6.0),
}
BITRATE = {'music': ('q4', '128k'), 'stinger': ('q5', '128k'), 'ambience': ('q4', '96k'), 'diegetic': ('q5', '128k'), 'loop_sfx': ('q5', '128k')}


def seed_of(name):
    return zlib.crc32(name.encode('utf-8'))


GIT = os.environ.get('GIT', shutil.which('git') or 'C:/Program Files/Git/cmd/git.exe')
# Bitpontos, metaadat nélküli kódolás: nincs kódoló-verziószöveg, véletlen OGG-sorozatszám, ID3/Vorbis-címke.
BITEXACT = ('-fflags', '+bitexact', '-flags:a', '+bitexact', '-map_metadata', '-1')
# Az ffmpeg kódoláskor mindig beírja az encoder=Lavc… Vorbis-megjegyzést; a kódolás nélküli újracsomagolás
# (stream copy) üres megjegyzés-blokkal írja újra (csak a kötelező, verzió nélküli „ffmpeg” vendor-mező marad).
STRIP = ('-c', 'copy', '-map_metadata', '-1', '-map_metadata:s:a:0', '-1', '-fflags', '+bitexact')
CALIB = 'calib_impulse'


def ffmpeg(*args):
    r = subprocess.run(['ffmpeg', '-hide_banner', '-loglevel', 'error', '-y', *args], capture_output=True, text=True, encoding='utf-8', errors='replace')
    if r.returncode != 0:
        raise RuntimeError(r.stderr)


def sha256_file(path):
    with open(path, 'rb') as f:
        return hashlib.sha256(f.read()).hexdigest()


def write_json(path, obj):
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(obj, f, ensure_ascii=False, indent=1)
        f.write('\n')


def git_head():
    here = os.path.dirname(os.path.abspath(__file__))
    r = subprocess.run([GIT, '-C', here, 'rev-parse', '--short', 'HEAD'], capture_output=True, text=True, encoding='utf-8', errors='replace')
    if r.returncode != 0:
        raise RuntimeError('git rev-parse failed: ' + r.stderr)
    return r.stdout.strip()


def encode(root, name, pcm, cat, loop, integrated):
    """OGG (Android) és MP3 (web) a 16 bites masterből, majd az OGG dekódolt mérése."""
    wpath = os.path.join(root, 'master', name + '.pcm16.wav')
    q, br = BITRATE[cat]
    ogg = os.path.join(root, 'release/android', name + '.ogg')
    mp3 = os.path.join(root, 'release/web', name + '.mp3')
    tmp_ogg = os.path.join(root, 'master', name + '.tmp.ogg')
    ffmpeg('-i', wpath, '-c:a', 'libvorbis', '-q:a', q[1:], *BITEXACT, tmp_ogg)
    ffmpeg('-i', tmp_ogg, *STRIP, ogg)
    os.remove(tmp_ogg)
    if loop:   # web: a hurok elé és mögé 4096 mintányi körbefordított tartalom (wrap padding)
        pad = 4096
        wrapped = np.concatenate([pcm[-pad:], pcm, pcm[:pad]])
        tmp = os.path.join(root, 'master', name + '.wrap.wav')
        W.write(tmp, S.FS, wrapped)
        ffmpeg('-i', tmp, '-c:a', 'libmp3lame', '-b:a', br, *BITEXACT, '-id3v2_version', '0', '-write_xing', '1', mp3)
        os.remove(tmp)
    else:
        ffmpeg('-i', wpath, '-c:a', 'libmp3lame', '-b:a', br, *BITEXACT, '-id3v2_version', '0', mp3)
    dec = os.path.join(root, 'master', name + '.dec.wav')
    ffmpeg('-i', ogg, '-ar', str(S.FS), '-c:a', 'pcm_f32le', dec)
    _, y = W.read(dec)
    os.remove(dec)
    yy = y if y.ndim == 2 else np.stack([y, y], axis=1)
    return dict(ogg_dI=round(S.loudness(yy)['I'] - integrated, 2) if np.isfinite(integrated) else 0.0,
                ogg_TP=round(S.true_peak_db(yy), 2), ogg_kB=round(os.path.getsize(ogg) / 1024, 1),
                mp3_kB=round(os.path.getsize(mp3) / 1024, 1), wav16_kB=round(os.path.getsize(wpath) / 1024, 1))


def _jump(st, i):
    d = np.diff(st, axis=0)
    return float(np.max(np.abs(st[i % len(st)] - st[i - 1]) / (d.std(axis=0) + 1e-12)))


def _flux_at(mono, i, win):
    seg = np.concatenate([mono[i - 4096:], mono[:max(0, i + 4096 - len(mono))]]) if i + 4096 > len(mono) else mono[max(0, i - 4096):i + 4096]
    if i - 4096 < 0:
        seg = np.concatenate([mono[i - 4096:], mono[:i + 4096]])
    fr = [np.abs(np.fft.rfft(seg[k:k + 1024] * win)) for k in range(0, len(seg) - 1024, 256)]
    fl = [np.sum(np.maximum(fr[k] - fr[k - 1], 0)) for k in range(1, len(fr))]
    m = len(fl) // 2
    return float(max(fl[m - 3:m + 3]))


def seam_metrics(x, grid=None):
    """Varrat-ellenőrzés a hurokponton: z = ugrás / a mintakülönbségek szórása; fluxus = spektrális fluxus.
    Zenei huroknál a viszonyítás a többi ütemhatár (ott is lehet hangindítás): a varrat nem lehet
    élesebb a legélesebb belső ütemhatárnál; ambiensnél a belső viszonyítás 16 egyenletes pont."""
    st = x if x.ndim == 2 else x[:, None]
    mono = st.mean(axis=1)
    win = np.hanning(1024)
    n = len(st)
    pts = list(range(grid, n - 4096, grid)) if grid else [int(n * (k + 1) / 17) for k in range(16)]
    zs = [_jump(st, p) for p in pts]
    fs = [_flux_at(mono, p, win) for p in pts]
    z0, f0 = _jump(st, 0), _flux_at(mono, 0, win)
    return dict(seam_z=round(z0, 2), seam_z_ref=round(max(zs), 2), seam_flux=round(f0 / (max(fs) + 1e-12), 2))


def measure(x):
    st = x if x.ndim == 2 else np.stack([x, x], axis=1)
    L = S.loudness(st)
    mono = st.mean(axis=1)
    Lm = S.loudness(np.stack([mono, mono], axis=1))['I'] if np.isfinite(L['I']) else -np.inf
    corr = float(np.corrcoef(st[:, 0], st[:, 1])[0, 1]) if x.ndim == 2 and st[:, 0].std() > 0 else 1.0
    lead = int(np.argmax(np.abs(mono) > 10 ** (-60 / 20)))
    return dict(seconds=round(len(st) / S.FS, 3), I=round(L['I'], 2), M=round(L['M'], 2), S=round(L['S'], 2), LRA=round(L['LRA'], 2),
                TP=round(S.true_peak_db(st), 2), DC=round(float(np.abs(st.mean(axis=0)).max()), 6),
                mono_loss=round(L['I'] - Lm, 2) if np.isfinite(L['I']) else 0.0, corr=round(corr, 3), lead_ms=round(lead / S.FS * 1000, 2))


def normalize(x, cat):
    mode, target, ceil = TARGET[cat]
    st = x if x.ndim == 2 else np.stack([x, x], axis=1)
    L = S.loudness(st)[mode]
    y = x * 10 ** ((target - L) / 20)
    for _ in range(4):                 # erősítés → korlátozás → újramérés, amíg a cél ±0,1 LU-n belül van
        if S.true_peak_db(y) > ceil:
            y = S.limit_tp(y, ceil)
        yy = y if y.ndim == 2 else np.stack([y, y], axis=1)
        d = target - S.loudness(yy)[mode]
        if abs(d) <= 0.1:
            break
        y = y * 10 ** (d / 20)
    if S.true_peak_db(y) > ceil:
        y = S.limit_tp(y, ceil)
    return y


class Out:
    def __init__(self, root):
        self.root = root
        for d in ('master', 'release/android', 'release/web', 'img'):
            os.makedirs(os.path.join(root, d), exist_ok=True)
        self.items = []

    def write(self, name, x, cat, recipe, seed, loop=False, extra=None, grid=None):
        st = x if x.ndim == 2 else x[:, None]
        mpath = os.path.join(self.root, 'master', name + '.wav')
        W.write(mpath, S.FS, st.astype(np.float32))
        pcm = S.to_pcm16(st, np.random.default_rng(seed_of(name + '#dither')))
        wpath = os.path.join(self.root, 'master', name + '.pcm16.wav')
        W.write(wpath, S.FS, pcm)
        m = measure(x)
        if loop:
            m.update(seam_metrics(x, grid))
        m.update(encode(self.root, name, pcm, cat, loop, m['I']))   # kodek utáni hangosság-eltérés (Android OGG)
        m['sha256_pcm16'] = hashlib.sha256(pcm.tobytes()).hexdigest()
        rec = dict(id=name, category=cat, loop=loop, channels=st.shape[1], samples=len(st), recipe=recipe, seed=seed, source='synth',
                   license='saját mű (tools/audio)', **m)
        if extra:
            rec.update(extra)
        self.items.append(rec)
        print('%-28s %-9s I=%6.1f M=%6.1f TP=%5.1f ogg=%6.1fkB mp3=%6.1fkB' % (name, cat, m['I'], m['M'], m['TP'], m['ogg_kB'], m['mp3_kB']), flush=True)
        return rec


def mp3_calibration(root):
    """Dekóder-késleltetés kalibráció: 1 s csend, egyetlen impulzus a 4800. mintán."""
    x = np.zeros(S.FS, dtype=np.int16); x[4800] = 20000
    w = os.path.join(root, 'master', CALIB + '.wav'); W.write(w, S.FS, x)
    mp3 = os.path.join(root, 'release/web', CALIB + '.mp3')
    ffmpeg('-i', w, '-c:a', 'libmp3lame', '-b:a', '128k', *BITEXACT, '-id3v2_version', '0', mp3)
    dec = os.path.join(root, 'master', 'calib.dec.wav'); ffmpeg('-i', mp3, '-c:a', 'pcm_f32le', dec)
    _, y = W.read(dec); os.remove(dec)
    pos = int(np.argmax(np.abs(y)))
    return dict(encoded_impulse=4800, decoded_impulse=pos, offset=pos - 4800, decoded_len=len(y), input_len=S.FS, decoder='ffmpeg (LAME/Xing gapless fejléc)',
                sha256_pcm16=hashlib.sha256(x.tobytes()).hexdigest())


def ffmpeg_ebur128(path):
    r = subprocess.run(['ffmpeg', '-hide_banner', '-nostats', '-i', path, '-af', 'ebur128=peak=true', '-f', 'null', '-'], capture_output=True, text=True, encoding='utf-8', errors='replace')
    txt = r.stderr
    sec = txt[txt.rfind('Summary:'):]
    I = float(sec.split('I:')[1].split('LUFS')[0])
    tp = float(sec.split('Peak:')[1].split('dBFS')[0])
    return dict(I=I, TP=tp)


def main(root):
    out = Out(root)
    res = dict(targets={k: dict(mode=v[0], target=v[1], tp_ceiling=v[2]) for k, v in TARGET.items()})
    cfg = M.SECTOR_MUSIC[1]
    # 1) Rendezőpályaudvar: 32 ütem, 5 réteg, 5 világállapot
    sc = M.Score(cfg)
    res['rail_score'] = dict(bars=sc.bars, bpm=cfg['bpm'], seconds=round(sc.length, 3), samples=int(round(sc.length * S.FS)),
                             events={L: sum(1 for e in sc.ev if e[0] == L) for L in M.LAYERS},
                             piano_roll=[[e[0], e[1], round(e[2], 4), round(e[3], 4), e[4]] for e in sc.ev])
    stems = M.render_stems(sc)
    bar_n = int(round(sc.bar_s * S.FS))
    stems2 = M.render_stems(M.Score(cfg))
    res['determinism'] = dict(L0_equal=bool(np.array_equal(stems['L0'], stems2['L0'])), L3_equal=bool(np.array_equal(stems['L3'], stems2['L3'])))
    full = M.state_mix(stems, 5)
    g = 10 ** ((TARGET['music'][1] - S.loudness(full)['I']) / 20)
    for L in M.LAYERS:
        out.write('mus_rail_%s' % L, stems[L] * g, 'music', 'music.render_stems(sector=1).%s' % L, cfg['seed'], loop=True,
                  extra=dict(layer=L, layer_name=M.LAYER_NAMES[L]), grid=bar_n)
    res['rail_states'] = []
    for s in range(1, 6):
        mx = M.state_mix(stems, s) * g
        rec = out.write('mus_rail_state%d' % s, mx, 'music', 'music.state_mix(sector=1, state=%d)' % s, cfg['seed'], loop=True, extra=dict(state=s), grid=bar_n)
        res['rail_states'].append(rec)
        if s in (1, 5):
            np.save(os.path.join(root, 'master', 'state%d_st.npy' % s), mx[:int(30 * S.FS)].astype(np.float32))
    # 2) jelzések (stingerek)
    for kind in ('correct', 'streak', 'mastery', 'worldstate'):
        y = normalize(M.stinger(cfg, kind), 'stinger')
        out.write('stg_rail_%s' % kind, y, 'stinger', 'music.stinger(sector=1, kind=%s)' % kind, cfg['seed'])
    # 3) diegetikus hangok
    for name, (fn, desc) in X.RAIL_SFX.items():
        y = fn(np.random.default_rng(seed_of(name)))
        cat = 'loop_sfx' if name.endswith('_loop') else 'diegetic'
        y = normalize(y, cat)
        out.write(name, y, cat, 'sfx.%s' % name, seed_of(name), loop=name.endswith('_loop'), extra=dict(desc=desc))
    # 4) ambiensek három világállapotban
    for s in (1, 3, 5):
        name = 'amb_rail_state%d' % s
        y = normalize(X.ambience_railyard(np.random.default_rng(seed_of(name)), s), 'ambience')
        out.write(name, y, 'ambience', 'sfx.ambience_railyard(state=%d)' % s, seed_of(name), loop=True, extra=dict(state=s))
    # 5) mind a 9 szektor témája (8 ütem, 5. állapot)
    res['sector_themes'] = []
    for sid, c in M.SECTOR_MUSIC.items():
        s8 = M.Score(c, bars=8)
        st8 = M.render_stems(s8)
        mx = M.state_mix(st8, 5)
        mx = mx * 10 ** ((TARGET['music'][1] - S.loudness(mx)['I']) / 20)
        rec = out.write('mus_theme_s%d' % sid, mx, 'music', 'music.render_stems(sector=%d, bars=8)' % sid, c['seed'], loop=True,
                        extra=dict(sector=sid, sector_name=c['name'], bpm=c['bpm'], mode=c['mode'], root=c['root'], meter='%d×%d' % c['meter']),
                        grid=int(round(s8.bar_s * S.FS)))
        res['sector_themes'].append(rec)
    # 5b) menütéma (S2-28): 16 ütemes, ütő nélküli hurok a főmenünek és a szektortérképnek
    mc = M.MENU_MUSIC
    msc = M.Score(mc, bars=mc['bars'])
    mst = M.render_stems(msc)
    mxm = M.state_mix(mst, 5)
    mxm = mxm * 10 ** ((TARGET['music'][1] - S.loudness(mxm)['I']) / 20)
    rec = out.write('mus_menu', mxm, 'music', 'music.render_stems(menu, bars=%d)' % mc['bars'], mc['seed'],
                    loop=True, extra=dict(sector=0, sector_name=mc['name'], bpm=mc['bpm'], mode=mc['mode'],
                                          root=mc['root'], meter='%d×%d' % mc['meter']),
                    grid=int(round(msc.bar_s * S.FS)))
    res['menu_theme'] = rec
    # 6) szimulált játékkeverék: 3. állapot zenéje + ambiens + diegetikus események + jelzések, duckolással
    T = 60.0; n = int(T * S.FS)
    mus = np.tile(M.state_mix(stems, 3) * g, (2, 1))[:n]
    amb_rec = [i for i in out.items if i['id'] == 'amb_rail_state3'][0]
    _, amb = W.read(os.path.join(root, 'master', 'amb_rail_state3.wav')); amb = np.tile(amb, (2, 1))[:n]
    sfx_mix = np.zeros((n, 2)); duck = np.ones(n)
    rng = np.random.default_rng(seed_of('gameplay-sim'))
    tcur = 1.0; log = []
    names = ['rail_wheel_squeal', 'rail_buffer_clank', 'rail_container_thud', 'rail_crane_start']
    while tcur < T - 3:
        nm = names[int(rng.integers(len(names)))]
        _, y = W.read(os.path.join(root, 'master', nm + '.wav'))
        y = y if y.ndim == 2 else np.stack([y, y], axis=1)
        i = int(tcur * S.FS); y = y[:n - i]; sfx_mix[i:i + len(y)] += y          # alapértelmezett buszállás: 0 dB
        log.append(nm)
        if rng.random() < 0.35:
            _, st_ = W.read(os.path.join(root, 'master', 'stg_rail_correct.wav'))
            j = i + int(0.6 * S.FS); st_ = st_[:n - j]; sfx_mix[j:j + len(st_)] += st_
            a, r_ = int(0.15 * S.FS), int(0.6 * S.FS)
            k0, k1 = j, min(n, j + len(st_))
            duck[k0:k1] = np.minimum(duck[k0:k1], 10 ** (-4 / 20))
            log.append('stg_rail_correct')
        tcur += rng.uniform(2.0, 3.5)
    from scipy.ndimage import uniform_filter1d
    duck = uniform_filter1d(duck, int(0.15 * S.FS))
    game = mus * duck[:, None] + amb + sfx_mix
    pre = measure(game)
    game_l = S.limit_tp(game, -1.0)
    post = measure(game_l)
    W.write(os.path.join(root, 'master', 'sim_gameplay.wav'), S.FS, game_l.astype(np.float32))
    encode_sim(root)
    res['gameplay_sim'] = dict(seconds=T, events=len(log), stingers=log.count('stg_rail_correct'), pre=pre, post=post)
    # 7) MP3 dekóder-kalibráció és független ellenőrzés ffmpeg ebur128-cal
    res['mp3_calibration'] = mp3_calibration(root)
    res['crosscheck'] = []
    for nm in ('mus_rail_state5', 'amb_rail_state3', 'stg_rail_mastery', 'sim_gameplay'):
        p = os.path.join(root, 'master', nm + '.wav')
        ours = [i for i in out.items if i['id'] == nm]
        mine = ours[0] if ours else post
        fx = ffmpeg_ebur128(p)
        res['crosscheck'].append(dict(id=nm, ours_I=mine['I'], ffmpeg_I=fx['I'], ours_TP=mine['TP'], ffmpeg_TP=fx['TP']))
    res['items'] = out.items
    write_json(os.path.join(root, 'gate_audio.json'), res)
    print('OK', len(out.items))
    return res


def encode_sim(root):
    ffmpeg('-i', os.path.join(root, 'master', 'sim_gameplay.wav'), '-c:a', 'libmp3lame', '-b:a', '160k', *BITEXACT,
           '-id3v2_version', '0', os.path.join(root, 'release/web', 'sim_gameplay.mp3'))


def reencode(root):
    """Újrakódolás a meglévő 16 bites masterekből; a PCM-et a gate_audio.json sha256_pcm16 értéke igazolja."""
    res = json.load(open(os.path.join(root, 'gate_audio.json'), encoding='utf-8'))
    res.pop('gate', None)
    for it in res['items']:
        _, pcm = W.read(os.path.join(root, 'master', it['id'] + '.pcm16.wav'))
        if hashlib.sha256(pcm.tobytes()).hexdigest() != it['sha256_pcm16']:
            raise RuntimeError('master/%s.pcm16.wav does not match sha256_pcm16 of gate_audio.json' % it['id'])
        it.update(encode(root, it['id'], pcm, it['category'], it['loop'], it['I']))
        print('%-28s re-encoded ogg=%6.1fkB mp3=%6.1fkB ogg_dI=%5.2f' % (it['id'], it['ogg_kB'], it['mp3_kB'], it['ogg_dI']), flush=True)
    encode_sim(root)
    res['mp3_calibration'] = mp3_calibration(root)
    write_json(os.path.join(root, 'gate_audio.json'), res)
    return res


def ffmpeg_version():
    r = subprocess.run(['ffmpeg', '-hide_banner', '-version'], capture_output=True, text=True, encoding='utf-8', errors='replace')
    return r.stdout.split('\n')[0].split(' Copyright')[0]


def provenance(root, items, release_dir, calib):
    """Tételenként: forrás, generátor (git-hash), recept, seed, licenc, mintaszám, a PCM és a két kiadási fájl SHA-256-ja.
    Az útvonalak az assets/ mappához képest értendők (spec 8A.1). A web-betöltő kalibráló impulzusa (8A.6)
    csak web-fájl, ezért nincs file_android mezője."""
    gen = 'tools/audio@' + git_head()
    libs = dict(python=platform.python_version(), numpy=np.__version__, scipy=scipy.__version__, ffmpeg=ffmpeg_version())
    prov = []
    for i in items:
        prov.append(dict(id=i['id'], file_android='audio/android/%s.ogg' % i['id'], file_web='audio/web/%s.mp3' % i['id'],
                         samples=i['samples'], source='synth', generator=gen, recipe=i['recipe'], seed=i['seed'], license='saját mű', libs=libs,
                         sha256_pcm16=i['sha256_pcm16'],
                         sha256_android=sha256_file(os.path.join(release_dir, 'android', i['id'] + '.ogg')),
                         sha256_web=sha256_file(os.path.join(release_dir, 'web', i['id'] + '.mp3'))))
    prov.append(dict(id=CALIB, file_web='audio/web/%s.mp3' % CALIB, samples=calib['input_len'], source='synth', generator=gen,
                     recipe='build_reference.mp3_calibration', seed=0, license='saját mű', libs=libs,
                     sha256_pcm16=calib['sha256_pcm16'], sha256_web=sha256_file(os.path.join(release_dir, 'web', CALIB + '.mp3'))))
    return prov


def publish(root, res, dest):
    """A kiadási fájlok (csak a nyilvántartott tételek és a web-kalibráló impulzus) a dest/android és dest/web alá;
    a provenance.json mindkét helyre."""
    items = res['items']
    ids_file = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'release_ids.txt')
    expected = {l.strip() for l in open(ids_file, encoding='utf-8') if l.strip() and not l.startswith('#')}
    built = {i['id'] for i in items} | {CALIB}
    if built != expected:
        raise RuntimeError('release_ids.txt mismatch: missing %s, unexpected %s' % (sorted(expected - built), sorted(built - expected)))
    for sub, ext in (('android', 'ogg'), ('web', 'mp3')):
        d = os.path.join(dest, sub)
        os.makedirs(d, exist_ok=True)
        keep = {i['id'] + '.' + ext for i in items} | ({CALIB + '.mp3'} if sub == 'web' else set())
        for f in os.listdir(d):
            if f not in keep:
                os.remove(os.path.join(d, f))
        for f in sorted(keep):
            shutil.copyfile(os.path.join(root, 'release', sub, f), os.path.join(d, f))
    prov = provenance(root, items, dest, res['mp3_calibration'])
    write_json(os.path.join(dest, 'provenance.json'), prov)
    return prov


if __name__ == '__main__':
    args = sys.argv[1:]
    out_root = args[0] if args and not args[0].startswith('--') else 'out'
    result = reencode(out_root) if '--reencode' in args else main(out_root)
    write_json(os.path.join(out_root, 'provenance.json'),
               provenance(out_root, result['items'], os.path.join(out_root, 'release'), result['mp3_calibration']))
    if '--publish' in args:
        target = args[args.index('--publish') + 1]
        print('published', len(publish(out_root, result, target)), 'items to', target)
