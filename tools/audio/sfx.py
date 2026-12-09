# -*- coding: utf-8 -*-
"""Diegetikus hangok és ambiensek fizikai ihletésű szintézissel (spec 12.5–12.6).

Minden recept: (rng) → mono vagy sztereó float tömb 48 kHz-en. A recept neve = a manifest azonosítója.
"""
import numpy as np
import synth as S

BEAM = [1.0, 2.756, 5.404, 8.933, 13.344]          # szabad-szabad gerenda módusarányai (acél ütköző, sín)


def _fade(y, a=0.002, r=0.05):
    a, r = int(a * S.FS), int(r * S.FS)
    y = y.copy()
    y[:a] *= np.linspace(0, 1, a)[:, None] if y.ndim == 2 else np.linspace(0, 1, a)
    y[-r:] *= np.linspace(1, 0, r)[:, None] if y.ndim == 2 else np.linspace(1, 0, r)
    return y


def wheel_squeal(rng, dur=1.7):
    """Kerékcsikorgás: stick-slip által gerjesztett kerékmódusok, remegő frekvenciával, gördülési zajjal."""
    n = int(dur * S.FS); t = np.arange(n) / S.FS
    env = np.clip(t / 0.25, 0, 1) * np.clip((dur - t) / 0.5, 0, 1)
    swell = 0.6 + 0.4 * S.lp(S.noise(rng, n), 3, 1) * 8
    y = np.zeros(n)
    for f0, a in ((2150, 1.0), (3420, 0.45), (5230, 0.18)):
        jit = 1 + 0.004 * S.lp(S.noise(rng, n), 12, 1) * 30
        y += a * S.sine(f0 * jit, n)
    y *= env * np.clip(swell, 0.2, 1.2)
    roll = S.bp(S.noise(rng, n), 120, 900) * 0.25 * np.clip(t / 0.1, 0, 1)
    return _fade(y * 0.35 + roll)


def buffer_clank(rng, f0=165.0):
    """Ütközőcsattanás: acélgerenda-módusok + ütési tranziens + tompa mély lökés."""
    n = int(1.3 * S.FS)
    y = S.modal(rng, f0, 1.3, BEAM, [1.0, 0.7, 0.5, 0.3, 0.2], [0.9, 0.6, 0.4, 0.25, 0.15], mallet=0.006)
    y += S.modal(rng, f0 * 1.07, 1.3, BEAM, [0.6, 0.4, 0.3, 0.2, 0.1], [0.7, 0.5, 0.3, 0.2, 0.1], mallet=0.0) * 0.6
    t = np.arange(n) / S.FS
    thump = np.sin(2 * np.pi * np.cumsum(55 + 40 * np.exp(-t / 0.02)) / S.FS) * S.exp_decay(n, 0.25)
    hit = S.bp(S.noise(rng, n), 1500, 9000) * S.exp_decay(n, 0.03)
    return _fade(0.5 * y + 0.6 * thump + 0.4 * hit, r=0.1)


def crane_motor(rng, part='loop', dur=4.0):
    """Darumotor: 100 Hz-es hálózati zúgás felharmonikusai + horonyfrekvenciás nyüszítés; start/loop/stop."""
    n = int(dur * S.FS); t = np.arange(n) / S.FS
    if part == 'start':
        rpm = np.clip(t / 0.9, 0, 1) ** 0.7
    elif part == 'stop':
        rpm = np.clip(1 - t / 1.1, 0, 1) ** 1.3
    else:
        rpm = 1 + 0.01 * S.lp(S.noise(rng, n), 2, 1) * 40
    hum = sum(a * S.sine(100 * k, n) for k, a in ((1, 1.0), (2, 0.4), (3, 0.25), (5, 0.1)))
    whine = S.sine(980 * rpm + 1e-3, n) * 0.35 + S.sine(1960 * rpm + 1e-3, n) * 0.1
    gear = S.bp(S.noise(rng, n), 300, 2500) * 0.18
    y = (hum * 0.5 * np.clip(rpm, 0.05, 1) + whine * rpm ** 2 + gear * rpm)
    y = S.peak(y, 450, 2.0, 4)
    if part == 'loop':
        k = int(0.25 * S.FS)                  # varrat nélküli hurok: keresztáttűnés a végén
        y[:k] = y[:k] * np.linspace(0, 1, k) + y[-k:] * np.linspace(1, 0, k)
        return y[:-k] * 0.5
    return _fade(y * 0.5, r=0.08)


