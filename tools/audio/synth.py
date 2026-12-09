# -*- coding: utf-8 -*-
"""CodeWorld hangszintézis-mag (spec 12.3): oszcillátorok, hangszerek, terem, mérés.

Minden függvény determinisztikus: a véletlen kizárólag a kapott numpy Generatorból jön.
Mintavétel: 48 000 Hz, belső formátum float64, sztereó tömb alakja (n, 2).
"""
import numpy as np
from scipy import signal

FS = 48000


def midi_hz(m):
    return 440.0 * 2.0 ** ((np.asarray(m, dtype=float) - 69.0) / 12.0)


def t_axis(dur):
    return np.arange(int(round(dur * FS))) / FS


# ------------------------------------------------------------------ burkolók
def adsr(n, a, d, s, r, hold=None):
    """ADSR n mintára; hold = a kitartás vége másodpercben (alapból n - r)."""
    a, d, r = (max(1, int(x * FS)) for x in (a, d, r))
    h = n - r if hold is None else min(n - r, int(hold * FS))
    env = np.zeros(n)
    i = 0
    seg = np.linspace(0, 1, a, endpoint=False)
    k = min(a, n); env[:k] = seg[:k]; i = k
    if i < h:
        seg = 1 - (1 - s) * (1 - np.exp(-np.arange(min(d * 4, h - i)) / d))
        env[i:i + len(seg)] = seg; i += len(seg)
        env[i:h] = s; i = max(i, h)
    lvl = env[i - 1] if i > 0 else 0
    rem = n - i
    if rem > 0:
        env[i:] = lvl * np.exp(-np.arange(rem) / (r / 4.6))
    return env


def exp_decay(n, t60):
    return np.exp(-6.9078 * np.arange(n) / (t60 * FS))


# ------------------------------------------------------------------ oszcillátorok
def _polyblep(t, dt):
    y = np.zeros_like(t)
    m = t < dt
    x = t[m] / dt[m] if np.ndim(dt) else t[m] / dt
    y[m] = x + x - x * x - 1
    m2 = t > 1 - (dt if not np.ndim(dt) else dt)
    x = (t[m2] - 1) / (dt[m2] if np.ndim(dt) else dt)
    y[m2] = x * x + x + x + 1
    return y


def saw(freq, n, phase0=0.0):
    """Sávkorlátozott fűrész (PolyBLEP); freq lehet skalár vagy n hosszú tömb."""
    f = np.broadcast_to(np.asarray(freq, dtype=float), (n,))
    dt = f / FS
    ph = (phase0 + np.cumsum(dt)) % 1.0
    return 2 * ph - 1 - _polyblep(ph, dt)


def sine(freq, n, phase0=0.0):
    f = np.broadcast_to(np.asarray(freq, dtype=float), (n,))
    return np.sin(2 * np.pi * (phase0 + np.cumsum(f) / FS))


def noise(rng, n):
    return rng.standard_normal(n)


def lp(x, fc, order=2):
    b, a = signal.butter(order, min(fc, FS * 0.45) / (FS / 2), 'low')
    return signal.lfilter(b, a, x, axis=0)


def hp(x, fc, order=2):
    b, a = signal.butter(order, fc / (FS / 2), 'high')
    return signal.lfilter(b, a, x, axis=0)


def bp(x, lo, hi, order=2):
    b, a = signal.butter(order, [lo / (FS / 2), min(hi, FS * 0.45) / (FS / 2)], 'band')
    return signal.lfilter(b, a, x, axis=0)


def peak(x, f0, q, gain_db):
    """RBJ csúcsszűrő (rezonáns test kiemeléséhez)."""
    A = 10 ** (gain_db / 40); w = 2 * np.pi * f0 / FS; al = np.sin(w) / (2 * q)
    b = [1 + al * A, -2 * np.cos(w), 1 - al * A]; a = [1 + al / A, -2 * np.cos(w), 1 - al / A]
    return signal.lfilter(np.array(b) / a[0], np.array(a) / a[0], x, axis=0)


