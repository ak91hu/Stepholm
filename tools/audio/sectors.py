# -*- coding: utf-8 -*-
"""A 2–9. szektor diegetikus hangjai és ambiensei (spec 8A.5 táblája), ugyanazzal a szintézis-maggal.

Diszpécserközpont: relé, telefon, izzózúgás. Raktárváros: targonca, kötél, láda. Postahivatal: papír, fa rekesz,
bélyegző, óra. Erdő: avar, kötél, fémkorong. Archívum: lámpa, doboz, polc. Tervezőiroda: ceruza, körző, csésze.
Jeltorony: távíró, mutató, csengő. Trezor: tárcsa, zárnyelv, zsanér. Minden recept: (rng) → float tömb 48 kHz-en.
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


# --- közös elemek az 5–9. szektorhoz
def _grains(rng, n, count, span, lo, hi):
    """Szemcsés burok: véletlen helyű és erősségű Hann-ablakok összege."""
    g = np.zeros(n)
    for _ in range(count):
        i, m = int(rng.uniform(0.0, span) * S.FS), int(rng.uniform(lo, hi) * S.FS)
        g[i:i + m] += (np.hanning(m) * rng.uniform(0.3, 1.0))[:n - i]
    return g


def _stick_slip(rng, dur, rate, body):
    """Tapadás-csúszás: a megtapadó felület megugrásai gerjesztik a test módusait; a ráta lassan vándorol."""
    n, t = _t(dur)
    drift = 1 + 0.35 * np.sin(2 * np.pi * rng.uniform(0.7, 1.3) * t + rng.uniform(0, 6.28))
    phase = np.cumsum(rate * drift) / S.FS
    pulses = np.zeros(n)
    at = np.flatnonzero(np.diff(np.floor(phase), prepend=-1.0))
    pulses[at] = rng.uniform(0.6, 1.0, len(at))
    y = sum(S.bp(pulses, f * 0.94, f * 1.06) * g for f, g in body)
    return y + S.bp(S.noise(rng, n), body[0][0] * 0.8, body[-1][0] * 1.4) * 0.004


# --- Erdő
def leaves(rng):
    """Avar: száraz levelek zörgése, szemcsés zaj-rácsszintézis két sávban."""
    n, t = _t(0.9)
    env = np.clip(1 - t / 0.9, 0, 1) ** 0.7
    dry = S.bp(S.noise(rng, n), 2200, 9500) * _grains(rng, n, 46, 0.72, 0.004, 0.022)
    soft = S.bp(S.noise(rng, n), 500, 2000) * _grains(rng, n, 14, 0.6, 0.03, 0.08) * 0.5
    return X._fade((dry + soft + S.bp(S.noise(rng, n), 900, 5000) * 0.08) * env, a=0.001, r=0.1)


def rope_creak(rng):
    """Kötél nyikordulása: tapadás-csúszás a kötélrostok között, fa ág módusaival."""
    n, t = _t(1.2)
    y = _stick_slip(rng, 1.2, 46.0, ((410.0, 1.0), (880.0, 0.7), (1530.0, 0.35)))
    return X._fade(y * np.sin(np.pi * np.clip(0.1 + t / 1.25, 0, 1)) ** 0.7, a=0.001, r=0.12)


def metal_disc(rng, f0=620.0):
    """Fémkorong koccanása: kör alakú lemez módusai, rövid lecsengéssel."""
    n, _ = _t(1.0)
    y = S.modal(rng, f0, 1.0, [1.0, 2.08, 3.41, 5.0], [1.0, 0.55, 0.3, 0.15], [0.7, 0.45, 0.28, 0.15], mallet=0.002)[:n]
    return _hit(y, 2.5, 0.1)


# --- Archívum
def box_slide(rng):
    """Iratdoboz csúszása a polcon: súrlódási zaj, a végén tompa koppanás."""
    n, t = _t(0.95)
    push = np.clip(t / 0.06 + 0.15, 0, 1) * np.clip((0.68 - t) / 0.1, 0, 1)
    y = S.bp(S.noise(rng, n), 260, 1500) * push * (0.8 + 0.3 * np.sin(2 * np.pi * 23 * t)) * 0.7
    i = int(0.66 * S.FS)
    h = S.modal(rng, 150.0, 0.28, WOOD, [1.0, 0.5, 0.25, 0.1], [0.2, 0.12, 0.07, 0.04], mallet=0.005)[:n - i]
    y[i:i + len(h)] += h * 0.7
    return X._fade(np.tanh(1.8 * y), a=0.0005, r=0.06)


def shelf_creak(rng):
    """Fapolc nyikorgása: lassú tapadás-csúszás, mély deszkamódusokkal."""
    n, t = _t(1.4)
    y = _stick_slip(rng, 1.4, 29.0, ((260.0, 1.0), (590.0, 0.8), (1120.0, 0.4)))
    return X._fade(y * np.sin(np.pi * np.clip(0.1 + t / 1.5, 0, 1)) ** 0.8, a=0.001, r=0.15)


def drip(rng):
    """Távoli csepp: felfelé csúszó, gyorsan lecsengő buborékhang."""
    n, t = _t(0.18)
    f = rng.uniform(900, 1500) * (1 + 0.5 * t / 0.18)
    return S.sine(f, n) * S.exp_decay(n, 0.11)


# --- Tervezőiroda
def pencil(rng):
    """Ceruzavonás: papíron futó grafit, sávszűrt zaj két nyomásburokkal."""
    n, t = _t(0.6)
    press = np.sin(np.pi * np.clip(t / 0.26 + 0.12, 0, 1)) + 0.8 * np.sin(np.pi * np.clip((t - 0.3) / 0.26, 0, 1))
    grain = 0.75 + 0.5 * S.lp(S.noise(rng, n), 90, 1) * 8
    return X._fade(S.peak(S.bp(S.noise(rng, n), 1800, 7500), 3300, 1.5, 6) * press * np.clip(grain, 0.2, 1.6), a=0.001, r=0.06)


def compass(rng):
    """Körző kattanása: a csukló két apró fémhangja."""
    n, _ = _t(0.45)
    y = np.zeros(n)
    for at, f, g in ((0.0, 2350.0, 1.0), (0.075, 2900.0, 0.7)):
        i = int(at * S.FS)
        h = S.modal(rng, f, 0.3, [1.0, 1.72, 2.6], [1.0, 0.5, 0.25], [0.12, 0.08, 0.04], mallet=0.001)[:n - i]
        y[i:i + len(h)] += h * g
    y += S.modal(rng, 240.0, 0.45, WOOD, [0.6, 0.3, 0.15, 0.05], [0.2, 0.12, 0.07, 0.04], mallet=0.004)[:n]
    return _hit(y, 4.0, 0.06)


def cup(rng):
    """Csésze letétele: kerámia-módusok és az asztallap tompa válasza."""
    n, _ = _t(0.7)
    y = S.modal(rng, 1240.0, 0.7, [1.0, 1.58, 2.71, 4.1], [1.0, 0.6, 0.35, 0.15], [0.4, 0.26, 0.15, 0.08], mallet=0.002)[:n] * 0.7
    y += S.modal(rng, 170.0, 0.7, WOOD, [0.9, 0.4, 0.2, 0.1], [0.22, 0.14, 0.08, 0.05], mallet=0.005)[:n]
    return _hit(y, 3.5, 0.08)


# --- Jeltorony
def telegraph(rng):
    """Távíró: rövid–hosszú–rövid kopogás, karonként le- és felcsapódó kattanással."""
    n, _ = _t(0.75)
    y = np.zeros(n)
    for at, f, g in ((0.0, 1500.0, 1.0), (0.06, 1900.0, 0.6), (0.17, 1500.0, 1.0), (0.38, 1900.0, 0.6), (0.48, 1500.0, 1.0), (0.54, 1900.0, 0.6)):
        i = int(at * S.FS)
        h = S.modal(rng, f, 0.15, [1.0, 1.9, 3.1], [1.0, 0.5, 0.3], [0.07, 0.04, 0.02], mallet=0.002)
        h = h + np.sin(2 * np.pi * 210 * np.arange(len(h)) / S.FS) * S.exp_decay(len(h), 0.1) * 0.6
        h = h[:n - i]
        y[i:i + len(h)] += h * g
    return _hit(y, 4.0, 0.06)


def needle(rng):
    """Műszermutató sercegése: sűrű, szabálytalan apró koppanások a vékony fémlemezen."""
    n, t = _t(0.55)
    y = np.zeros(n)
    at = 0.0
    while at < 0.43:
        i = int(at * S.FS)
        h = S.modal(rng, 1400.0 * rng.uniform(0.97, 1.03), 0.1, [1.0, 1.68], [1.0, 0.4], [0.05, 0.03], mallet=0.001)[:n - i]
        y[i:i + len(h)] += h * rng.uniform(0.4, 1.0)
        at += rng.uniform(0.6, 1.4) / 75.0
    return X._fade(y * np.clip(1.1 - t / 0.65, 0, 1), a=0.001, r=0.08)


def signal_bell(rng):
    """Jelzőcsengő: egyetlen ütés, kis harang módusai."""
    n, _ = _t(1.8)
    y = S.modal(rng, 980.0, 1.8, [0.5, 1.0, 1.2, 2.0, 2.76], [0.3, 1.0, 0.45, 0.35, 0.15], [1.7, 1.4, 1.0, 0.7, 0.4], mallet=0.002)[:n]
    return X._fade(S.hp(y, 60, 2), a=0.0005, r=0.25)


# --- Trezor
def dial(rng):
    """Számtárcsa: három egymást követő kattanás a fogazaton."""
    n, _ = _t(0.45)
    y = np.zeros(n)
    for k, at in enumerate((0.0, 0.075, 0.15)):
        i = int(at * S.FS)
        h = S.modal(rng, 1250.0 + 60 * k, 0.2, [1.0, 2.2, 3.7], [1.0, 0.5, 0.25], [0.09, 0.05, 0.03], mallet=0.002)
        h = h + np.sin(2 * np.pi * 160 * np.arange(len(h)) / S.FS) * S.exp_decay(len(h), 0.12) * 0.7
        h = h[:n - i]
        y[i:i + len(h)] += h
    return X._fade(S.hp(_hit(y, 4.5, 0.06), 45, 2), a=0.0005, r=0.06)


def bolt(rng):
    """Zárnyelv: olajozott csúszás, majd nehéz acél ütközése."""
    n, t = _t(1.0)
    y = S.bp(S.noise(rng, n), 500, 3200) * np.clip(t / 0.02 + 0.3, 0, 1) * np.clip((0.3 - t) / 0.05, 0, 1) * 0.22
    i = int(0.28 * S.FS)
    h = S.modal(rng, 128.0, 0.7, X.BEAM, [1.0, 0.6, 0.4, 0.2, 0.1], [0.5, 0.35, 0.22, 0.13, 0.08], mallet=0.004)[:n - i]
    y[i:i + len(h)] += h
    return X._fade(np.tanh(2.5 * S.hp(y, 45, 2) / np.max(np.abs(y))), a=0.0005, r=0.12)


def hinge(rng):
    """Páncélajtó zsanérja: lassú, mély tapadás-csúszás vastag acélban."""
    n, t = _t(1.8)
    y = _stick_slip(rng, 1.8, 21.0, ((180.0, 1.0), (430.0, 0.8), (960.0, 0.35)))
    return X._fade(y * np.sin(np.pi * np.clip(0.08 + t / 1.9, 0, 1)) ** 0.7, a=0.001, r=0.2)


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


def ambience_forest(rng, state=3, dur=60.0):
    """Erdő: szél a lombban, avar; nappal madarak, éjjel tücskök, néha megnyikorduló kötél."""
    N = int((dur + 3.0) * S.FS)
    gust = (0.6 + 0.4 * S.lp(S.noise(rng, N), 0.25, 1) * 30).clip(0.25, 1.3)
    base = _air(rng, N, 1400, 0.05) * gust[:, None] + _air(rng, N, 260, 0.05)
    ev = _scatter(rng, N, dur - 2.0, 4.0, 9.0, lambda: S.lp(leaves(rng), 5000, 2) * 0.03)
    ev += _scatter(rng, N, dur - 2.0, 15.0, 26.0, lambda: S.lp(X._fade(rope_creak(rng) / 0.05, r=0.1), 1800, 2) * 0.012)
    if state in (2, 3, 4):
        def birds():
            return np.concatenate([np.concatenate([X.bird_chirp(rng), np.zeros(int(0.05 * S.FS))]) for _ in range(int(rng.integers(2, 5)))]) * 0.022
        gap = {2: (0.7, 2.6), 3: (1.2, 4.0), 4: (2.5, 6.5)}[state]
        ev += _scatter(rng, N, dur - 2.0, *gap, birds)
    if state == 5:
        for p in (-0.6, 0.5):
            base += S.pan(X.cricket(rng, N) * 0.007, p)
    return _bed(base, _room(ev, 1.1, 0.35), dur, 3.0)


def ambience_archive(rng, state=3, dur=60.0):
    """Archívum: mély pince levegője, lámpazúgás, távoli csepegés; nappal doboz és polc mozdul."""
    N = int((dur + 3.0) * S.FS)
    hum = sum(a * S.sine(100.0 * k, N) for k, a in ((1, 1.0), (2, 0.45), (3, 0.2)))
    base = _air(rng, N, 260, 0.10) + S.pan(hum * 0.005, 0.0)
    ev = _scatter(rng, N, dur, 2.5, 7.0, lambda: drip(rng) * 0.03)
    gap = {1: (14.0, 22.0), 2: (9.0, 16.0), 3: (6.0, 11.0), 4: (8.0, 15.0), 5: (13.0, 21.0)}[state]
    ev += _scatter(rng, N, dur, *gap, lambda: S.lp(box_slide(rng), 1600, 2) * 0.05)
    ev += _scatter(rng, N, dur, gap[0] * 1.4, gap[1] * 1.6, lambda: S.lp(shelf_creak(rng) / 0.05, 1300, 2) * 0.012)
    return _bed(base, _room(ev, 2.6, 1.0), dur, 3.0)


def ambience_drafting(rng, state=3, dur=60.0):
    """Tervezőiroda: világos, csendes terem, ceruzák, körzők, néha egy csésze."""
    N = int((dur + 3.0) * S.FS)
    base = _air(rng, N, 480, 0.06)
    gap = {1: (6.0, 11.0), 2: (3.0, 6.0), 3: (1.2, 3.6), 4: (2.5, 5.5), 5: (5.0, 9.0)}[state]
    ev = _scatter(rng, N, dur, *gap, lambda: S.lp(pencil(rng), 5200, 2) * 0.018)
    ev += _scatter(rng, N, dur, gap[0] * 2.5, gap[1] * 2.5, lambda: S.lp(compass(rng), 3800, 2) * 0.03)
    if state in (2, 3, 4):
        ev += _scatter(rng, N, dur, 14.0, 25.0, lambda: S.lp(cup(rng), 2800, 2) * 0.04)
    return _bed(base, _room(ev, 0.8, 0.45), dur, 3.0)


def ambience_signal(rng, state=3, dur=60.0):
    """Jeltorony: magaslati szél, távíró a szomszéd fülkéből, sercegő műszerek; nappal egy-egy csengő."""
    N = int((dur + 3.0) * S.FS)
    gust = (0.55 + 0.45 * S.lp(S.noise(rng, N), 0.22, 1) * 30).clip(0.2, 1.4)
    base = _air(rng, N, 620, 0.09) * gust[:, None]
    gap = {1: (9.0, 15.0), 2: (5.0, 9.0), 3: (2.5, 6.0), 4: (4.0, 8.0), 5: (8.0, 13.0)}[state]
    ev = _scatter(rng, N, dur, *gap, lambda: S.lp(telegraph(rng), 2600, 2) * 0.04)
    ev += _scatter(rng, N, dur, gap[0], gap[1] * 1.3, lambda: S.lp(needle(rng), 6000, 2) * 0.02)
    if state in (2, 3, 4):
        ev += _scatter(rng, N, dur, 16.0, 27.0, lambda: S.lp(signal_bell(rng), 2200, 2) * 0.025)
    return _bed(base, _room(ev, 1.0, 0.5), dur, 3.0)


def ambience_vault(rng, state=3, dur=60.0):
    """Trezor: szellőző egyenletes áramlása, távoli zárnyelvek és tárcsák; a páncélajtó csak nappal mozdul."""
    N = int((dur + 3.0) * S.FS)
    fan = sum(a * S.sine(48.0 * k, N) for k, a in ((1, 1.0), (2, 0.6), (4, 0.2)))
    base = _air(rng, N, 340, 0.10) + S.pan(fan * 0.008, 0.0)
    gap = {1: (9.0, 15.0), 2: (6.0, 11.0), 3: (3.5, 8.0), 4: (5.0, 10.0), 5: (8.0, 14.0)}[state]
    ev = _scatter(rng, N, dur, *gap, lambda: S.lp(dial(rng), 3000, 2) * 0.035)
    ev += _scatter(rng, N, dur, gap[0] * 1.5, gap[1] * 1.6, lambda: S.lp(bolt(rng), 1100, 2) * 0.08)
    if state in (2, 3, 4):
        ev += _scatter(rng, N, dur, 17.0, 28.0, lambda: S.lp(hinge(rng) / 0.05, 900, 2) * 0.012)
    return _bed(base, _room(ev, 2.2, 0.9), dur, 3.0)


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
    5: ('forest', {
        'forest_leaves': (leaves, 'avar zörgése (csúcs letétele)'),
        'forest_rope': (rope_creak, 'kötél nyikordulása (mutató átkötése)'),
        'forest_disc': (metal_disc, 'fémkorong koccanása (színváltás, csere)'),
    }, ambience_forest),
    6: ('archive', {
        'archive_lamp_loop': (lamp_hum, 'lámpazúgás (hurok)'),
        'archive_box': (box_slide, 'iratdoboz csúszása (kulcs a lapra)'),
        'archive_shelf': (shelf_creak, 'polc nyikorgása (mutató átkötése)'),
    }, ambience_archive),
    7: ('drafting', {
        'drafting_pencil': (pencil, 'ceruzavonás (cella kitöltése)'),
        'drafting_compass': (compass, 'körző kattanása (választás, csere)'),
        'drafting_cup': (cup, 'csésze letétele (lezárt részfeladat)'),
    }, ambience_drafting),
    8: ('signal', {
        'signal_telegraph': (telegraph, 'távíró (jel leírása)'),
        'signal_needle': (needle, 'műszermutató sercegése (eltolás)'),
        'signal_bell': (signal_bell, 'jelzőcsengő (találat)'),
    }, ambience_signal),
    9: ('vault', {
        'vault_dial': (dial, 'számtárcsa kattanása (számítási lépés)'),
        'vault_bolt': (bolt, 'zárnyelv (érték a helyén)'),
        'vault_hinge': (hinge, 'páncélajtó zsanérja (csere)'),
    }, ambience_vault),
}
