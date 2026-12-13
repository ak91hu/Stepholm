# -*- coding: utf-8 -*-
"""A 2–4. szektor diegetikus hangjai és ambiensei (spec 8A.5 táblája), ugyanazzal a szintézis-maggal.

Diszpécserközpont: relé, telefon, izzózúgás. Raktárváros: targonca, kötél, láda. Postahivatal: papír, fa rekesz,
bélyegző, óra. Minden recept: (rng) → float tömb 48 kHz-en.
"""
import numpy as np
import sfx as X
import synth as S

WOOD = [1.0, 2.42, 4.1, 6.3]                        # zárt fa doboz / rekesz módusarányai


def _t(dur):
    n = int(dur * S.FS)
    return n, np.arange(n) / S.FS


def _hit(y, drive=3.0, r=0.1):
    """Rövid ütés testesítése: egyenáram-szűrés és lágy telítés, hogy a csúcs alatt is hallható energia legyen."""
    y = S.hp(y, 45, 2)
    return X._fade(np.tanh(drive * y / np.max(np.abs(y))), a=0.0005, r=r)


# --- Diszpécserközpont
def relay(rng, f0=1850.0):
    """Relékattanás: a fegyverzet ütése (modális fém) és az érintkezők rövid pattogása."""
    n, t = _t(0.45)
    y = S.modal(rng, f0, 0.45, [1.0, 1.83, 2.9], [1.0, 0.5, 0.3], [0.06, 0.04, 0.025], mallet=0.002)[:n]
    for d, g in ((0.0, 1.0), (0.011, 0.4), (0.019, 0.2)):
        i = int(d * S.FS)
        m = int(0.012 * S.FS)
        y[i:i + m] += S.bp(S.noise(rng, m), 1200, 7000) * S.exp_decay(m, 0.01) * g * 0.6
    y += np.sin(2 * np.pi * 190 * t) * S.exp_decay(n, 0.16) * 0.5
    return _hit(y, 5.0, 0.05)


def phone_ring(rng):
    """Telefoncsengés: két harang módusai, 25 Hz-es kalapáccsal, két rövid csengetésben."""
    n, t = _t(2.2)
    y = np.zeros(n)
    k = 0
    while k / 25.0 < 1.75:
        at = k / 25.0
        k += 1
        if 0.7 < at < 1.0:
            continue
        f = 1180.0 if k % 2 else 1420.0
        i = int(at * S.FS)
        h = S.modal(rng, f, 0.4, [1.0, 2.6, 4.2], [1.0, 0.35, 0.15], [0.35, 0.2, 0.1], mallet=0.002)
        h = h[:n - i]
        y[i:i + len(h)] += h * 0.3
    return X._fade(S.peak(y, 1300, 1.5, 3), a=0.001, r=0.12)


def lamp_hum(rng, dur=4.25):
    """Izzózúgás: a 100 Hz felharmonikusai; egész periódusok és keresztáttűnés adják a varrat nélküli hurkot."""
    n, _ = _t(dur)
    y = sum(a * S.sine(100.0 * k, n) for k, a in ((1, 1.0), (2, 0.5), (3, 0.28), (4, 0.16), (6, 0.07)))
    y = y * 0.4 + S.bp(S.noise(rng, n), 900, 4000) * 0.02
    k = int(0.25 * S.FS)
    y[:k] = y[:k] * np.linspace(0, 1, k) + y[-k:] * np.linspace(1, 0, k)
    return y[:-k]