# ------------------------------------------------------------------ hangszerek
def ks_pluck(rng, f, dur, t60=2.5, bright=0.6, pick=0.18):
    """Karplus–Strong húr blokkos vektorizálással; törtkésleltetés lineáris interpolációval."""
    n = int(dur * FS)
    P = FS / f - 0.5
    N = int(np.floor(P)); d = P - N
    g = 10 ** (-3.0 / (t60 * f))
    exc = noise(rng, N)
    exc = lp(np.tile(exc, 3), min(f * (4 + 10 * bright), 9000), 2)[2 * N:]   # puha pengetés: az energia az alsó ~4–14 felhangban
    k = max(1, int(pick * N)); exc[k:] -= exc[:-k] * 0.9         # pengetési pont: fésűszűrő
    exc -= exc.mean()
    exc /= max(np.abs(exc).max(), 1e-9)
    o = 2                                     # két vezető nulla: a visszacsatolás indexe sosem negatív
    y = np.zeros(o + n + N + 3)
    y[o:o + N] = exc
    # y[i] = g*(c0*y[i-N] + c1*y[i-N-1] + c2*y[i-N-2]); c = (0,5; 0,5) * (1-d; d): átlagoló + lineáris interpoláció
    c0, c1, c2 = 0.5 * (1 - d), 0.5, 0.5 * d
    i = o + N
    while i < o + n:
        j = min(i + N, o + n)
        L = j - i
        y[i:j] = g * (c0 * y[i - N:i - N + L] + c1 * y[i - N - 1:i - N - 1 + L] + c2 * y[i - N - 2:i - N - 2 + L])
        i = j
    y = y[o:]
    out = y[:n]
    fade = min(n, int(0.03 * FS)); out[-fade:] *= np.linspace(1, 0, fade)
    return out


def modal(rng, f, dur, ratios, amps, t60s, mallet=0.004, tremolo=0.0):
    """Modális szintézis (vibrafon, marimba, harang, fémes ütés)."""
    n = int(dur * FS); t = np.arange(n) / FS
    y = np.zeros(n)
    for r, a, T in zip(ratios, amps, t60s):
        fr = f * r
        if fr > FS * 0.45:
            continue
        y += a * np.sin(2 * np.pi * fr * t + rng.uniform(0, 2 * np.pi)) * exp_decay(n, T)
    if mallet > 0:
        m = int(mallet * FS); y[:m] += lp(noise(rng, m), 3500) * np.linspace(1, 0, m) * 0.3
    if tremolo > 0:
        y *= 1 - 0.35 * (0.5 + 0.5 * np.sin(2 * np.pi * tremolo * t))
    att = int(0.002 * FS); y[:att] *= np.linspace(0, 1, att)
    return y


def vibes(rng, f, dur):
    return modal(rng, f, dur, [1, 3.98, 9.88], [1.0, 0.22, 0.05], [3.2, 0.9, 0.35], mallet=0.003, tremolo=5.4)


def marimba(rng, f, dur):
    return modal(rng, f, dur, [1, 3.93, 9.2], [1.0, 0.35, 0.08], [0.9, 0.18, 0.06], mallet=0.006)


def bell(rng, f, dur):
    return modal(rng, f, dur, [0.56, 1, 1.19, 1.71, 2.0, 2.74, 3.0], [0.35, 1, 0.5, 0.45, 0.3, 0.2, 0.15],
                 [4.0, 3.2, 2.2, 1.8, 1.2, 0.9, 0.7], mallet=0.002)


def epiano(rng, f, dur, vel=0.8):
    """Két operátoros FM elektromos zongora + rövid hangvilla-felhang."""
    n = int(dur * FS); t = np.arange(n) / FS
    idx = (0.4 + 2.2 * vel) * np.exp(-t / 0.35) + 0.25
    mod = np.sin(2 * np.pi * f * t) * idx
    y = np.sin(2 * np.pi * f * t + mod) * exp_decay(n, 2.6)
    y += 0.12 * vel * np.sin(2 * np.pi * f * 7.03 * t) * exp_decay(n, 0.12)
    att = int(0.003 * FS); y[:att] *= np.linspace(0, 1, att)
    return y


def pad_voice(rng, f, dur, a=0.9, r=1.6, cutoff=1400, detune=0.07):
    n = int((dur + r) * FS)
    y = np.zeros(n)
    for c in (-detune, 0.0, detune):
        y += saw(f * 2 ** (c / 12), n, rng.uniform())
    y = lp(y / 3, cutoff, 2)
    y = lp(y, cutoff * 2.2, 1)
    return y * adsr(n, a, 0.8, 0.85, r, hold=dur)