def container_thud(rng):
    """Konténer-koppanás: üreges acéldoboz alacsony módusai + zörgés."""
    n = int(1.1 * S.FS); t = np.arange(n) / S.FS
    y = sum(a * np.sin(2 * np.pi * f * t + rng.uniform(0, 6.28)) * S.exp_decay(n, d) for f, a, d in
            ((68, 1.0, 0.45), (104, 0.7, 0.35), (163, 0.5, 0.25), (241, 0.3, 0.18), (388, 0.2, 0.1)))
    y = S.peak(y, 90, 1.5, 3)
    rattle = np.zeros(n)
    for _ in range(6):
        i = int(rng.uniform(0.02, 0.25) * S.FS); m = int(0.03 * S.FS)
        rattle[i:i + m] += S.bp(S.noise(rng, m), 800, 4000) * S.exp_decay(m, 0.02) * rng.uniform(0.1, 0.3)
    hit = S.lp(S.noise(rng, n), 1200) * S.exp_decay(n, 0.02)
    return _fade(0.7 * y + rattle + 0.5 * hit, r=0.1)


def shunt_horn(rng, dist=1.0):
    """Távoli tolatási kürt: kéthangú nádsíp-modell formánsokkal, távolság = mély- és magasvágás + terem."""
    n = int(2.6 * S.FS); t = np.arange(n) / S.FS
    y = np.zeros(n)
    for f0, t0, t1 in ((370.0, 0.0, 0.9), (311.0, 1.0, 2.1)):
        m = (t >= t0) & (t < t1)
        k = np.where(m)[0]
        tt = t[k] - t0
        f = f0 * (1 + 0.02 * np.exp(-tt / 0.06))
        s = S.saw(f, len(k))
        s *= np.clip(tt / 0.04, 0, 1) * np.clip((t1 - t0 - tt) / 0.08, 0, 1)
        y[k] += s
    for f0, q, g in ((700, 2.5, 8), (1300, 3, 6), (2600, 4, 3)):
        y = S.peak(y, f0, q, g)
    y = S.lp(y, 3200 / dist, 2)
    st = S.pan(y * 0.25, 0.4)
    ir = S.narrow(S.room_ir(np.random.default_rng(11), t60=2.6, length=3.0, predelay=0.04), 0.6)
    return _fade(st * 0.5 + S.convolve_st(st * 0.9, ir)[:n], r=0.3)


def bird_chirp(rng):
    n = int(rng.uniform(0.08, 0.16) * S.FS); t = np.arange(n) / S.FS
    f = rng.uniform(2800, 4200) + rng.uniform(800, 2200) * np.sin(np.pi * t / t[-1]) * rng.choice([-1, 1])
    return S.sine(f, n) * np.sin(np.pi * t / t[-1]) ** 2


def cricket(rng, n):
    t = np.arange(n) / S.FS
    f0 = rng.uniform(4300, 4800)
    pulses = (np.sin(2 * np.pi * rng.uniform(28, 34) * t) > 0.2).astype(float)
    chirp = (np.sin(2 * np.pi * rng.uniform(1.6, 2.4) * t + rng.uniform(0, 6)) > 0.0).astype(float)
    return S.sine(f0, n) * S.lp(pulses * chirp, 400, 1)


