"""Sector registry for the combined S2-S4 art build (build_all.py), bpy-free.

Every sector: the scene module, the scripts whose hash stamps its assets, plate ids per world, and a data-driven sprite list.
Adding a sprite = adding an entry here (and its builder case in the scene module); build_all renders only the missing ones.
Decision record: docs/decisions/0010-combined-render-s2-s4.md.
"""

COMMON = ['tools/art/lib3d.py', 'tools/art/artkit.py']

# expected seconds at full quality (3200 x 1440, 40 / 32 samples) on the reference laptop (i5-8250U, 8 threads);
# calibrated from the S1 measurements (rail plate 1630-2090 s, world 1 with ground fog 6204 s, rail sprite ~52 s)
# and the preview runs scaled by pixels x samples (docs/decisions/0010).
SECTORS = {
    'rail_menu': dict(
        sprint=2, module='rail_sort', title='Rendezőpályaudvar – főmenü', plate_dir='rail', sprite_dir=None,
        scripts=COMMON + ['tools/art/railyard.py', 'tools/art/rail_sort.py'],
        worlds=[1, 2, 3, 4, 5], plate='rail_menu_w{w}', variant='menu',
        est_plate={1: 6300, 2: 1750, 3: 1800, 4: 2050, 5: 2300}, est_sprite=0),
    'rail_sort': dict(
        sprint=2, module='rail_sort', title='Rendezőpályaudvar – mellékvágányok és edények', plate_dir='rail', sprite_dir='rail_sort',
        scripts=COMMON + ['tools/art/railyard.py', 'tools/art/rail_sort.py'],
        worlds=[1, 2, 3, 4, 5], plate='rail_sort_w{w}', variant='sort',
        sprite_worlds={1: 1, 2: 3, 3: 3, 4: 4, 5: 5},
        est_plate={1: 6500, 2: 1850, 3: 1900, 4: 2150, 5: 2300}, est_sprite=34),
    'map': dict(
        sprint=2, module='map_scene', title='Szektortérkép (dioráma)', plate_dir='map', sprite_dir='map',
        scripts=COMMON + ['tools/art/scenes2.py', 'tools/art/map_scene.py'],
        worlds=[0], plate='diorama', variant='map', sprite_worlds={0: 0},
        est_plate={0: 1100}, est_sprite=45),
    'dispatch': dict(
        sprint=3, module='dispatch', title='Diszpécserközpont', plate_dir='dispatch', sprite_dir='dispatch',
        scripts=COMMON + ['tools/art/scenes2.py', 'tools/art/interior.py', 'tools/art/dispatch.py'],
        worlds=[1, 2, 3, 4, 5], plate='dispatch_w{w}', variant='game',
        sprite_worlds={1: 1, 2: 2, 3: 3, 4: 4, 5: 5},
        est_plate={1: 1700, 2: 1700, 3: 1700, 4: 1700, 5: 1800}, est_sprite=14),
    'warehouse': dict(
        sprint=4, module='warehouse', title='Raktárváros', plate_dir='warehouse', sprite_dir='warehouse',
        scripts=COMMON + ['tools/art/scenes2.py', 'tools/art/interior.py', 'tools/art/warehouse.py'],
        worlds=[1, 2, 3, 4, 5], plate='warehouse_w{w}', variant='game',
        sprite_worlds={1: 1, 2: 2, 3: 3, 4: 4, 5: 5},
        est_plate={1: 2300, 2: 1700, 3: 1700, 4: 1700, 5: 1700}, est_sprite=16),
    'post': dict(
        sprint=4, module='postoffice', title='Postahivatal', plate_dir='post', sprite_dir='post',
        scripts=COMMON + ['tools/art/scenes2.py', 'tools/art/interior.py', 'tools/art/postoffice.py'],
        worlds=[1, 2, 3, 4, 5], plate='post_w{w}', variant='game',
        sprite_worlds={1: 1, 2: 2, 3: 3, 4: 4, 5: 5},
        est_plate={1: 1500, 2: 1500, 3: 1500, 4: 1500, 5: 1600}, est_sprite=12),
}
ORDER = ['rail_menu', 'map', 'rail_sort', 'dispatch', 'warehouse', 'post']
SPRINT_SECTORS = {2: ['rail_menu', 'rail_sort', 'map'], 3: ['dispatch'], 4: ['warehouse', 'post']}
WORLD_NAMES = {0: 'Dioráma', 1: 'Hajnal', 2: 'Reggel', 3: 'Nappali üzem', 4: 'Esti műszak', 5: 'Éjszakai teljes üzem'}
REFERENCE = (0, 2, 3)

