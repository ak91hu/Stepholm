# -*- coding: utf-8 -*-
"""Ábrák a hangspecifikációhoz — kizárólag a ténylegesen renderelt referencia-hangokból mérve.

Használat: python3 tools/audio/figures.py <out mappa> <kép mappa>
"""
import json
import os
import sys

import matplotlib
matplotlib.use('Agg')
import matplotlib.pyplot as plt                 # noqa: E402
from matplotlib.colors import LinearSegmentedColormap  # noqa: E402
import numpy as np                              # noqa: E402
import scipy.io.wavfile as W                    # noqa: E402
from scipy import signal                        # noqa: E402

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import synth as S                               # noqa: E402

TXT, TXT2, GRID = '#191919', '#666666', '#e6e2da'
CAT = ['#257de0', '#f47230', '#00b894', '#f2a600', '#ee7fac']
ORD = ['#84b9f3', '#519ced', '#2370cd', '#1757ac', '#0e3d7e']
SEQ = LinearSegmentedColormap.from_list('seq', ['#ffffff', '#cce3fd', '#84b9f3', '#338ced', '#1b64be', '#0e3d7e', '#06204a'])
plt.rcParams.update({'font.family': 'Inter', 'font.size': 7.5, 'axes.edgecolor': GRID, 'axes.labelcolor': TXT2, 'xtick.color': TXT2,
                     'ytick.color': TXT2, 'axes.titlesize': 8, 'axes.titleweight': 'semibold', 'axes.titlecolor': TXT,
                     'axes.spines.top': False, 'axes.spines.right': False, 'axes.grid': False, 'savefig.dpi': 220})


def read(root, name):
    fs, x = W.read(os.path.join(root, 'master', name + '.wav'))
    return x if x.ndim == 2 else x[:, None]


