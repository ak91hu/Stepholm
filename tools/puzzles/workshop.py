# -*- coding: utf-8 -*-
"""Feladatműhely – referencia-prototípus (spec 4.12–4.15): saját, kétrészes feladatok generátorral,
naiv és hatékony referencia-megoldással, műveletszámlálással.

Minden feladat eredeti (saját történet, saját bemenet-formátum); külső versenyfeladat szövege vagy
bemenete nem része a játéknak. Ugyanaz a (feladat, seed, méret) ugyanazt a bemenetet és választ adja.

Használat: python3 tools/puzzles/workshop.py <kimenet.json>
"""
import json
import random
import sys
from collections import defaultdict


# ---------------------------------------------------------------- P01 Vágányfoglalás (K04 intervallum-söprés)
def gen_tracks(seed, n, q, span, lens=(0.0004, 0.002, 0.01, 0.03)):
    r = random.Random(seed)
    res = []
    for _ in range(n):
        a = r.randrange(0, span)
        ln = int(span * r.choice(lens) * r.random()) + 1
        res.append((a, min(span - 1, a + ln)))
    qs = [r.randrange(0, span) for _ in range(q)]
    txt = '\n'.join('%d-%d' % iv for iv in res) + '\n\n' + '\n'.join(map(str, qs)) + '\n'
    return dict(text=txt, reservations=res, queries=qs, span=span)


def tracks_part1_naive(d, ops):
    hit = 0
    for x in d['queries']:
        for a, b in d['reservations']:
            ops[0] += 1
            if a <= x <= b:
                hit += 1
                break
    return hit


def merge(ivs, ops):
    s = sorted(ivs)
    ops[0] += len(s) * max(1, len(s).bit_length())          # rendezés: n log n összehasonlítás (felső becslés)
    out = []
    for a, b in s:
        ops[0] += 1
        if out and a <= out[-1][1] + 1:
            out[-1][1] = max(out[-1][1], b)
        else:
            out.append([a, b])
    return out


def tracks_part1_fast(d, ops):
    m = merge(d['reservations'], ops)
    import bisect
    starts = [a for a, _ in m]
    hit = 0
    for x in d['queries']:
        i = bisect.bisect_right(starts, x) - 1
        ops[0] += max(1, len(starts).bit_length())
        if i >= 0 and m[i][0] <= x <= m[i][1]:
            hit += 1
    return hit


def tracks_part2_fast(d, ops):
    """2. rész: a leghosszabb szabad (foglalatlan) szakasz hossza a [0, span) vonalon."""
    m = merge(d['reservations'], ops)
    best, prev = 0, -1
    for a, b in m:
        ops[0] += 1
        best = max(best, a - prev - 1)
        prev = b
    return max(best, d['span'] - 1 - prev)


def tracks_part2_naive_ops(d):
    """A naiv megoldás minden pozíciót megvizsgál minden foglalással szemben: span · n művelet (nem futtatjuk)."""
    return d['span'] * len(d['reservations'])


# ---------------------------------------------------------------- P02 Jelárbóc-hálózat (K07 unió–holtpont, Kruskal)
def gen_masts(seed, n, box):
    r = random.Random(seed)
    pts = set()
    while len(pts) < n:
        pts.add((r.randrange(box), r.randrange(box)))
    pts = sorted(pts)
    r.shuffle(pts)
    return dict(text='\n'.join('%d,%d' % p for p in pts) + '\n', points=pts)


class DSU:
    def __init__(self, n, ops):
        self.p, self.s, self.ops = list(range(n)), [1] * n, ops

    def find(self, x):
        while self.p[x] != x:
            self.ops[0] += 1
            self.p[x] = self.p[self.p[x]]
            x = self.p[x]
        return x

    def union(self, a, b):
        a, b = self.find(a), self.find(b)
        if a == b:
            return False
        if self.s[a] < self.s[b]:
            a, b = b, a
        self.p[b] = a
        self.s[a] += self.s[b]
        return True


def mast_edges(pts, ops):
    n = len(pts)
    e = []
    for i in range(n):
        xi, yi = pts[i]
        for j in range(i + 1, n):
            ops[0] += 1
            e.append((abs(xi - pts[j][0]) + abs(yi - pts[j][1]), i, j))
    e.sort()
    ops[0] += len(e) * max(1, len(e).bit_length())
    return e


def masts_part1(d, limit, ops):
    """1. rész: hány külön hálózat marad, ha csak a limit-nél rövidebb kábeleket húzzuk be?"""
    pts = d['points']
    dsu = DSU(len(pts), ops)
    comps = len(pts)
    for w, i, j in mast_edges(pts, ops):
        if w >= limit:
            break
        if dsu.union(i, j):
            comps -= 1
    return comps


def masts_part2(d, ops):
    """2. rész: a minimális teljes kábelhossz, amellyel minden árboc egy hálózatba kerül (Kruskal)."""
    pts = d['points']
    dsu = DSU(len(pts), ops)
    total, used = 0, 0
    for w, i, j in mast_edges(pts, ops):
        if dsu.union(i, j):
            total += w
            used += 1
            if used == len(pts) - 1:
                break
    return total


def masts_part2_naive_ops(n):
    """Naiv: minden lépésben újra megkeresi a legrövidebb, két hálózatot összekötő kábelt az összes pár közül
    (és hálózat-azonosítást BFS-sel): (n − 1) · n(n − 1)/2 párvizsgálat."""
    return (n - 1) * n * (n - 1) // 2