def strings(rng, f, dur, a=0.5, r=0.9):
    n = int((dur + r) * FS); t = np.arange(n) / FS
    vib = 1 + 0.004 * np.sin(2 * np.pi * 5.1 * t + rng.uniform(0, 6.28)) * np.clip(t / 0.6, 0, 1)
    y = 0.5 * saw(f * vib, n, rng.uniform()) + 0.5 * saw(f * vib * 1.003, n, rng.uniform())
    y = lp(y, 2600, 2); y = peak(y, 900, 1.2, 3)
    return y * adsr(n, a, 0.3, 0.9, r, hold=dur)


def bass(rng, f, dur, vel=0.8):
    n = int((dur + 0.25) * FS); t = np.arange(n) / FS
    y = np.sin(2 * np.pi * f * t) + 0.25 * np.sin(4 * np.pi * f * t + 0.3)
    y = np.tanh(1.6 * y) * adsr(n, 0.008, 0.25, 0.55, 0.22, hold=dur)
    return lp(y, 900, 2) * vel


def kick(rng, vel=1.0):
    n = int(0.42 * FS); t = np.arange(n) / FS
    fr = 48 + 70 * np.exp(-t / 0.035)
    y = np.sin(2 * np.pi * np.cumsum(fr) / FS) * exp_decay(n, 0.38)
    y[:int(0.004 * FS)] += lp(noise(rng, int(0.004 * FS)), 2500) * 0.25
    return y * vel


def brush(rng, vel=1.0, swish=0.16):
    n = int(0.45 * FS)
    y = bp(noise(rng, n), 1800, 9000) * adsr(n, swish, 0.05, 0.4, 0.2, hold=swish + 0.02) * 0.5
    tap = int(0.06 * FS)
    y[:tap] += bp(noise(rng, tap), 900, 5000) * exp_decay(tap, 0.05)
    return y * vel


def shaker(rng, vel=1.0):
    n = int(0.09 * FS)
    y = hp(noise(rng, n), 5500, 2) * adsr(n, 0.012, 0.02, 0.3, 0.05)
    return y * vel * 0.5


# ------------------------------------------------------------------ tér
def pan(mono, p):
    """Állandó teljesítményű panoráma, p ∈ [−1, 1]."""
    a = (p + 1) * np.pi / 4
    return np.stack([mono * np.cos(a), mono * np.sin(a)], axis=1)


def room_ir(rng, t60=1.8, length=2.6, predelay=0.018, bands=((0, 400, 1.15), (400, 2500, 1.0), (2500, 8000, 0.7), (8000, 20000, 0.4))):
    """Szintetikus sztereó teremválasz: sávonként eltérő lecsengésű, dekorrelált zaj + korai visszaverődések."""
    n = int(length * FS)
    ir = np.zeros((n, 2))
    for ch in range(2):
        z = noise(rng, n)
        acc = np.zeros(n)
        for lo, hi, k in bands:
            if lo == 0:
                s = lp(z, hi, 2)
            elif hi >= 20000:
                s = hp(z, lo, 2)
            else:
                s = bp(z, lo, hi, 2)
            acc += s * exp_decay(n, t60 * k)
        pd = int(predelay * FS)
        acc = np.concatenate([np.zeros(pd), acc[:-pd]])
        for _ in range(9):
            d = int(rng.uniform(0.004, 0.06) * FS); acc[d] += rng.uniform(-0.6, 0.6)
        fade = int(0.2 * FS); acc[-fade:] *= np.linspace(1, 0, fade)
        ir[:, ch] = acc
    return ir / np.sqrt((ir ** 2).sum(axis=0).mean())


def narrow(ir, width):
    """Közép/oldal szélesség: width = 1 eredeti, 0 mono. A mono-kompatibilitás állítója."""
    m, s = (ir[:, 0] + ir[:, 1]) / 2, (ir[:, 0] - ir[:, 1]) / 2 * width
    return np.stack([m + s, m - s], axis=1)


def convolve_st(x, ir):
    """Sztereó (n,2) jel konvolúciója sztereó IR-rel (csatornánként)."""
    if x.ndim == 1:
        x = np.stack([x, x], axis=1)
    return np.stack([signal.fftconvolve(x[:, c], ir[:, c]) for c in range(2)], axis=1)


