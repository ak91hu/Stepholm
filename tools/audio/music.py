# -*- coding: utf-8 -*-
"""Adaptív szektorzene (spec 12.4): partitúra-generátor és rétegenkénti (L0–L4) render.

A partitúra determinisztikus: ugyanaz a (szektor, seed) ugyanazt a hangeseménylistát és bitre
ugyanazt a mintasort adja (rögzített numpy/scipy verzión). Forma: AABA, 4 × 8 ütem = 32 ütem.

Nyugodt, tanulást kísérő hangszerelés (0036-os döntés): nincs dob és shaker; a pulzus lassú arpeggio, a dallam
ritka és hosszú hangú, a ritmusréteg helyén puha mélyhang és két ütemenként egy lélegzetszerű zajhullám.
A tempó, a metrum és a hurokhossz változatlan, így a zenei motor ütemrácsa is.
"""
import numpy as np
import synth as S

MODES = {
    'ion': [0, 2, 4, 5, 7, 9, 11], 'mix': [0, 2, 4, 5, 7, 9, 10], 'dor': [0, 2, 3, 5, 7, 9, 10],
    'aeo': [0, 2, 3, 5, 7, 8, 10], 'lyd': [0, 2, 4, 6, 7, 9, 11],
}

# szektor: hangnem (MIDI alaphang), modus, tempó, metrum (ütésszám, osztás), A és B progresszió (fokok),
# hangszer rétegenként: L0 alap, L1 pulzus, L2 dallam, L3 ritmus, L4 teljesség
SECTOR_MUSIC = {
    1: dict(name='Rendezőpályaudvar', root=50, mode='mix', bpm=92, meter=(4, 2), A=[1, 7, 4, 1, 1, 7, 4, 5], B=[6, 4, 2, 5, 6, 4, 5, 5],
            L1='harp', L2='vibes', L3='breath', L4='strings', pad_cut=1200, seed=101),
    2: dict(name='Diszpécserközpont', root=57, mode='dor', bpm=84, meter=(4, 2), A=[1, 4, 1, 7, 1, 4, 3, 7], B=[4, 5, 1, 1, 4, 5, 7, 7],
            L1='epiano', L2='bell', L3='breath', L4='strings', pad_cut=900, seed=202),
    3: dict(name='Raktárváros', root=52, mode='aeo', bpm=100, meter=(4, 2), A=[1, 6, 7, 1, 1, 6, 4, 5], B=[4, 6, 7, 1, 4, 6, 7, 5],
            L1='vibes', L2='bell', L3='breath', L4='strings', pad_cut=1050, seed=303),
    4: dict(name='Postahivatal', root=55, mode='ion', bpm=96, meter=(4, 2), A=[1, 5, 6, 4, 1, 5, 4, 5], B=[6, 3, 4, 1, 6, 2, 4, 5],
            L1='harp', L2='bell', L3='breath', L4='strings', pad_cut=1350, seed=404),
    5: dict(name='Erdő', root=48, mode='lyd', bpm=72, meter=(2, 3), A=[1, 2, 1, 5, 1, 2, 6, 5], B=[4, 2, 1, 5, 4, 2, 5, 5],
            L1='harp', L2='vibes', L3='breath', L4='strings', pad_cut=950, seed=505),
    6: dict(name='Archívum', root=58, mode='ion', bpm=66, meter=(4, 2), A=[1, 3, 4, 5, 1, 3, 4, 1], B=[6, 4, 1, 5, 6, 4, 2, 5],
            L1='epiano', L2='vibes', L3='breath', L4='strings', pad_cut=800, seed=606),
    7: dict(name='Tervezőiroda', root=57, mode='ion', bpm=88, meter=(4, 2), A=[1, 4, 6, 5, 1, 4, 2, 5], B=[4, 5, 3, 6, 4, 5, 1, 1],
            L1='vibes', L2='epiano', L3='breath', L4='bell', pad_cut=1300, seed=707),
    8: dict(name='Jeltorony', root=49, mode='aeo', bpm=108, meter=(4, 2), A=[1, 6, 3, 7, 1, 6, 4, 5], B=[6, 7, 1, 1, 6, 7, 5, 5],
            L1='harp', L2='epiano', L3='breath', L4='bell', pad_cut=1100, seed=808),
    9: dict(name='Trezor', root=50, mode='aeo', bpm=80, meter=(4, 2), A=[1, 1, 6, 7, 1, 1, 4, 5], B=[6, 4, 6, 5, 6, 4, 2, 5],
            L1='vibes', L2='bell', L3='breath', L4='strings', pad_cut=750, seed=909),
}