# ---------------------------------------------------------------- P03 Levélútvonalak (K11 DAG, memoizált DFS)
def gen_sorters(seed, layers, width, fan):
    r = random.Random(seed)
    names = ['BE']
    lay = [['BE']]
    for k in range(layers):
        row = ['G%02d%02d' % (k, i) for i in range(width)]
        lay.append(row)
        names += row
    lay.append(['KI'])
    g = defaultdict(list)
    for k in range(len(lay) - 1):
        for u in lay[k]:
            nxt = set()
            for _ in range(fan):
                j = k + 1 + (1 if r.random() < 0.15 and k + 2 < len(lay) else 0)
                nxt.add(r.choice(lay[j]))
            g[u] = sorted(nxt)
    mid = lay[len(lay) // 2]
    customs = mid[r.randrange(len(mid))]
    late = lay[min(len(lay) // 2 + 1, len(lay) - 2)]
    broken = late[r.randrange(len(late))]
    txt = '\n'.join('%s: %s' % (u, ' '.join(g[u])) for u in sorted(g)) + '\n'
    return dict(text=txt, graph=dict(g), customs=customs, broken=broken)


def count_paths(g, s, t, avoid, ops, memo=None):
    memo = {} if memo is None else memo

    def rec(u):
        if u == avoid:
            return 0
        if u == t:
            return 1
        if u in memo:
            return memo[u]
        tot = 0
        for v in g.get(u, []):
            ops[0] += 1
            tot += rec(v)
        memo[u] = tot
        return tot
    sys.setrecursionlimit(10000)
    return rec(s)


def sorters_part1(d, ops):
    return count_paths(d['graph'], 'BE', 'KI', None, ops)


def sorters_part2(d, ops):
    """2. rész: az útvonalak száma, amelyek átmennek a vámállomáson, és elkerülik a hibás gépet."""
    g, c, x = d['graph'], d['customs'], d['broken']
    return count_paths(g, 'BE', c, x, ops) * count_paths(g, c, 'KI', x, ops)


def main(out):
    res = {'puzzles': []}
    # P01 – példa (Megértés) és teljes bemenet (Saját kód)
    for tier, (seed, n, q, span, lens) in (('példa', (9, 6, 8, 60, (0.1, 0.2, 0.3))), ('teljes', (20261201, 240, 1500, 4 * 10 ** 14, (0.0004, 0.002, 0.01, 0.03)))):
        d = gen_tracks(seed, n, q, span, lens)
        o1, o2, o3 = [0], [0], [0]
        p1n = tracks_part1_naive(d, o1)
        p1f = tracks_part1_fast(d, o2)
        p2 = tracks_part2_fast(d, o3)
        assert p1n == p1f
        res['puzzles'].append(dict(id='P01', tier=tier, seed=seed, size=dict(n=n, q=q, span=span), bytes=len(d['text'].encode()),
                                   part1=p1f, part2=p2, ops=dict(p1_naive=o1[0], p1_fast=o2[0], p2_fast=o3[0], p2_naive=tracks_part2_naive_ops(d)),
                                   sample=d['text'] if tier == 'példa' else None))
    # P02
    for tier, (seed, n, box, limit) in (('példa', (2, 8, 12, 4)), ('teljes', (20261205, 2000, 100000, 1500))):
        d = gen_masts(seed, n, box)
        o1, o2 = [0], [0]
        p1 = masts_part1(d, limit, o1)
        p2 = masts_part2(d, o2)
        res['puzzles'].append(dict(id='P02', tier=tier, seed=seed, size=dict(n=n, box=box, limit=limit), bytes=len(d['text'].encode()),
                                   part1=p1, part2=p2, ops=dict(p1_fast=o1[0], p2_fast=o2[0], p2_naive=masts_part2_naive_ops(n)),
                                   sample=d['text'] if tier == 'példa' else None))
    # P03
    for tier, (seed, layers, width, fan) in (('példa', (2, 3, 2, 2)), ('teljes', (20261211, 26, 14, 3))):
        d = gen_sorters(seed, layers, width, fan)
        o1, o2 = [0], [0]
        p1 = sorters_part1(d, o1)
        p2 = sorters_part2(d, o2)
        res['puzzles'].append(dict(id='P03', tier=tier, seed=seed, size=dict(layers=layers, width=width, fan=fan,
                                                                              nodes=len(d['graph']) + 1, edges=sum(len(v) for v in d['graph'].values())),
                                   bytes=len(d['text'].encode()), part1=p1, part2=p2,
                                   ops=dict(p1_fast=o1[0], p2_fast=o2[0], p1_naive=p1, note='naiv útvonal-felsorolás ≥ útvonalak száma lépés'),
                                   customs=d['customs'], broken=d['broken'], sample=d['text'] if tier == 'példa' else None))
    # determinizmus
    a = gen_tracks(20261201, 240, 1500, 4 * 10 ** 14)['text']
    b = gen_tracks(20261201, 240, 1500, 4 * 10 ** 14)['text']
    res['determinism'] = a == b
    json.dump(res, open(out, 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
    for p in res['puzzles']:
        print(p['id'], p['tier'], 'part1=', p['part1'], 'part2=', p['part2'], p['ops'], p['bytes'], 'B')


if __name__ == '__main__':
    main(sys.argv[1] if len(sys.argv) > 1 else 'workshop.json')