# ------------------------------------------------------------------ mérés (ITU-R BS.1770-4, 48 kHz)
_K1 = ([1.53512485958697, -2.69169618940638, 1.19839281085285], [1.0, -1.69065929318241, 0.73248077421585])
_K2 = ([1.0, -2.0, 1.0], [1.0, -1.99004745483398, 0.99007225036621])


def _kweight(x):
    if x.ndim == 1:
        x = x[:, None]
    y = signal.lfilter(*_K1, x, axis=0)
    return signal.lfilter(*_K2, y, axis=0)


def _block_power(y, win, hop):
    n = y.shape[0]
    if n < win:
        y = np.vstack([y, np.zeros((win - n, y.shape[1]))]); n = win
    idx = np.arange(0, n - win + 1, hop)
    cs = np.vstack([np.zeros((1, y.shape[1])), np.cumsum(y ** 2, axis=0)])
    return ((cs[idx + win] - cs[idx]) / win).sum(axis=1)


def loudness(x):
    """Integrált hangosság (LUFS), max. momentán (400 ms) és rövid távú (3 s), LRA (LU)."""
    y = _kweight(np.asarray(x, dtype=float))
    zb = _block_power(y, int(0.4 * FS), int(0.1 * FS))
    lb = -0.691 + 10 * np.log10(np.maximum(zb, 1e-20))
    g1 = zb[lb > -70]
    if len(g1) == 0:
        return dict(I=-np.inf, M=-np.inf, S=-np.inf, LRA=0.0)
    rel = -0.691 + 10 * np.log10(g1.mean()) - 10
    g2 = zb[(lb > -70) & (lb > rel)]
    I = -0.691 + 10 * np.log10(g2.mean())
    zs = _block_power(y, int(3.0 * FS), int(0.1 * FS))
    ls = -0.691 + 10 * np.log10(np.maximum(zs, 1e-20))
    sl = ls[ls > -70]
    lra = 0.0
    if len(sl) > 1:
        relS = -0.691 + 10 * np.log10(zs[ls > -70].mean()) - 20
        sl = sl[sl > relS]
        if len(sl) > 1:
            lra = float(np.percentile(sl, 95) - np.percentile(sl, 10))
    return dict(I=float(I), M=float(lb.max()), S=float(ls.max()), LRA=lra)


def true_peak_db(x):
    x = np.asarray(x, dtype=float)
    if x.ndim == 1:
        x = x[:, None]
    up = signal.resample_poly(x, 4, 1, axis=0)
    return float(20 * np.log10(max(np.abs(up).max(), 1e-12)))


def normalize_lufs(x, target):
    L = loudness(x)['I']
    return x * 10 ** ((target - L) / 20)


def limit_tp(x, ceiling_db=-1.0, look=0.002, release=0.08):
    """Előretekintő csúcskorlátozó a 4× túlmintavételezett csúcsokra."""
    x = np.asarray(x, dtype=float)
    st = x if x.ndim == 2 else x[:, None]
    up = np.abs(signal.resample_poly(st, 4, 1, axis=0)).max(axis=1)
    pk = up.reshape(-1, 4).max(axis=1) if len(up) % 4 == 0 else np.pad(up, (0, 4 - len(up) % 4)).reshape(-1, 4).max(axis=1)
    pk = pk[:st.shape[0]]
    c = 10 ** (ceiling_db / 20) * 0.995
    need = np.minimum(1.0, c / np.maximum(pk, 1e-12))
    L = int(look * FS)
    from scipy.ndimage import minimum_filter1d
    m = minimum_filter1d(need, size=2 * L + 1).tolist()
    a = float(np.exp(-1 / (release * FS)))
    g = [1.0] * len(m)
    cur = 1.0
    for i, v in enumerate(m):
        cur = v if v < cur else a * cur + (1 - a) * v
        g[i] = cur
    g = np.asarray(g)
    y = st * g[:, None]
    return y if x.ndim == 2 else y[:, 0]


def to_pcm16(x, rng):
    """TPDF-ditherrel 16 bitre (determinisztikus generátorral)."""
    d = (rng.uniform(-0.5, 0.5, x.shape) + rng.uniform(-0.5, 0.5, x.shape)) / 32767
    return np.clip(np.round((x + d) * 32767), -32768, 32767).astype(np.int16)