# menütéma (S2-28): a 8A.4 egyetlen recept nélküli tétele; nyugodt, ütő nélküli hurok.
# F dúr (a szektorok egyikében sem használt alaphang), 76 BPM, 4/4, 16 ütem (4 + 4 + 4 + 4: A A B A).
# Hangszerelés csak a 8A.3 modelljeiből: pad + mélyhang (L0), puha FM-zongora arpeggio (L1),
# vibrafon-dallam (L2), puha mélyhang és lélegzet (L3), vonós + csillogás (L4).
# Nincs ének, beszéd; a lecsengés a hurok elejére hajtva (tail folding, lásd render_stems).
MENU_MUSIC = dict(name='Menü', root=53, mode='ion', bpm=76, meter=(4, 2), A=[1, 5, 6, 4], B=[6, 4, 5, 5],
                  L1='epiano', L2='vibes', L3='breath', L4='strings', pad_cut=850, seed=777,
                  section_bars=4, bars=16)

LAYERS = ['L0', 'L1', 'L2', 'L3', 'L4']
LAYER_NAMES = {'L0': 'alap (pad + mélyhang)', 'L1': 'pulzus (lassú arpeggio)', 'L2': 'dallam', 'L3': 'mélyhang + lélegzet', 'L4': 'teljesség (ellenszólam, csillogás)'}
STEM_LUFS = {'L0': -23.0, 'L1': -25.0, 'L2': -24.5, 'L3': -25.0, 'L4': -27.0}   # szólóban mért célhangosság
SEND = {'L0': 0.45, 'L1': 0.4, 'L2': 0.5, 'L3': 0.3, 'L4': 0.55}
PAN = {'pad': 0.0, 'L1': -0.35, 'L2': 0.3, 'bass': 0.0, 'L4': 0.4, 'shimmer': -0.45}


