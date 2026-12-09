"""Photoreal gate image metrics (5.12): micro-detail and tone.
Usage: python3 metrics.py img1.png [img2 ...]  -> JSON lines
Micro-detail: luminance (Rec.709, 8-bit), 3x3 Laplacian, variance per 200x200 window
on the 1600x900 plate; reports the 10th percentile over non-sky windows.
Sky windows: mean luminance > 170 and Laplacian variance < 5 (smooth bright sky).
Tone: share of pixels with any channel >= 254 (highlight clipping) and of luminance <= 2 (crushed)."""
import os, sys, json
import numpy as np
from PIL import Image

def lap_var_windows(L, win=200):
    k = np.array([[0, 1, 0], [1, -4, 1], [0, 1, 0]], float)
    from numpy.lib.stride_tricks import sliding_window_view
    P = np.pad(L, 1, mode='edge')
    sw = sliding_window_view(P, (3, 3))
    lap = (sw * k).sum(axis=(-1, -2))
    H, W = L.shape
    out = []
    for y in range(0, H - win + 1, win):
        for x in range(0, W - win + 1, win):
            out.append((lap[y:y + win, x:x + win].var(), L[y:y + win, x:x + win].mean()))
    return out

def measure(path, mask=None):
    """mask: optional sky-alpha image (alpha 0 = sky). Without mask, smooth bright windows count as sky."""
    im = Image.open(path).convert('RGB')
    if im.size != (1600, 900):
        im = im.resize((1600, int(1600 * im.size[1] / im.size[0])), Image.LANCZOS)
    a = np.asarray(im).astype(float)
    L = 0.2126 * a[..., 0] + 0.7152 * a[..., 1] + 0.0722 * a[..., 2]
    w = lap_var_windows(L)
    if mask is not None:
        al = np.asarray(Image.open(mask).convert('RGBA').resize(im.size, Image.NEAREST))[..., 3].astype(float) / 255
        sky = [al[y:y + 200, x:x + 200].mean() < 0.5 for y in range(0, 900 - 199, 200) for x in range(0, 1600 - 199, 200)]
        nonsky = [v for (v, m), s_ in zip(w, sky) if not s_]
    else:
        nonsky = [v for v, m in w if not (m > 170 and v < 5)]
    p10 = float(np.percentile(nonsky, 10)) if nonsky else 0.0
    med = float(np.median(nonsky)) if nonsky else 0.0
    clip = float((a.max(axis=-1) >= 254).mean() * 100)
    crush = float((L <= 2).mean() * 100)
    return dict(file=path.split('/')[-1], windows=len(w), sky=len(w) - len(nonsky), lapvar_p10=round(p10, 1), lapvar_median=round(med, 1), clip_pct=round(clip, 3), crush_pct=round(crush, 3))

if __name__ == '__main__':
    for p in sys.argv[1:]:
        print(json.dumps(measure(p)))
