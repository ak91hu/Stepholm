import os, sys, json
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))) if os.path.basename(os.path.dirname(os.path.abspath(__file__))) == 'gate' else os.path.dirname(os.path.abspath(__file__)))
import lib3d as L
import scenes2 as S
import railyard as R
import forest2 as F
out = {}
def run(name, fn):
    fn()
    if "--norm" in sys.argv: L.normalize_materials()
    issues, nl = L.lint()
    out[name] = dict(issues=issues, lights=nl)
    print('LINT', name, nl, issues)
for sc in ['dispatch', 'warehouse', 'postoffice', 'archive', 'drafting', 'tower', 'vault', 'diorama']:
    run(sc, S.SCENES[sc])
run('railyard_game', lambda: R.build([2, 4, 5, 6, None, 3], key_value=1, key_slot=5, compare_slot=4, cam='game'))
run('railyard_run', lambda: R.build([1, 4, 6, None, 3, 2], key_value=5, key_slot=4, compare_slot=3, cam='game', world=4))
run('railyard_detail', lambda: R.build([1, 2, 3, 4, 5, 6], cam='detail'))
for w in (1, 2, 3, 4, 5):
    run('railyard_plate_w%d' % w, lambda w=w: R.build([None] * 6, cam='game', world=w))
for w in (1, 2, 3, 4, 5):
    run('railyard_menu_w%d' % w, lambda w=w: R.build([5, 2, 4, 6, 1, 3], cam='menu', world=w))
run('forest', lambda: F.build())
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import lint_s2s4  # noqa: E402  (S2-S4 sector plates with their sprite objects)
lint_s2s4.run_all(run)
json.dump(out, open(sys.argv[-1], 'w'), indent=1)
