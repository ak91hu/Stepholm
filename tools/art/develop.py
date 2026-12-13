# -*- coding: utf-8 -*-
"""Development of rendered plates (decision 0033): a shadow curve for the world states whose light is so low that the
photo gate finds more than 10 % crushed pixels. It opens the shadows that the render does contain; tones above half
brightness stay. The plate and the sprites of that state get the same curve, so the objects keep matching the scene.

build_all.py uses it for new renders. For finished renders:
    python tools/art/develop.py --work <build/art>     plates again from the untouched PNG masters, sprites in place (once)
"""
import argparse
import glob
import json
import os

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
# plate id -> exponent of the shadow curve (1 = unchanged)
SHADOWS = {'warehouse_w4': 0.7, 'post_w1': 0.6, 'post_w4': 0.6}
LUMA = (0.2126, 0.7152, 0.0722)


def curve(rgb, gamma):
    """rgb: float array 0-1; hue and highlights are kept, luminance below 0.5 follows Y ** gamma towards black."""
    import numpy as np
    y = rgb @ np.array(LUMA)
    k = np.clip(y / 0.5, 0, 1)
    lifted = np.maximum(y, y ** gamma * (1 - k) + y * k)
    return np.clip(rgb * (lifted / np.maximum(y, 1e-4))[..., None], 0, 1)


def plate(im, name):
    """Developed copy of a plate image; unchanged when the state needs no curve."""
    import numpy as np
    from PIL import Image
    if name not in SHADOWS:
        return im
    a = np.asarray(im).astype(np.float32) / 255
    return Image.fromarray(np.round(curve(a, SHADOWS[name]) * 255).astype(np.uint8))


def sprite(path, meta, name):
    """Applies the curve to a premultiplied sprite once; the JSON remembers it."""
    import numpy as np
    from PIL import Image
    if name not in SHADOWS or 'develop' in meta or meta['blend'] != 'premultiplied':
        return False
    a = np.asarray(Image.open(path).convert('RGBA')).astype(np.float32) / 255
    alpha = a[..., 3:4]
    colour = np.where(alpha > 0, a[..., :3] / np.maximum(alpha, 1e-4), 0)
    out = np.concatenate([np.minimum(curve(np.clip(colour, 0, 1), SHADOWS[name]) * alpha, alpha), alpha], axis=-1)
    out = np.round(out * 255).astype(np.uint8)
    out[out[..., 3] == 0] = 0
    Image.fromarray(out, 'RGBA').save(path, optimize=True)
    meta['develop'] = SHADOWS[name]
    return True


if __name__ == '__main__':
    import artkit as K
    from PIL import Image
    ap = argparse.ArgumentParser()
    ap.add_argument('--work', default=os.path.join(ROOT, 'build', 'art'))
    work = ap.parse_args().work
    for name in SHADOWS:
        sector, world = name.split('_w')
        src = os.path.join(work, sector, name + '.png')
        tmp = os.path.join(ROOT, 'build', 'develop')
        os.makedirs(tmp, exist_ok=True)
        K.save_plate_set(src, src[:-4] + '_alpha.png', os.path.join(ROOT, 'assets', 'plates', sector), tmp, name)
        n = 0
        for js in sorted(glob.glob(os.path.join(ROOT, 'assets', 'sprites', sector, '*_w%s.json' % world))):
            meta = json.load(open(js, encoding='utf-8'))
            if sprite(js[:-5] + '.png', meta, name):
                with open(js, 'w', encoding='utf-8') as f:
                    json.dump(meta, f, indent=1)
                n += 1
        print(name, 'plate developed,', n, 'sprites')