class Score:
    """Hangeseménylista: (réteg, hangszer, kezdet s, hossz s, MIDI vagy None, erősség, panoráma)."""

    def __init__(self, cfg, bars=32, seed=None):
        self.cfg = cfg
        self.rng = np.random.default_rng(cfg['seed'] if seed is None else seed)
        beats, sub = cfg['meter']
        self.beats, self.sub = beats, sub
        beat_s = 60.0 / cfg['bpm'] * (1.5 if sub == 3 else 1.0)  # 6/8: az ütés pontozott negyed
        self.step = beat_s / sub
        self.bar_s = beat_s * beats
        self.bars = bars
        self.length = self.bar_s * bars
        self.scale = MODES[cfg['mode']]
        self.ev = []
        form = cfg['A'] + cfg['A'] + cfg['B'] + cfg['A']
        self.prog = (form * ((bars + len(form) - 1) // len(form)))[:bars]
        self._compose()

    # --- harmónia
    def degree_pitch(self, deg, octave_base):
        i = deg - 1
        return octave_base + self.scale[i % 7] + 12 * (i // 7)

    def chord(self, deg, size=4):
        return [self.cfg['root'] + self.scale[(deg - 1 + 2 * k) % 7] + 12 * ((deg - 1 + 2 * k) // 7) for k in range(size)]

    def scale_pitches(self, lo, hi):
        out = []
        for o in range(-2, 4):
            for s in self.scale:
                p = self.cfg['root'] + 12 * o + s
                if lo <= p <= hi:
                    out.append(p)
        return sorted(out)

    def _add(self, layer, inst, t, dur, pitch, vel, pan):
        self.ev.append((layer, inst, float(t), float(dur), pitch, float(vel), float(pan)))

    def _hum(self, t, ms=6):
        return t + self.rng.uniform(-ms, ms) / 1000.0

    def _compose(self):
        r = self.rng
        prev = None
        n_steps = self.beats * self.sub
        every = self.sub * 2 if self.beats == 4 else self.sub      # arpeggio: félhang 4/4-ben, pontozott negyed 6/8-ban
        arps = [[0, 2, 1, 3], [0, 1, 2, 1], [0, 2, 3, 1], [2, 1, 0, 1]]
        arp = arps[int(r.integers(len(arps)))]
        per_bar = n_steps // every
        rhythms = [[1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0], [1, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0],
                   [0, 0, 1, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0], [1, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0]]
        motif_cache = {}
        mel_pool = self.scale_pitches(self.cfg['root'] + 10, self.cfg['root'] + 29)
        for b, deg in enumerate(self.prog):
            t0 = b * self.bar_s
            ch = self.chord(deg)
            # L0: pad – hangvezetés a legkisebb elmozdulással
            cands = []
            for inv in range(4):
                v = sorted([(p - self.cfg['root']) % 12 + self.cfg['root'] + (12 if k < inv else 0) for k, p in enumerate(ch)])
                cands.append(v)
            if prev is None:
                voicing = cands[0]
            else:
                voicing = min(cands, key=lambda v: sum(abs(a - c) for a, c in zip(v, prev)))
            prev = voicing
            for p in voicing:
                self._add('L0', 'pad', t0, self.bar_s, p, 0.7, 0.0)
            self._add('L0', 'drone', t0, self.bar_s, ch[0] - 24 if ch[0] - 24 >= 33 else ch[0] - 12, 0.5, 0.0)
            # L1: lassú arpeggio, hosszan zengő hangokkal
            for i in range(per_bar):
                p = voicing[arp[(b * per_bar + i) % len(arp)] % len(voicing)] + 12
                v = (0.6 if i == 0 else 0.5) * r.uniform(0.92, 1.04)
                self._add('L1', self.cfg['L1'], self._hum(t0 + i * every * self.step, 4), every * self.step * 1.8, p, v, PAN['L1'])
            # L3: puha, ütemnyi mélyhang és két ütemenként egy lélegzet (be- és kifújás)
            p = ch[0] - 12
            while p > self.cfg['root'] - 2:
                p -= 12
            self._add('L3', 'softbass', t0, self.bar_s - 0.2, p, 0.6, 0.0)
            if b % 2 == 0:
                self._add('L3', 'breath', t0, self.bar_s * 2, None, 0.6, 0.0)
            # L4: ellenszólam és csillogás
            if b % 2 == 0:
                tgt = ch[1] + 12 if r.random() < 0.6 else ch[3] + 12
                self._add('L4', self.cfg['L4'], t0, self.bar_s * 2 - 0.1, tgt, 0.6, PAN['L4'])
            if b % 4 == 0:
                self._add('L4', 'shimmer', t0 + self.step * 2, 3.0, ch[0] + 36, 0.3, PAN['shimmer'])
        # L2: dallam – ritka, kétütemes motívumok, az A-részekben ismételve (felismerhetőség)
        sec_len = 8
        for b0 in range(0, self.bars, 2):
            section = 'B' if (b0 // sec_len) % 4 == 2 else 'A'
            key = (section, (b0 % sec_len) // 2)
            if key not in motif_cache:
                rh = rhythms[int(r.integers(len(rhythms)))][:2 * n_steps]
                contour = [int(r.integers(-2, 3)) for _ in range(len(rh))]
                motif_cache[key] = (rh, contour)
            rh, contour = motif_cache[key]
            cur = None
            onsets = [k for k, on in enumerate(rh) if on]
            for j, k in enumerate(onsets):
                bar = b0 + k // n_steps
                if bar >= self.bars:
                    break
                ch = self.chord(self.prog[bar])
                strong = (k % n_steps) % (self.sub * 2) == 0
                if cur is None or strong:
                    tones = [p for p in mel_pool if (p - self.cfg['root']) % 12 in [(c - self.cfg['root']) % 12 for c in ch[:3]]]
                    base = cur if cur is not None else mel_pool[len(mel_pool) // 2]
                    cur = min(tones, key=lambda p: abs(p - base - contour[j]))
                else:
                    i = mel_pool.index(cur) if cur in mel_pool else len(mel_pool) // 2
                    cur = mel_pool[int(np.clip(i + contour[j], 0, len(mel_pool) - 1))]
                nxt = onsets[j + 1] if j + 1 < len(onsets) else 2 * n_steps
                dur = (nxt - k) * self.step
                # a dallam nem kezdődhet a hurok eleje előtt: a ritka rétegben a varratra eső hangindítás ugrásnak mérődne
                t = max(0.0, self._hum(b0 * self.bar_s + k * self.step, 5))
                self._add('L2', self.cfg['L2'], t, max(dur, self.step) + 0.8, cur, 0.6, PAN['L2'])


def _breath(rng, dur):
    """Lélegzet: sávszűrt zaj, lassú be- és kifújás burkolóval."""
    n = int(dur * S.FS)
    t = np.arange(n) / n
    env = np.sin(np.pi * t) ** 2
    return S.bp(S.noise(rng, n), 250, 1400) * env


def _softbass(rng, f, dur):
    """Puha mélyhang: szinusz és halk második felhang, lassú felfutással."""
    n = int((dur + 0.6) * S.FS)
    t = np.arange(n) / S.FS
    y = np.sin(2 * np.pi * f * t + rng.uniform(0, 6.28)) + 0.15 * np.sin(4 * np.pi * f * t)
    return S.lp(y * S.adsr(n, 0.25, 0.5, 0.8, 0.6, hold=dur), 500, 2)


def _voice(rng, inst, f, dur, vel, cfg):
    if inst == 'pad':
        return S.pad_voice(rng, f, dur, a=1.2, r=2.0, cutoff=cfg['pad_cut']) * 0.32
    if inst == 'drone':
        return S.bass(rng, f, dur, 0.5) * 0.6
    if inst == 'harp':
        return S.ks_pluck(rng, f, max(dur, 2.6), t60=3.2, bright=0.3) * 0.8 * vel
    if inst == 'epiano':
        return S.epiano(rng, f, max(dur, 2.4), vel * 0.7) * 0.55 * vel
    if inst == 'vibes':
        return S.vibes(rng, f, max(dur, 3.0)) * 0.6 * vel
    if inst == 'bell':
        return S.bell(rng, f, max(dur, 3.5)) * 0.35 * vel
    if inst == 'strings':
        return S.strings(rng, f, dur, a=1.2, r=1.6) * 0.28 * vel
    if inst == 'shimmer':
        return S.bell(rng, f, 3.2) * 0.12 * vel
    if inst == 'softbass':
        return _softbass(rng, f, dur) * vel
    if inst == 'breath':
        return _breath(rng, dur) * 0.5 * vel
    raise ValueError(inst)


def render_stems(score, tail=5.0, ir_seed=7):
    """Rétegenkénti sztereó render, terem-küldéssel, a lecsengés a hurok elejére hajtva (varrat nélküli hurok)."""
    cfg = score.cfg
    n_loop = int(round(score.length * S.FS))
    n_buf = n_loop + int(tail * S.FS)
    ir = S.room_ir(np.random.default_rng(ir_seed), t60=2.6, length=3.2)
    stems = {}
    for L in LAYERS:
        rng = np.random.default_rng(cfg['seed'] * 10 + LAYERS.index(L))
        dry = np.zeros((n_buf, 2))
        for (layer, inst, t, dur, pitch, vel, p) in score.ev:
            if layer != L:
                continue
            f = S.midi_hz(pitch) if pitch is not None else None
            y = _voice(rng, inst, f, dur, vel, cfg)
            i0 = int(round(t * S.FS))
            if i0 < 0:                    # a humanizálás miatt a hurok elé eső hang az előző kör végére kerül
                i0 += n_loop
            y = y[:max(0, n_buf - i0)].copy()
            k = min(len(y), 48); y[:k] *= np.linspace(0, 1, k)      # 1 ms-os felfutás: nincs indítási kattanás
            dry[i0:i0 + len(y)] += S.pan(y, p)
        wet = S.convolve_st(dry * SEND[L], ir)[:n_buf + len(ir)]
        mix = np.zeros((n_buf + len(ir), 2)); mix[:n_buf] += dry; mix[:len(wet)] += wet
        mix = S.hp(mix, 30, 2)
        loop = mix[:n_loop].copy()
        rest = mix[n_loop:]
        k = 0
        while k < len(rest):          # lecsengés-hajtogatás
            seg = rest[k:k + n_loop]
            loop[:len(seg)] += seg
            k += n_loop
        stems[L] = S.normalize_lufs(loop, STEM_LUFS[L])
    full = sum(stems.values())
    g = 10 ** ((MUSIC_LUFS - S.loudness(full)['I']) / 20)      # közös erősítés: a teljes keverék = MUSIC_LUFS
    return {L: x * g for L, x in stems.items()}


MUSIC_LUFS = -20.0


def state_mix(stems, state):
    """Világállapot (1–5) → aktív rétegek L0..L(state-1)."""
    out = np.zeros_like(stems['L0'])
    for L in LAYERS[:state]:
        out += stems[L]
    return out


def stinger(cfg, kind, seed=0):
    """Hangnemhez illesztett zenei jelzés; kind: correct | streak | mastery | worldstate."""
    rng = np.random.default_rng(cfg['seed'] * 100 + seed + {'correct': 1, 'streak': 2, 'mastery': 3, 'worldstate': 4}[kind])
    sc = Score(cfg, bars=1)
    ch = sc.chord(1)
    if kind == 'correct':
        notes = [(0.0, ch[0] + 12, 0.7), (0.07, ch[1] + 12, 0.65), (0.14, ch[2] + 12, 0.6)]
        n = int(1.3 * S.FS); y = np.zeros((n, 2))
        for t, p, v in notes:
            s = S.vibes(rng, S.midi_hz(p), 1.2) * v * 0.5
            i = int(t * S.FS); y[i:i + len(s)] += S.pan(s[:n - i], 0.2)[:n - i]
    elif kind == 'streak':
        n = int(1.8 * S.FS); y = np.zeros((n, 2))
        for j, k in enumerate([0, 1, 2, 3]):
            s = S.bell(rng, S.midi_hz(ch[k] + 24), 1.6) * 0.3
            i = int(j * 0.09 * S.FS); y[i:i + len(s)] += S.pan(s[:n - i], -0.3 + 0.2 * j)[:n - i]
    elif kind == 'mastery':
        n = int(3.6 * S.FS); y = np.zeros((n, 2))
        for p in ch:
            s = S.strings(rng, S.midi_hz(p + 12), 2.2, a=0.35, r=1.2)[:n] * 0.25
            y[:len(s)] += S.pan(s, 0.0)
        for j, p in enumerate([ch[0] + 24, ch[2] + 24, ch[0] + 36]):
            s = S.bell(rng, S.midi_hz(p), 2.8)[:n] * 0.22
            i = int((0.25 + 0.18 * j) * S.FS); y[i:i + len(s)] += S.pan(s[:n - i], 0.3 - 0.3 * j)[:n - i]
    else:  # worldstate
        n = int(5.0 * S.FS); y = np.zeros((n, 2)); t = np.arange(n) / S.FS
        riser = S.bp(S.noise(rng, n), 800, 9000) * np.clip(t / 3.0, 0, 1) ** 2 * (t < 3.05) * 0.12
        y += S.pan(riser, 0.0)
        for p in ch:
            s = S.pad_voice(rng, S.midi_hz(p + 12), 1.4, a=0.05, r=0.9, cutoff=2600)[:n] * 0.4
            i = int(3.0 * S.FS); y[i:i + len(s)] += S.pan(s[:n - i], 0.0)[:n - i]
        s = S.bell(rng, S.midi_hz(ch[0] + 36), 2.0)[:n] * 0.25
        i = int(3.0 * S.FS); y[i:i + len(s)] += S.pan(s[:n - i], 0.25)[:n - i]
    ir = S.room_ir(np.random.default_rng(7), t60=1.6)
    y = y + S.convolve_st(y * 0.3, ir)[:len(y)]
    fade = int(0.05 * S.FS); y[-fade:] *= np.linspace(1, 0, fade)[:, None]
    return y
