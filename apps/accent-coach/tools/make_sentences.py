#!/usr/bin/env python3
"""Builds app/src/main/assets/sentences.json from tools/sentences.txt, and
app/src/main/assets/lessons.json from tools/lessons.txt.

Every word gets its native General American phonemes from espeak-ng (en-us), spelt
in the recogniser's own symbols (app/src/main/assets/vocab.json), so the app compares
like with like, and which of them is the vowel espeak-ng stresses the word on. Needs
espeak-ng on the PATH (brew install espeak-ng).

    python3 tools/make_sentences.py
"""
import json
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
VOCAB = ROOT / "app/src/main/assets/vocab.json"
SOURCE = ROOT / "tools/sentences.txt"
OUT = ROOT / "app/src/main/assets/sentences.json"
LESSONS_SOURCE = ROOT / "tools/lessons.txt"
LESSONS_OUT = ROOT / "app/src/main/assets/lessons.json"

MARKS = set("ˈˌ.-_' ")
# Must match Phonemes.SPLIT in core: compound symbols compared as their parts.
SPLIT = {
    "ɚ": ["ə", "ɹ"], "ɑːɹ": ["ɑː", "ɹ"], "ɔːɹ": ["ɔː", "ɹ"], "oːɹ": ["oː", "ɹ"],
    "ɪɹ": ["ɪ", "ɹ"], "ɛɹ": ["ɛ", "ɹ"], "ʊɹ": ["ʊ", "ɹ"], "aɪɚ": ["aɪ", "ə", "ɹ"],
    "aɪə": ["aɪ", "ə"], "əl": ["ə", "l"], "ju": ["j", "u"], "ts": ["t", "s"],
}


def espeak(text):
    out = subprocess.run(["espeak-ng", "-v", "en-us", "-q", "--ipa", text], capture_output=True, text=True, check=True)
    return out.stdout.strip()


# Must match Phonemes.VOWEL_CHARS in core.
VOWELS = "aeiouyæɑɒɐəɘɛɜɞɪɨʉʊʌɔøœɤɯᵻɵɚ"


def tokenize_stressed(ipa, vocab, max_len, strict=False):
    """The phonemes of espeak's IPA, and which of them are the vowels it marks with a
    main stress. With strict, None instead when it wrote a symbol the recogniser lacks."""
    s, marks = "", []
    for c in ipa:
        if c == "ˈ":
            marks.append(len(s))
        elif c not in MARKS:
            s += c
    out, i = [], 0
    while i < len(s):
        for n in range(min(max_len, len(s) - i), 0, -1):
            # Don't take a match that would leave a length mark on its own ("ju" + "ː").
            if s[i:i + n] in vocab and s[i + n:i + n + 1] != "ː":
                out.append((s[i:i + n], i))
                i += n
                break
        else:
            if strict:
                return None
            print(f"  skipping unknown symbol {s[i]!r} in {ipa!r}", file=sys.stderr)
            i += 1
    phonemes, stresses = [], []
    for token, start in out:
        parts = SPLIT.get(token, [token])
        # The mark stands just before the stressed vowel.
        if marks and start >= marks[0] and parts[0][0] in VOWELS:
            stresses.append(len(phonemes))
            marks = [m for m in marks if m > start]
        phonemes += parts
    return phonemes, stresses


def tokenize(ipa, vocab, max_len):
    return tokenize_stressed(ipa, vocab, max_len)[0]


def entry(text, phonemes, stresses):
    """A word as the app reads it; the stress is left out of a word of one syllable, where it says nothing."""
    word = {"text": text, "phonemes": phonemes}
    if stresses and sum(p[0] in VOWELS or p.endswith("\u0329") for p in phonemes) > 1:
        word["stress"] = stresses[0]
    return word


def group(lengths, targets):
    """Splits words (by their lengths) into len(targets) runs whose totals best match targets."""
    n, m = len(lengths), len(targets)
    inf = float("inf")
    best = [[inf] * (m + 1) for _ in range(n + 1)]
    back = [[0] * (m + 1) for _ in range(n + 1)]
    best[0][0] = 0
    for i in range(1, n + 1):
        for j in range(1, min(i, m) + 1):
            for k in range(j - 1, i):
                c = best[k][j - 1] + abs(sum(lengths[k:i]) - targets[j - 1])
                if c < best[i][j]:
                    best[i][j], back[i][j] = c, k
    runs, i = [], n
    for j in range(m, 0, -1):
        k = back[i][j]
        runs.append((k, i))
        i = k
    return runs[::-1]