# --- Raktárváros
def forklift(rng, part='loop', dur=4.0):
    """Targonca: villanymotor (mély zúgás + 620 Hz-es vonómotor-hang) és gumikerék-gördülés."""
    n, t = _t(dur)
    if part == 'start':
        rpm = np.clip(0.08 + t / 0.8, 0, 1) ** 0.8
    elif part == 'stop':
        rpm = np.clip(1 - t / 1.0, 0, 1) ** 1.2
    else:
        rpm = 1 + 0.008 * S.lp(S.noise(rng, n), 2, 1) * 40
    hum = sum(a * S.sine(84.0 * k * np.maximum(rpm, 1e-3), n) for k, a in ((1, 1.0), (2, 0.5), (3, 0.2)))
    whine = S.sine(620 * np.maximum(rpm, 1e-3), n) * 0.22 + S.sine(1240 * np.maximum(rpm, 1e-3), n) * 0.06
    roll = S.bp(S.noise(rng, n), 90, 700) * 0.3
    y = hum * 0.4 * np.clip(rpm, 0, 1) + whine * np.clip(rpm, 0, 1.1) ** 2 + roll * np.clip(rpm, 0, 1.1)
    if part == 'loop':
        k = int(0.25 * S.FS)
        y[:k] = y[:k] * np.linspace(0, 1, k) + y[-k:] * np.linspace(1, 0, k)
        return y[:-k] * 0.5
    return X._fade(y * 0.5, r=0.1)


def rope_swish(rng):
    """Kötél suhanása: szűrt zaj, a sávközép Doppler-szerűen lefelé söpör."""
    n, t = _t(1.1)
    y = np.zeros(n)
    noise = S.noise(rng, n)
    edges = np.linspace(0, n, 13).astype(int)
    for a, b in zip(edges, edges[1:]):
        c = 1300 * 2 ** (-1.3 * (a / n))
        lo, hi = max(0, a - 800), min(n, b + 800)
        w = np.zeros(n)
        w[lo:hi] = np.hanning(hi - lo)
        y += S.bp(noise, c * 0.85, c * 1.18) * w
    return X._fade(y * np.sin(np.pi * np.clip(0.08 + t / 1.1, 0, 1)) ** 0.8, a=0.002, r=0.12)


def crate_thud(rng, f0=118.0):
    """Láda koppanása: fadoboz-módusok és a deszkák rövid zörgése."""
    n, t = _t(0.8)
    y = S.modal(rng, f0, 0.8, WOOD, [1.0, 0.6, 0.35, 0.2], [0.28, 0.16, 0.1, 0.06], mallet=0.004)[:n]
    y += np.sin(2 * np.pi * np.cumsum(70 + 30 * np.exp(-t / 0.02)) / S.FS) * S.exp_decay(n, 0.16) * 0.7
    y += S.lp(S.noise(rng, n), 1800) * S.exp_decay(n, 0.025) * 0.5
    for _ in range(4):
        i, m = int(rng.uniform(0.02, 0.14) * S.FS), int(0.02 * S.FS)
        y[i:i + m] += S.bp(S.noise(rng, m), 500, 2600) * S.exp_decay(m, 0.015) * rng.uniform(0.1, 0.25)
    return _hit(y)


# --- Postahivatal
def paper_rustle(rng):
    """Papír suhanása: felülről szűrt zaj szemcsés burokkal."""
    n, t = _t(0.7)
    grains = np.zeros(n)
    for _ in range(26):
        i, m = int(rng.uniform(0.0, 0.55) * S.FS), int(rng.uniform(0.01, 0.04) * S.FS)
        grains[i:i + m] += np.hanning(m) * rng.uniform(0.3, 1.0)
    env = np.clip(0.6 * np.sin(np.pi * np.clip(t / 0.65, 0, 1)) + grains, 0, 1.6)
    return X._fade(S.bp(S.noise(rng, n), 1600, 9000) * env, a=0.001, r=0.08)


def slot_wood(rng, f0=310.0):
    """Levél a fa rekeszben: könnyű ütés a hátfalon, vékony deszka módusai."""
    n, _ = _t(0.5)
    y = S.modal(rng, f0, 0.5, WOOD, [1.0, 0.5, 0.3, 0.15], [0.26, 0.16, 0.09, 0.05], mallet=0.003)[:n]
    y += S.bp(S.noise(rng, n), 900, 5000) * S.exp_decay(n, 0.02) * 0.35
    return _hit(y, 5.0, 0.06)


