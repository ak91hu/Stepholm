# -*- coding: utf-8 -*-
"""Helyesírás-kapu (spec 3.11, 5.x „Nyelvi kapuk”): a felhasználó által látott szövegek hunspell-ellenőrzése.

A szótárak hu_HU és en_GB Hunspell-szótárak (wooorm/dictionaries, rögzített commit), a tiszta Pythonos
`spylls` Hunspell-megvalósítással; mellé a projektszótár (tools/i18n/project_{hu,en}.dic: eljárásnevek,
jelölések, a játék neve). A szótárfájlok nem kerülnek verzió alá: első futáskor letöltődnek a
tools/i18n/.dict-cache alá (gitignore).

Ellenőrzött szöveg: core/src/main/resources/i18n/messages_{hu,en}.properties (a pszeudokód, a változónevek, a
betűminta és a metaadat kivételével), misconceptions_{hu,en}.json (title, explain) és quiz_{hu,en}.json
(stem, opciók, tévesztés-magyarázatok, magyarázat, tipp). A {helyőrzők}, a
pszeudokód-jelölés (A[i], i > 0) és a számok kimaradnak; a plural/select változatok szövege ellenőrzött.

Használat: python tools/i18n/spellcheck.py   → kilépési kód 0 = 0 ismeretlen szó; különben a lista és 1.
"""
import json
import os
import re
import sys
import urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
I18N = os.path.join(ROOT, 'core', 'src', 'main', 'resources', 'i18n')
HERE = os.path.join(ROOT, 'tools', 'i18n')
CACHE = os.path.join(HERE, '.dict-cache')
COMMIT = '8cfea406b505e4d7df52d5a19bce525df98c54ab'
URL = 'https://raw.githubusercontent.com/wooorm/dictionaries/%s/dictionaries/%s/index.%s'
DICTS = {'hu': 'hu', 'en': 'en-GB'}
SKIP_KEYS = re.compile(r'^(meta|code|var|glyph)\.')
NOTATION = re.compile(r'[A-Za-z]\[[^\]]*\]|\b[ijn]\b(?=\s*[<>=≤≥←+−-])|(?<=[<>=≤≥←+−-])\s*\b[ijn]\b')
WORD = re.compile(r"[^\W\d_]+(?:['’\-][^\W\d_]+)*")
MATH_TOKEN = re.compile(r"[^\s]*[0-9²³₀₁₂Θ∞⌊⌋⌈⌉·×≤≥±−+][^\s]*")
VAR_SUFFIX = re.compile(r"\bn(-[a-záéíóöőúüű]+)")


def fetch(lang):
    os.makedirs(CACHE, exist_ok=True)
    base = os.path.join(CACHE, DICTS[lang])
    for ext in ('aff', 'dic'):
        path = '%s.%s' % (base, ext)
        if not os.path.exists(path):
            url = URL % (COMMIT, DICTS[lang], ext)
            with urllib.request.urlopen(url, timeout=120) as r, open(path + '.part', 'wb') as f:
                f.write(r.read())
            os.replace(path + '.part', path)
    return base


def matching(s, i):
    depth = 0
    for j in range(i, len(s)):
        if s[j] == '{':
            depth += 1
        elif s[j] == '}':
            depth -= 1
            if depth == 0:
                return j
    raise ValueError('unbalanced braces: ' + s)


def visible(pattern):
    """Plain text of an ICU pattern: arguments dropped, plural/select variant texts kept."""
    out, i = [], 0
    while i < len(pattern):
        c = pattern[i]
        if c != '{':
            out.append(c)
            i += 1
            continue
        end = matching(pattern, i)
        parts = pattern[i + 1:end].split(',', 2)
        if len(parts) == 3 and parts[1].strip() in ('plural', 'select'):
            style, j = parts[2], 0
            while j < len(style):
                if style[j] == '{':
                    k = matching(style, j)
                    out.append(' ' + visible(style[j + 1:k]) + ' ')
                    j = k + 1
                else:
                    j += 1
        out.append(' ')
        i = end + 1
    return ''.join(out).replace('#', ' ')


def properties(path):
    items = []
    with open(path, encoding='utf-8') as f:
        for line in f:
            line = line.strip()
            if not line or line.startswith('#') or '=' not in line:
                continue
            key, value = line.split('=', 1)
            key = key.strip()
            if not SKIP_KEYS.match(key):
                items.append((key, value.strip().replace('\\ ', ' ')))
    return items


def misconceptions(path):
    with open(path, encoding='utf-8') as f:
        data = json.load(f)
    items = []
    for it in data['items']:
        items.append((it['key'] + '.title', it['title']))
        items.append((it['key'] + '.explain', it['explain']))
    return items


def quiz(path):
    with open(path, encoding='utf-8') as f:
        data = json.load(f)
    items = []
    for it in data['items']:
        items.append((it['id'] + '.stem', it['stem']))
        for i, opt in enumerate(it['options']):
            items.append(('%s.opt%d' % (it['id'], i), opt['text']))
            if opt.get('why'):
                items.append(('%s.why%d' % (it['id'], i), opt['why']))
        items.append((it['id'] + '.explanation', it['explanation']))
        items.append((it['id'] + '.hint', it['hint']))
    return items


def project_words(lang):
    words = set()
    with open(os.path.join(HERE, 'project_%s.dic' % lang), encoding='utf-8') as f:
        for line in f:
            line = line.split('#', 1)[0].strip()
            if line:
                words.add(line)
    return words


def words_of(text):
    text = visible(text)
    # Formulas (indices, bounds, arrays, suffixed variables) are not spellchecked:
    # their values are validated by core-function tests instead (QuizBankTest).
    text = MATH_TOKEN.sub(' ', text)
    # A suffixed math variable (n-et, n-nél) is notation, not prose.
    text = VAR_SUFFIX.sub(' ', text)
    text = NOTATION.sub(' ', text)
    for m in WORD.finditer(text):
        w = m.group(0).replace('’', "'")
        if len(w) > 1:
            yield w


def check(lang, dictionary, project):
    texts = properties(os.path.join(I18N, 'messages_%s.properties' % lang))
    texts += misconceptions(os.path.join(I18N, 'misconceptions_%s.json' % lang))
    texts += quiz(os.path.join(I18N, 'quiz_%s.json' % lang))
    unknown = {}
    cache = {}
    for key, text in texts:
        for w in words_of(text):
            if w in project or w.lower() in project:
                continue
            if w not in cache:
                cache[w] = dictionary.lookup(w)
            if not cache[w]:
                unknown.setdefault(w, []).append(key)
    return len(texts), len(cache), unknown


def main():
    from spylls.hunspell import Dictionary
    sys.stdout.reconfigure(encoding='utf-8')
    failed = 0
    for lang in ('hu', 'en'):
        dictionary = Dictionary.from_files(fetch(lang))
        n, distinct, unknown = check(lang, dictionary, project_words(lang))
        for w, keys in sorted(unknown.items()):
            print('UNKNOWN %s %s  (%s)' % (lang, w, ', '.join(sorted(set(keys)))))
        print('spellcheck %s: %d texts, %d distinct words, %d unknown' % (lang, n, distinct, len(unknown)))
        failed += len(unknown)
    print('SPELLCHECK', 'PASSED' if failed == 0 else 'FAILED')
    return 1 if failed else 0


if __name__ == '__main__':
    sys.exit(main())