def ambience_railyard(rng, state=3, dur=60.0):
    """Rendezőpályaudvar-ambiens világállapotonként: szél, távoli városzaj, távoli események; varrat nélküli hurok."""
    n = int(dur * S.FS); t = np.arange(n) / S.FS
    tail = int(3.0 * S.FS); N = n + tail
    wind = S.lp(S.noise(rng, N), 600, 2) * (0.5 + 0.5 * S.lp(S.noise(rng, N), 0.3, 1) * 30).clip(0.15, 1.3)
    city = S.lp(np.cumsum(S.noise(rng, N)) * 0.002, 180, 2)
    city -= S.lp(city, 25, 1)
    gust = lambda: S.lp(S.noise(rng, N), 600, 2) * (0.5 + 0.5 * S.lp(S.noise(rng, N), 0.3, 1) * 30).clip(0.15, 1.3)
    wind_l = 0.8 * wind + 0.6 * gust()           # közös + csatornánkénti rész: korreláció ≈ 0,64 (mono-kompatibilis)
    wind_r = 0.8 * wind + 0.6 * gust()
    base = np.stack([wind_l * 0.07 + city * 0.6, wind_r * 0.07 + city * 0.6], axis=1)
    ev = np.zeros((N, 2))
    ir = S.narrow(S.room_ir(np.random.default_rng(12), t60=3.0, length=3.0, predelay=0.05), 0.55)
    far = lambda y, p, g: S.pan(S.lp(y, 1800, 2) * g, p)
    k = 0.0
    while True:
        k += rng.uniform(5.0, 11.0)
        if k > dur:
            break
        i = int(k * S.FS)
        kind = rng.choice(['clank', 'thud', 'horn'] if state in (2, 3, 4) else ['clank', 'thud'], p=[0.5, 0.35, 0.15] if state in (2, 3, 4) else [0.6, 0.4])
        y = {'clank': lambda: far(buffer_clank(rng, rng.uniform(150, 190)), rng.uniform(-0.6, 0.6), 0.12),
             'thud': lambda: far(container_thud(rng), rng.uniform(-0.6, 0.6), 0.15),
             'horn': lambda: shunt_horn(rng, dist=1.6) * 0.5}[kind]()
        y = y[:N - i]; ev[i:i + len(y)] += y
    ev = ev + S.convolve_st(ev * 0.8, ir)[:N]
    life = np.zeros((N, 2))
    if state in (2, 3, 4):                       # nappal: madarak
        k = 0.0
        while True:
            k += rng.uniform(0.6, 3.5)
            if k > dur:
                break
            i = int(k * S.FS); p = rng.uniform(-0.6, 0.6)
            for r in range(int(rng.integers(1, 4))):
                c = bird_chirp(rng) * 0.025
                j = i + int(r * 0.13 * S.FS)
                c = c[:max(0, N - j)]; life[j:j + len(c)] += S.pan(c, p)
    if state == 5:                               # éjjel: tücskök
        for p in (-0.6, 0.5):
            life += S.pan(cricket(rng, N) * 0.008, p)
    if state == 1:                               # hajnali köd: tompítás
        base = S.lp(base, 350, 2)
    # állandó zajágy: egyenletes teljesítményű keresztáttűnés a varratnál (korrelálatlan zajra);
    # események és lecsengéseik: a hurok vége utáni rész az elejére hajtva
    xf = tail
    base = S.hp(base, 25, 2)                       # szűrés a vágás ELŐTT: a hurok elején nincs szűrő-tranziens
    w = np.sqrt(np.linspace(0, 1, xf))[:, None]
    bed = base[:n].copy()
    bed[:xf] = base[:xf] * w + base[n:n + xf] * w[::-1]
    evs = S.hp(ev + S.hp(life, 1500, 2), 25, 2)
    fold = evs[:n].copy(); fold[:tail] += evs[n:n + tail]
    return S.narrow(bed + fold, 0.7)                 # szélesség-korlát: mono-veszteség ≤ 3 LU


RAIL_SFX = {
    'rail_wheel_squeal': (wheel_squeal, 'kerékcsikorgás (gördülés megállása)'),
    'rail_buffer_clank': (buffer_clank, 'ütközőcsattanás (kocsi összekapcsolódik)'),
    'rail_crane_start': (lambda r: crane_motor(r, 'start', 1.2), 'darumotor indul'),
    'rail_crane_loop': (lambda r: crane_motor(r, 'loop', 4.25), 'darumotor jár (hurok)'),
    'rail_crane_stop': (lambda r: crane_motor(r, 'stop', 1.4), 'darumotor leáll'),
    'rail_container_thud': (container_thud, 'konténer-koppanás (letétel)'),
    'rail_shunt_horn': (shunt_horn, 'távoli tolatási kürt (ambiens esemény)'),
}
