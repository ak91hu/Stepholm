# -*- coding: utf-8 -*-
"""Számnevek nyelvhelyes kezelése (spec 2.11) – referencia-prototípus a core `codeworld.i18n.Numerals` osztályához.

Magyar: a számjeggyel írt szám toldaléka és névelője a kiejtett alak utolsó (névelőnél az első) szavától függ:
„a 6-ossal”, „az 5-öt”, „a 10-zel”, „az 1-gyel”, „a 20-szal”. Angol: névelő („an 8”, „an 11”, „a 9”),
sorszámnév-végződés (1st, 2nd, 3rd, 11th, 21st) és CLDR többes szám (one / other).

Használat: python3 tools/i18n/numerals.py --test   → minden ellenőrzött alak; kilépési kód 0 = PASS
"""
import json
import sys

# utolsó kiejtett szó → (melléknévképző, tárgyeset, eszközhatározó, -on/-en/-ön, -ban/-ben, -ra/-re, -hoz/-hez/-höz)
# a kötőjel utáni írott alak; az eszközhatározónál a hasonulás a helyesírás szerint jelölve (3-mal, 10-zel, 1000-rel)
HU_TAIL = {
    'egy':       ('es', 'et', 'gyel', 'en', 'ben', 're', 'hez'),
    'kettő':     ('es', 't', 'vel', 'n', 'ben', 're', 'höz'),
    'három':     ('as', 'at', 'mal', 'on', 'ban', 'ra', 'hoz'),
    'négy':      ('es', 'et', 'gyel', 'en', 'ben', 're', 'hez'),
    'öt':        ('ös', 'öt', 'tel', 'ön', 'ben', 're', 'höz'),
    'hat':       ('os', 'ot', 'tal', 'on', 'ban', 'ra', 'hoz'),
    'hét':       ('es', 'et', 'tel', 'en', 'ben', 're', 'hez'),
    'nyolc':     ('as', 'at', 'cal', 'on', 'ban', 'ra', 'hoz'),
    'kilenc':    ('es', 'et', 'cel', 'en', 'ben', 're', 'hez'),
    'tíz':       ('es', 'et', 'zel', 'en', 'ben', 're', 'hez'),
    'húsz':      ('as', 'at', 'szal', 'on', 'ban', 'ra', 'hoz'),
    'harminc':   ('as', 'at', 'cal', 'on', 'ban', 'ra', 'hoz'),
    'negyven':   ('es', 'et', 'nel', 'en', 'ben', 're', 'hez'),
    'ötven':     ('es', 'et', 'nel', 'en', 'ben', 're', 'hez'),
    'hatvan':    ('as', 'at', 'nal', 'on', 'ban', 'ra', 'hoz'),
    'hetven':    ('es', 'et', 'nel', 'en', 'ben', 're', 'hez'),
    'nyolcvan':  ('as', 'at', 'nal', 'on', 'ban', 'ra', 'hoz'),
    'kilencven': ('es', 'et', 'nel', 'en', 'ben', 're', 'hez'),
    'száz':      ('as', 'at', 'zal', 'on', 'ban', 'ra', 'hoz'),
    'ezer':      ('es', 'et', 'rel', 'en', 'ben', 're', 'hez'),
    'millió':    ('s', 't', 'val', 'n', 'ban', 'ra', 'hoz'),
    'milliárd':  ('os', 'ot', 'dal', 'on', 'ban', 'ra', 'hoz'),
}
CASES = ['adj', 'acc', 'ins', 'sup', 'ine', 'sub', 'all']
UNITS = [None, 'egy', 'kettő', 'három', 'négy', 'öt', 'hat', 'hét', 'nyolc', 'kilenc']
TENS = [None, 'tíz', 'húsz', 'harminc', 'negyven', 'ötven', 'hatvan', 'hetven', 'nyolcvan', 'kilencven']


