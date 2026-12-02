"""Writes app/src/main/assets/adhkar_morning.json: the morning adhkar, word by word, spelt so that the app's
Phonemizer reads them as it reads the Quran's Uthmani script.

The text is the morning chapter of Hisn al-Muslim as the Morning and Evening Adhkar Database carries it
(Seen Arabic, MIT, https://github.com/Seen-Arabic/Morning-And-Evening-Adhkar-DB, result/ar.json): the adhkar said
in the morning or at both ends of the day, each with how many times it is said and where it is reported.

    python tools/make_adhkar.py <ar.json> [--show]

That text is in everyday spelling with its vowels, which leaves to the reader what the Uthmani script writes out,
and the Phonemizer follows what is written: a letter with no mark is silent or merged for it. So each word is
respelt, sounds unchanged (--show prints every word that was, beside what it was):
  - the marks of لا are put on the lam ("لاَ" is written لَا), and a tanween on the letter before its alif;
  - a joining alif (of ال, or of a verb or noun begun with one) is written ٱ, also after و ف ب ل ك;
  - a consonant with no mark is given the sukun it is read with, unless it is merged into a doubled letter after
    it; one before a bare ا و ي takes the vowel that letter draws out;
  - the long a that everyday spelling leaves unwritten (إله، هذا، السموات) gets its small alif;
  - ﷺ is written out, since it is said; brackets are dropped; a colon or a full stop becomes a comma, which the
    Phonemizer takes for a place the reciter may pause at.
The three surahs are in the Uthmani script already and are left as they are. A few slips of the source's
vowelling are put right first: see FIXES.
"""
import json, os, re, sys

FATHA, DAMMA, KASRA, FATHATAN, DAMMATAN, KASRATAN, SHADDA, SUKUN, DAGGER = 'َ', 'ُ', 'ِ', 'ً', 'ٌ', 'ٍ', 'ّ', 'ْ', 'ٰ'
MARKS = set('ًٌٍَُِّْٰۥۦۢ')
VOWELS = {FATHA, DAMMA, KASRA, FATHATAN, DAMMATAN, KASRATAN, SUKUN}
CONSONANTS = set('بتثجحخدذرزسشصضطظعغفقكلمنهة')
HAMZAS = set('ءأإؤئ')
WASLA = 'ٱ'
COMMA = '،'

# Slips in the source's vowelling: a vowel left off or misplaced. Whole words, as the source has them.
FIXES = {
    'الْملْكُ': 'الْمُلْكُ',
    'نَبَيِّنَا': 'نَبِيِّنَا',
    'السّمَاءِ': 'السَّمَاءِ',
    'الذُّنوبَ': 'الذُّنُوبَ',
    'وَنورَهُ': 'وَنُورَهُ',
    'أَسْتَغيثُ': 'أَسْتَغِيثُ',
    'شَاء': 'شَاءَ',
    'الْمُشرِكِينَ': 'الْمُشْرِكِينَ',
}
# The long a everyday spelling does not write.
LONG_A = {'إِلَهَ': 'إِلَٰهَ', 'هَذَا': 'هَٰذَا', 'السَّمَوَاتِ': 'السَّمَٰوَاتِ'}
SALAT = ['صَلَّى', 'اللَّهُ', 'عَلَيْهِ', 'وَسَلَّمَ']


def letters(word):
    """The word as [letter, marks] pairs."""
    out = []
    for c in word:
        if c in MARKS:
            if out: out[-1][1] += c
        else:
            out.append([c, ''])
    return out


def join(ls):
    return ''.join(l + m for l, m in ls)


def canon(word):
    """The word with a shadda written before the vowel it carries."""
    return join([[l, ''.join(sorted(m, key=lambda c: c != SHADDA))] for l, m in letters(word)])


