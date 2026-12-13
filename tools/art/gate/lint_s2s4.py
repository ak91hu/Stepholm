"""Material / light / camera lint (spec 9.2) for the S2-S4 scenes: every plate scene in every world state, with all of its
sprite objects placed (the sprite materials are linted too). Also called by lint_all.py.

Usage: <bpy-python> tools/art/gate/lint_s2s4.py [--norm] [--sectors rail_menu,map,...] [--worlds 3] out.json
"""
import importlib
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.dirname(HERE))
import sectors as SEC  # noqa: E402


def scenes(sector_names=None, worlds=None):
    """(name, builder) pairs; the builder makes the scene and places every sprite of the sector."""
    out = []
    for s in SEC.ORDER:
        if sector_names and s not in sector_names:
            continue
        cfg = SEC.SECTORS[s]
        for w in cfg['worlds']:
            if worlds and w not in worlds and w != 0:
                continue

            def builder(s=s, w=w, cfg=cfg):
                mod = importlib.import_module(cfg['module'])
                ctx = mod.build(w, cfg['variant'])
                if cfg.get('sprite_dir'):
                    for sp in SEC.sprite_specs(s):
                        mod.add_sprite(ctx, sp)
            out.append((SEC.plate_id(s, w), builder))
    return out


def run_all(run, sector_names=None, worlds=None):
    for name, fn in scenes(sector_names, worlds):
        run(name, fn)


if __name__ == '__main__':
    import lib3d as L
    args = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else sys.argv[1:]
    names = None
    worlds = None
    for i, a in enumerate(args):
        if a == '--sectors':
            names = args[i + 1].split(',')
        if a == '--worlds':
            worlds = [int(x) for x in args[i + 1].split(',')]
    res = {}

    def run(name, fn):
        fn()
        if '--norm' in args:
            L.normalize_materials()
        issues, nl = L.lint()
        res[name] = dict(issues=issues, lights=nl)
        print('LINT', name, nl, issues, flush=True)
    run_all(run, names, worlds)
    with open(args[-1], 'w', encoding='utf-8') as f:
        json.dump(res, f, indent=1)
    print('LINT_S2S4', len(res), 'scenes', sum(len(v['issues']) for v in res.values()), 'issues')