# ---------------------------------------------------------------- data-driven sprite sets
# rail_sort: sidings L and R (5 positions each, merge-sort auxiliary arrays and counting-sort output B; the gdx PlateLayout
# spreads longer arrays), value colours 1-8 as on the main track, the infinity sentinel container at every siding position,
# and the bucket fill levels 1-4 (level 0 = the empty bin of the plate).
SIDING_POSITIONS = 5
VALUES = range(1, 9)
BINS = 10
FILL_LEVELS = range(1, 5)
DISPATCH_POSITIONS = 15      # heap tree (4 levels) and the ranking row of 15 cells
WAREHOUSE_BAYS = 12          # memory cells 1-12 + the sentinel bay 0
POST_COMPARTMENTS = 13       # m <= 13 compartments, numbered 0-12
POST_CHAIN_DEPTH = 3         # chain links below the head letter; longer chains get a vector "+n" badge
DOMES = range(2, 10)         # sector 1 (Rendezőpályaudvar) is never locked


def sprite_specs(sector):
    """Ordered list of sprite specs (dict with 'name' and builder parameters) for one sector, world-independent."""
    out = []
    if sector == 'rail_sort':
        for side in 'LR':
            for i in range(1, SIDING_POSITIONS + 1):
                for v in VALUES:
                    out.append(dict(name='sid%s%d_v%d' % (side, i, v), kind='siding', side=side, pos=i, value=v))
        for side in 'LR':
            for i in range(1, SIDING_POSITIONS + 1):
                out.append(dict(name='sid%s%d_inf' % (side, i), kind='sentinel', side=side, pos=i))
        for b in range(BINS):
            for f in FILL_LEVELS:
                out.append(dict(name='bin%d_f%d' % (b, f), kind='fill', bin=b, level=f))
    elif sector == 'map':
        for s in DOMES:
            out.append(dict(name='dome_s%d' % s, kind='dome', sector=s))
    elif sector == 'dispatch':
        for i in range(1, DISPATCH_POSITIONS + 1):
            out.append(dict(name='bulb_p%d' % i, kind='bulb', pos=i))
        for i in range(1, DISPATCH_POSITIONS + 1):
            out.append(dict(name='glow_p%d' % i, kind='glow', pos=i))
        for i in range(1, DISPATCH_POSITIONS + 1):
            out.append(dict(name='card_c%d' % i, kind='card', pos=i))
    elif sector == 'warehouse':
        out.append(dict(name='sentinel_b0', kind='sentinel', bay=0))
        for b in range(1, WAREHOUSE_BAYS + 1):
            out.append(dict(name='crate_b%d' % b, kind='crate', bay=b))
    elif sector == 'post':
        out.append(dict(name='letter_counter', kind='counter'))
        for c in range(POST_COMPARTMENTS):
            out.append(dict(name='letter_c%d' % c, kind='letter', comp=c))
        for c in range(POST_COMPARTMENTS):
            for d in range(1, POST_CHAIN_DEPTH + 1):
                out.append(dict(name='chain_c%d_d%d' % (c, d), kind='chain', comp=c, depth=d))
        for c in range(POST_COMPARTMENTS):
            out.append(dict(name='deleted_c%d' % c, kind='deleted', comp=c))
        for c in range(POST_COMPARTMENTS):
            out.append(dict(name='cover_c%d' % c, kind='cover', comp=c))
    return out


def plate_id(sector, world):
    return SECTORS[sector]['plate'].format(w=world)


def sprite_worlds(sector):
    """Worlds that get their own sprite render (the others reuse a lit-alike world, spec 13: 'a sprite-ok közösek, ha a fény engedi')."""
    m = SECTORS[sector].get('sprite_worlds')
    return sorted(set(m.values())) if m else []