def respell(word):
    ls = letters(word)
    # The marks of لا on the lam, and a tanween on the letter before its alif.
    for i in range(1, len(ls)):
        if ls[i][0] == 'ا' and ls[i][1]:
            m = ls[i][1]
            if FATHATAN in m:
                ls[i - 1][1] = ls[i - 1][1].replace(FATHA, '') + FATHATAN
                ls[i][1] = m.replace(FATHATAN, '')
            elif not (set(ls[i - 1][1]) & VOWELS):
                ls[i - 1][1] += ''.join(c for c in (SHADDA, FATHA) if c in m and c not in ls[i - 1][1])
                ls[i][1] = ''.join(c for c in m if c not in (SHADDA, FATHA))
    # A consonant with no mark: at rest, unless merged into a doubled letter after it or drawn out by a bare ا و ي.
    for i, (l, m) in enumerate(ls):
        nxt = ls[i + 1] if i + 1 < len(ls) else None
        if l in CONSONANTS or l in HAMZAS:
            if set(m) & (VOWELS | {DAGGER}): continue
            if l == 'ة': continue
            if l == 'إ': ls[i][1] = m + KASRA; continue          # a hamza written under its alif is read with an i
            if nxt and SHADDA in nxt[1]: continue                   # merged (the lam of ال before a sun letter)
            if nxt and not nxt[1] and nxt[0] in 'اوي':
                ls[i][1] = m + {'ا': FATHA, 'و': DAMMA, 'ي': KASRA}[nxt[0]]
            else:
                ls[i][1] = m + SUKUN
        elif l in 'وي' and not m and i > 0:
            before = ls[i - 1][1]
            # After an a it is a consonant at rest (خَيْر); after its own vowel it draws that vowel out and stays bare.
            if FATHA in before and not (nxt and SHADDA in nxt[1]): ls[i][1] = SUKUN
    # A joining alif: bare, at the head of the word or after its prefixes, before a letter at rest or the lam of ال.
    for i in range(min(3, len(ls) - 1)):
        if ls[i][0] != 'ا' or ls[i][1]: continue
        if not all(l in 'وفبلك' and set(m) & {FATHA, KASRA} for l, m in ls[:i]): continue
        nxt = ls[i + 1]
        article = nxt[0] == 'ل' and not nxt[1] and i + 2 < len(ls) and SHADDA in ls[i + 2][1]
        if (SUKUN in nxt[1] and nxt[0] not in 'وي') or article or (nxt[0] == 'ل' and SHADDA in nxt[1]): ls[i][0] = WASLA
        break
    return join(ls)


def words_of(content, uthmani):
    text = content.replace('﴿', ' ').replace('﴾', ' ').replace(':', COMMA).replace('.', COMMA)
    out = []
    for raw in text.split():
        stop = raw.endswith(COMMA)
        w = raw.strip(COMMA)
        if not w:
            if out and stop and not out[-1].endswith(COMMA): out[-1] += COMMA
            continue
        ws = SALAT if w == 'ﷺ' else [w]
        for k, x in enumerate(ws):
            if not uthmani:
                x = canon(x)
                x = FIXES.get(x, x)
                x = LONG_A.get(x, x)
                x = respell(x)
            out.append(x + (COMMA if stop and k == len(ws) - 1 else ''))
    return out


def main():
    for table in (FIXES, LONG_A):
        for k in list(table): table[canon(k)] = canon(table.pop(k))
    src = sys.argv[1]
    show = '--show' in sys.argv
    rows = [r for r in json.load(open(src, encoding='utf-8')) if r['type'] in (0, 1)]
    rows.sort(key=lambda r: r['order'])
    out = []
    for n, r in enumerate(rows, 1):
        uthmani = WASLA in r['content']
        words = words_of(r['content'], uthmani)
        if show:
            before = [w.strip(COMMA) for w in r['content'].replace('﴿', ' ').replace('﴾', ' ').replace(':', ' ').replace('.', ' ').split()]
            before = [x for w in before for x in (SALAT if w == 'ﷺ' else [w]) if x]
            for a, b in zip(before, words):
                if a != b.strip(COMMA): print(f'{n:2d}  {a}  ->  {b.strip(COMMA)}')
        out.append({'id': r['order'], 'count': r['count'], 'times': r.get('count_description', ''), 'source': ' '.join(r.get('source', '').split()), 'words': words})
    here = os.path.dirname(os.path.abspath(__file__))
    path = os.path.join(here, '..', 'app', 'src', 'main', 'assets', 'adhkar_morning.json')
    with open(path, 'w', encoding='utf-8') as f:
        json.dump(out, f, ensure_ascii=False, separators=(',', ':'))
        f.write('\n')
    print(len(out), 'adhkar,', sum(len(d['words']) for d in out), 'words ->', os.path.normpath(path))


if __name__ == '__main__':
    main()