def stamp(rng):
    """Bélyegző: gumi (tompa, mély) és az asztallap fa ütése."""
    n, t = _t(0.6)
    y = np.sin(2 * np.pi * np.cumsum(95 + 60 * np.exp(-t / 0.015)) / S.FS) * S.exp_decay(n, 0.22)
    y += S.modal(rng, 205.0, 0.6, WOOD, [0.6, 0.35, 0.2, 0.1], [0.26, 0.16, 0.09, 0.05], mallet=0.006)[:n]
    y += S.lp(S.noise(rng, n), 900) * S.exp_decay(n, 0.03) * 0.5
    return _hit(y, 4.0, 0.08)


def clock_tick(rng, tock=False):
    """Falióra ketyegése: rövid modális kattanás."""
    n, _ = _t(0.12)
    return S.modal(rng, 1500.0 if tock else 1900.0, 0.12, [1.0, 2.3, 3.9], [1.0, 0.4, 0.2], [0.03, 0.02, 0.012], mallet=0.001)[:n]


# --- ambiensek
def _bed(base, ev, dur, tail):
    """Zajágy keresztáttűnéssel, az események lecsengése a hurok elejére hajtva (mint a pályaudvaron)."""
    n, xf = int(dur * S.FS), int(tail * S.FS)
    base = S.hp(base, 25, 2)
    w = np.sqrt(np.linspace(0, 1, xf))[:, None]
    bed = base[:n].copy()
    bed[:xf] = base[:xf] * w + base[n:n + xf] * w[::-1]
    ev = S.hp(ev, 40, 2)
    fold = ev[:n].copy()
    fold[:xf] += ev[n:n + xf]
    return S.narrow(bed + fold, 0.7)


def _scatter(rng, N, dur, lo, hi, make):
    """Ritka távoli események véletlen időközzel és panorámával."""
    ev = np.zeros((N, 2))
    at = rng.uniform(0.5, lo)
    while at < dur:
        y = make()
        y = S.pan(y, rng.uniform(-0.6, 0.6)) if y.ndim == 1 else y
        i = int(at * S.FS)
        y = y[:N - i]
        ev[i:i + len(y)] += y
        at += rng.uniform(lo, hi)
    return ev


def _air(rng, N, cutoff, level):
    common = S.lp(S.noise(rng, N), cutoff, 2)
    return np.stack([0.8 * common + 0.6 * S.lp(S.noise(rng, N), cutoff, 2) for _ in range(2)], axis=1) * level


def _room(ev, t60, wet):
    ir = S.narrow(S.room_ir(np.random.default_rng(12), t60=t60, length=min(3.0, t60 + 0.6), predelay=0.02), 0.55)
    return ev + S.convolve_st(ev * wet, ir)[:len(ev)]


def ambience_dispatch(rng, state=3, dur=60.0):
    """Diszpécserterem: szellőzés, izzózúgás, relék; nappal több kapcsolás és telefon, éjjel ritkán."""
    N = int((dur + 3.0) * S.FS)
    busy = {1: 0.35, 2: 0.7, 3: 1.0, 4: 0.8, 5: 0.5}[state]
    hum = sum(a * S.sine(100.0 * k, N) for k, a in ((1, 1.0), (2, 0.4), (3, 0.2)))
    base = _air(rng, N, 500, 0.07) + S.pan(hum * 0.006, 0.0)
    ev = _scatter(rng, N, dur, 0.6 / busy, 2.6 / busy, lambda: S.lp(relay(rng, rng.uniform(1500, 2300)), 4200, 2) * 0.05)
    if state in (2, 3, 4):
        ev += _scatter(rng, N, dur, 14.0, 24.0, lambda: S.lp(phone_ring(rng), 2600, 2) * 0.035)
    return _bed(base, _room(ev, 1.4, 0.7), dur, 3.0)