def piano_roll(res, path):
    ev = res['rail_score']['piano_roll']
    names = {'L0': 'L0 alap', 'L1': 'L1 pulzus', 'L2': 'L2 dallam', 'L3': 'L3 ritmus', 'L4': 'L4 teljesség'}
    fig, ax = plt.subplots(figsize=(7.2, 2.35))
    rows = ['L4', 'L3', 'L2', 'L1', 'L0']
    for r, L in enumerate(rows):
        e = [x for x in ev if x[0] == L]
        ps = [x[4] for x in e if x[4] is not None]
        lo, hi = (min(ps), max(ps)) if ps else (0, 1)
        for (_, inst, t, d, p) in e:
            y = r + 0.12 + 0.76 * ((p - lo) / max(1, hi - lo) if p is not None else {'kick': 0.05, 'brush': 0.45, 'shaker': 0.85}.get(inst, 0.5))
            ax.plot([t, t + min(d, 6)], [y, y], color=CAT[4 - r], lw=1.1, solid_capstyle='butt')
    bar = res['rail_score']['seconds'] / res['rail_score']['bars']
    for k in range(0, 33, 8):
        ax.axvline(k * bar, color=GRID, lw=0.8, zorder=0)
        if k < 32:
            ax.text(k * bar + 0.4, 5.05, 'AABA'[k // 8], color=TXT2, fontsize=7, va='bottom')
    ax.set_yticks([r + 0.5 for r in range(5)]); ax.set_yticklabels([names[L] for L in rows], color=TXT)
    ax.set_xlim(0, res['rail_score']['seconds']); ax.set_ylim(0, 5.4)
    ax.set_xlabel('idő (s) — 32 ütem, %d BPM; a sávon belül a függőleges hely a hangmagasság' % res['rail_score']['bpm'])
    ax.tick_params(axis='y', length=0)
    fig.tight_layout(); fig.savefig(path); plt.close(fig)


def short_term(root, res, path):
    fig, ax = plt.subplots(figsize=(3.55, 2.3))
    ends = []
    for s in range(1, 6):
        x = read(root, 'mus_rail_state%d' % s)
        y = S._kweight(x)
        win, hop = int(3 * S.FS), int(0.5 * S.FS)
        z = S._block_power(y, win, hop)
        t = np.arange(len(z)) * 0.5 + 3.0
        L = -0.691 + 10 * np.log10(z)
        ax.plot(t, L, color=ORD[s - 1], lw=1.4)
        ends.append([L[-12:].mean(), s])
    ends.sort()
    for k in range(1, len(ends)):                   # címkék szétválasztása (min. 0,55 LU)
        ends[k][0] = max(ends[k][0], ends[k - 1][0] + 0.55)
    for yv, s in ends:
        ax.text(t[-1] + 1.0, yv, '%d. állapot' % s, color=TXT, fontsize=6.6, va='center')
    ax.set_xlabel('idő (s)'); ax.set_ylabel('rövid távú hangosság (LUFS, 3 s)')
    ax.set_xlim(0, t[-1] + 16); ax.grid(axis='y', color=GRID, lw=0.6); ax.set_axisbelow(True)
    ax.set_title('Világállapotok keveréke (1–5)', loc='left')
    fig.tight_layout(); fig.savefig(path); plt.close(fig)


def spectro(ax, x, fmax=16000, dur=None, vmin=-90):
    m = x.mean(axis=1)
    if dur:
        m = m[:int(dur * S.FS)]
    f, t, Z = signal.spectrogram(m, S.FS, nperseg=2048, noverlap=1536, window='hann', scaling='spectrum')
    Z = 10 * np.log10(Z + 1e-14); Z -= Z.max()
    k = f <= fmax
    ax.pcolormesh(t, f[k] / 1000, Z[k], cmap=SEQ, vmin=vmin, vmax=0, shading='auto', rasterized=True)
    return Z


def spec_mix(root, path):
    fig, ax = plt.subplots(figsize=(3.55, 2.3))
    spectro(ax, read(root, 'mus_rail_state5'), fmax=12000, dur=20.9)
    ax.set_ylabel('frekvencia (kHz)'); ax.set_xlabel('idő (s) — az első 8 ütem')
    ax.set_title('5. állapot, spektrogram (dB a csúcshoz)', loc='left')
    fig.tight_layout(); fig.savefig(path); plt.close(fig)


def spec_sfx(root, res, path):
    ids = ['rail_wheel_squeal', 'rail_buffer_clank', 'rail_crane_start', 'rail_crane_loop', 'rail_crane_stop', 'rail_container_thud', 'rail_shunt_horn']
    lab = {i['id']: i.get('desc', i['id']) for i in res['items']}
    fig, axs = plt.subplots(1, 7, figsize=(7.2, 1.75), sharey=True)
    for ax, i in zip(axs, ids):
        spectro(ax, read(root, i), fmax=8000)
        ax.set_title(lab[i].split(' (')[0], loc='left', fontsize=6.6)
        ax.tick_params(labelsize=6)
    axs[0].set_ylabel('kHz')
    fig.supxlabel('idő (s)', fontsize=7, color=TXT2)
    fig.tight_layout(); fig.savefig(path); plt.close(fig)


def seam(root, path):
    x = read(root, 'mus_rail_state5')[:, 0]
    k = int(0.012 * S.FS)
    y = np.concatenate([x[-k:], x[:k]])
    t = (np.arange(len(y)) - k) / S.FS * 1000
    fig, ax = plt.subplots(figsize=(3.55, 1.65))
    ax.plot(t, y, color=CAT[0], lw=0.9)
    ax.axvline(0, color=TXT2, lw=0.8, ls=(0, (3, 2)))
    ax.text(0.4, ax.get_ylim()[1] * 0.85, 'hurokpont', color=TXT, fontsize=7)
    ax.set_xlabel('idő a hurokponthoz képest (ms) — vége | eleje'); ax.set_yticks([])
    ax.set_title('Varrat: a hurok vége és eleje egymás után', loc='left')
    fig.tight_layout(); fig.savefig(path); plt.close(fig)


if __name__ == '__main__':
    root, img = sys.argv[1], sys.argv[2]
    os.makedirs(img, exist_ok=True)
    res = json.load(open(os.path.join(root, 'gate_audio.json'), encoding='utf-8'))
    piano_roll(res, os.path.join(img, 'aud_pianoroll.png'))
    short_term(root, res, os.path.join(img, 'aud_states.png'))
    spec_mix(root, os.path.join(img, 'aud_spec_mix.png'))
    spec_sfx(root, res, os.path.join(img, 'aud_spec_sfx.png'))
    seam(root, os.path.join(img, 'aud_seam.png'))
    print('figures ok')