def phonemize(sentence, vocab, max_len):
    words = sentence.split()
    bare = [re.sub(r"[^\w']", "", w) for w in words]
    chunks = [tokenize_stressed(c, vocab, max_len) for c in espeak(sentence).split()]
    if len(chunks) == len(words):
        return [entry(w, p, st) for w, (p, st) in zip(words, chunks)]
    # espeak ran some words together ("there are" → one chunk): share each chunk out
    # among its words in proportion to how long each word is on its own.
    alone = [tokenize(espeak(b), vocab, max_len) for b in bare]
    result = []
    for (start, end), (chunk, stresses) in zip(group([len(a) for a in alone], [len(c[0]) for c in chunks]), chunks):
        lens = [len(a) for a in alone[start:end]]
        total, pos, acc = sum(lens) or 1, 0, 0
        for w, l in zip(range(start, end), lens):
            acc += l
            cut = len(chunk) if w == end - 1 else round(acc * len(chunk) / total)
            result.append(entry(words[w], chunk[pos:cut], [st - pos for st in stresses if pos <= st < cut]))
            pos = cut
    return result


def judged(phonemes, targets, where):
    """Which of a word's phonemes a lesson judges. Must match Lesson.judged in core."""
    out = set()
    for run in targets:
        last = len(phonemes) - len(run)
        starts = {"start": [0], "end": [last], "any": range(0, last + 1)}[where]
        for at in starts:
            if at >= 0 and phonemes[at:at + len(run)] == run:
                out.update(range(at, at + len(run)))
    return out


def read_lessons(vocab, max_len):
    """The sound lessons, each word of their drills with its native phonemes.

    A word must have one of its lesson's sounds where the lesson judges them, and the
    two words of a pair must differ in one sound only, the first of them having the
    lesson's: the app judges just those sounds.
    """
    def word(text):
        return entry(text, *tokenize_stressed(espeak(text), vocab, max_len))

    lessons, wrong, group = [], [], ""
    for line in LESSONS_SOURCE.read_text().splitlines():
        line = line.strip()
        if line.startswith("### "):
            group = line[4:]
            continue
        if not line or (line.startswith("#") and not line.startswith("## ")):
            continue
        if line.startswith("## "):
            ident, title, sounds, *where = (part.strip() for part in line[3:].split("|"))
            targets = [run.split() for run in sounds.split(",")]
            lessons.append({
                "id": ident, "title": title, "sound": " · ".join("".join(run) for run in targets), "group": group,
                "targets": targets, "where": where[0] if where else "any", "made": "", "slip": "", "words": [], "pairs": [],
            })
            continue
        key, _, value = line.partition(":")
        lesson, value = lessons[-1], value.strip()
        singles = {run[0] for run in lesson["targets"] if len(run) == 1}
        if key in ("made", "slip"):
            lesson[key] = value
        elif key == "words":
            lesson["words"] = [word(w.strip()) for w in value.split(",")]
            wrong += [f"{lesson['id']}: {w['text']} has no {lesson['sound']} ({lesson['where']}): {w['phonemes']}"
                      for w in lesson["words"] if not judged(w["phonemes"], lesson["targets"], lesson["where"])]
        elif key == "pairs":
            for pair in value.split(","):
                a, b = (word(w.strip()) for w in pair.split("/"))
                differ = [i for i, (x, y) in enumerate(zip(a["phonemes"], b["phonemes"])) if x != y]
                if len(a["phonemes"]) != len(b["phonemes"]) or len(differ) != 1 or differ[0] not in judged(a["phonemes"], [[x] for x in singles], lesson["where"]):
                    wrong.append(f"{lesson['id']}: {a['text']}/{b['text']} isn't a pair for {lesson['sound']}: {a['phonemes']} {b['phonemes']}")
                lesson["pairs"].append([a, b])
        else:
            wrong.append(f"{lesson['id']}: unknown line {line!r}")
    if wrong:
        sys.exit("\n".join(wrong))
    return lessons


def main():
    vocab = set(json.loads(VOCAB.read_text()))
    max_len = max(len(v) for v in vocab)
    sentences, focus, n = [], None, 0
    for line in SOURCE.read_text().splitlines():
        line = line.strip()
        if not line or line.startswith("# "):
            continue
        if line.startswith("## "):
            focus = line[3:]
            continue
        n += 1
        sentences.append({"id": f"s{n:03d}", "focus": focus, "text": line, "words": phonemize(line, vocab, max_len)})
    OUT.write_text(json.dumps(sentences, ensure_ascii=False, indent=1) + "\n")
    print(f"wrote {len(sentences)} sentences to {OUT.relative_to(ROOT)}")

    lessons = read_lessons(vocab, max_len)
    LESSONS_OUT.write_text(json.dumps(lessons, ensure_ascii=False, indent=1) + "\n")
    print(f"wrote {len(lessons)} lessons to {LESSONS_OUT.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