def ambience_warehouse(rng, state=3, dur=60.0):
    """Csarnok: nagy tér levegője, távoli ládák, kötelek; nappali állapotban elhaladó targonca."""
    N = int((dur + 3.0) * S.FS)
    base = _air(rng, N, 320, 0.11)
    gap = {1: (8.0, 14.0), 2: (5.0, 9.0), 3: (3.0, 7.0), 4: (4.0, 8.0), 5: (6.0, 11.0)}[state]
    ev = _scatter(rng, N, dur, *gap, lambda: S.lp(crate_thud(rng, rng.uniform(95, 140)), 1500, 2) * 0.14)
    ev += _scatter(rng, N, dur, gap[0] * 1.5, gap[1] * 1.8, lambda: S.lp(rope_swish(rng), 2400, 2) * 0.03)
    if state in (2, 3, 4):
        def drive():
            y = np.concatenate([forklift(rng, 'loop', 3.25), forklift(rng, 'loop', 3.25)])
            return S.lp(y, 700, 2) * np.sin(np.pi * np.linspace(0, 1, len(y))) ** 2 * 0.1
        ev += _scatter(rng, N, dur, 12.0, 20.0, drive)
    return _bed(base, _room(ev, 2.4, 0.9), dur, 3.0)


def ambience_post(rng, state=3, dur=60.0):
    """Postahivatal: csendes szoba, másodpercenkénti óraketyegés, papír, rekeszek, nappal bélyegző."""
    N = int((dur + 3.0) * S.FS)
    base = _air(rng, N, 420, 0.06)
    ev = np.zeros((N, 2))
    for k in range(int(dur)):
        y = S.pan(S.lp(clock_tick(rng, k % 2 == 1), 5000, 2) * 0.018, 0.35)
        i = int(k * S.FS)
        ev[i:i + len(y)] += y
    gap = {1: (7.0, 12.0), 2: (4.0, 8.0), 3: (2.0, 5.0), 4: (4.0, 8.0), 5: (6.0, 10.0)}[state]
    ev += _scatter(rng, N, dur, *gap, lambda: S.lp(paper_rustle(rng), 5000, 2) * 0.02)
    ev += _scatter(rng, N, dur, gap[0] * 1.2, gap[1] * 1.5, lambda: S.lp(slot_wood(rng, rng.uniform(260, 360)), 2400, 2) * 0.05)
    if state in (2, 3, 4):
        ev += _scatter(rng, N, dur, 6.0, 13.0, lambda: S.lp(stamp(rng), 1500, 2) * 0.09)
    return _bed(base, _room(ev, 0.9, 0.5), dur, 3.0)


# szektor: (előtag, hangok, ambiens); a *_loop hang folyamatos (hurok)
SECTORS = {
    2: ('dispatch', {
        'dispatch_relay': (relay, 'relékattanás (lépés a hívástáblán)'),
        'dispatch_ring': (phone_ring, 'telefoncsengés (új hívás)'),
        'dispatch_hum_loop': (lamp_hum, 'izzózúgás (hurok)'),
    }, ambience_dispatch),
    3: ('warehouse', {
        'warehouse_forklift_start': (lambda r: forklift(r, 'start', 1.1), 'targonca indul'),
        'warehouse_forklift_loop': (lambda r: forklift(r, 'loop', 4.25), 'targonca jár (hurok)'),
        'warehouse_forklift_stop': (lambda r: forklift(r, 'stop', 1.3), 'targonca leáll'),
        'warehouse_rope': (rope_swish, 'kötél suhanása (mutató átkötése)'),
        'warehouse_crate': (crate_thud, 'láda koppanása (letétel)'),
    }, ambience_warehouse),
    4: ('post', {
        'post_paper': (paper_rustle, 'papír suhanása (levél a kézben)'),
        'post_slot': (slot_wood, 'levél a fa rekeszben (letétel)'),
        'post_stamp': (stamp, 'bélyegző (kész művelet)'),
    }, ambience_post),
}