def hu_last_word(g):
    """1–999: a kiejtett alak utolsó szava."""
    if g % 10:
        return UNITS[g % 10]
    if (g // 10) % 10:
        return TENS[(g // 10) % 10]
    return 'száz'


def hu_last_word_exact(n):
    """A kiejtett alak utolsó szava: a legkisebb nem nulla számjegy-csoport dönt."""
    n = abs(int(n))
    if n % 1000:
        return hu_last_word(n % 1000)
    for word, mag in (('ezer', 10 ** 3), ('millió', 10 ** 6), ('milliárd', 10 ** 9)):
        if (n // mag) % 1000:
            return word
    return 'milliárd'


def hu_starts_with_vowel(n):
    """Az első kiejtett szó magánhangzóval kezdődik-e (→ „az”)."""
    n = abs(int(n))
    mags = [(10 ** 9, 'milliárd'), (10 ** 6, 'millió'), (10 ** 3, 'ezer'), (1, '')]
    for mag, word in mags:
        g = (n // mag) % 1000 if mag < 10 ** 9 else n // mag
        if g:
            if mag == 1000 and g == 1:
                return True                      # „ezer…”
            h, t, u = g // 100, (g // 10) % 10, g % 10
            if h:
                return h == 5                    # „ötszáz…”; „száz…”, „kétszáz…” mássalhangzó
            if t:
                return t == 5                    # „ötven…”; „tíz/tizen…”, „húsz…” mássalhangzó
            return u in (1, 5)                   # „egy…”, „öt…”
    return False


def hu(n, case):
    """Számjeggyel írt szám + toldalék, pl. hu(6, 'ins') → '6-tal'; case = 'adj' → '6-os'."""
    tail = HU_TAIL[hu_last_word_exact(n)][CASES.index(case)]
    return '%s-%s' % (format_hu(n), tail)


def hu_art(n):
    return 'az' if hu_starts_with_vowel(n) else 'a'


def format_hu(n):
    s = str(abs(int(n)))
    if len(s) > 4:                               # MSZ: ötjegyűtől szóközös (nem törő) tagolás
        g = []
        while s:
            g.append(s[-3:]); s = s[:-3]
        s = ' '.join(reversed(g))
    return ('−' if n < 0 else '') + s


# ---------------------------------------------------------------- angol
def en_art(n):
    """„an” a magánhangzóval kiejtett számok előtt: 8, 11, 18, 80–89, 8xx, 11 000, 18 000, 80 000 …"""
    n = abs(int(n))
    for mag in (10 ** 9, 10 ** 6, 10 ** 3, 1):
        g = (n // mag) % 1000 if mag < 10 ** 9 else n // mag
        if g:
            if g >= 100:
                return 'an' if g // 100 == 8 else 'a'
            if g in (11, 18):
                return 'an'
            if g >= 20:
                return 'an' if g // 10 == 8 else 'a'
            return 'an' if g == 8 else 'a'
    return 'a'


def en_ord(n):
    n = abs(int(n))
    if 11 <= n % 100 <= 13:
        return '%dth' % n
    return '%d%s' % (n, {1: 'st', 2: 'nd', 3: 'rd'}.get(n % 10, 'th'))


def en_plural(n, one, other):
    return one if n == 1 else other


def format_en(n):
    return ('−' if n < 0 else '') + '{:,}'.format(abs(int(n)))


# ---------------------------------------------------------------- ellenőrzött alakok (nyelvtani kézi ellenőrzés)
EXPECT_HU = {
    1: ('az', '1-es', '1-et', '1-gyel', '1-en'), 2: ('a', '2-es', '2-t', '2-vel', '2-n'), 3: ('a', '3-as', '3-at', '3-mal', '3-on'),
    4: ('a', '4-es', '4-et', '4-gyel', '4-en'), 5: ('az', '5-ös', '5-öt', '5-tel', '5-ön'), 6: ('a', '6-os', '6-ot', '6-tal', '6-on'),
    7: ('a', '7-es', '7-et', '7-tel', '7-en'), 8: ('a', '8-as', '8-at', '8-cal', '8-on'), 9: ('a', '9-es', '9-et', '9-cel', '9-en'),
    10: ('a', '10-es', '10-et', '10-zel', '10-en'), 15: ('a', '15-ös', '15-öt', '15-tel', '15-ön'), 20: ('a', '20-as', '20-at', '20-szal', '20-on'),
    21: ('a', '21-es', '21-et', '21-gyel', '21-en'), 30: ('a', '30-as', '30-at', '30-cal', '30-on'), 40: ('a', '40-es', '40-et', '40-nel', '40-en'),
    50: ('az', '50-es', '50-et', '50-nel', '50-en'), 60: ('a', '60-as', '60-at', '60-nal', '60-on'), 99: ('a', '99-es', '99-et', '99-cel', '99-en'),
    100: ('a', '100-as', '100-at', '100-zal', '100-on'), 500: ('az', '500-as', '500-at', '500-zal', '500-on'),
    1000: ('az', '1000-es', '1000-et', '1000-rel', '1000-en'), 2000: ('a', '2000-es', '2000-et', '2000-rel', '2000-en'),
    15125: ('a', '15 125-ös', '15 125-öt', '15 125-tel', '15 125-ön'),
    1000000: ('az', '1 000 000-s', '1 000 000-t', '1 000 000-val', '1 000 000-n'),
}
EXPECT_EN = {1: ('a', '1st'), 2: ('a', '2nd'), 3: ('a', '3rd'), 4: ('a', '4th'), 8: ('an', '8th'), 11: ('an', '11th'), 12: ('a', '12th'),
             13: ('a', '13th'), 18: ('an', '18th'), 21: ('a', '21st'), 22: ('a', '22nd'), 80: ('an', '80th'), 83: ('an', '83rd'),
             100: ('a', '100th'), 111: ('a', '111th'), 800: ('an', '800th'), 8000: ('an', '8000th'), 11000: ('an', '11000th')}


def selftest():
    bad = []
    rows = []
    for n, exp in EXPECT_HU.items():
        got = (hu_art(n), hu(n, 'adj'), hu(n, 'acc'), hu(n, 'ins'), hu(n, 'sup'))
        rows.append([n] + list(got))
        if got != exp:
            bad.append(('hu', n, got, exp))
    for n, exp in EXPECT_EN.items():
        got = (en_art(n), en_ord(n))
        if got != exp:
            bad.append(('en', n, got, exp))
    return bad, rows


if __name__ == '__main__':
    bad, rows = selftest()
    for b in bad:
        print('HIBA', b)
    if len(sys.argv) > 2 and sys.argv[1] == '--json':
        json.dump(dict(hu=rows, en=[[n, en_art(n), en_ord(n)] for n in EXPECT_EN], checked=len(EXPECT_HU) + len(EXPECT_EN), failed=len(bad)),
                  open(sys.argv[2], 'w', encoding='utf-8'), ensure_ascii=False, indent=1)
    print('NUMERALS SELF-TEST', 'PASSED' if not bad else 'FAILED', '(%d alak)' % (len(EXPECT_HU) * 5 + len(EXPECT_EN) * 2))
    sys.exit(1 if bad else 0)
