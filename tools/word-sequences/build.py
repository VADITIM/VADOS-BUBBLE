import argparse
import bz2
import collections
import re
import tarfile

# Mirrors Prediction.kt: the same word pattern, sentence ends, sentence-start token and file layout ("context<TAB>total<TAB>word count word count ...", sorted by context).
WORD = re.compile(r"[^\W\d_]+(?:'[^\W\d_]+)*")
SENTENCE_END = re.compile(r"[.!?\n]+")
START = "<s>"

parser = argparse.ArgumentParser()
parser.add_argument("--language", required=True)
parser.add_argument("--dictionary", required=True)
parser.add_argument("--tatoeba", required=True)
parser.add_argument("--leipzig", required=True)
parser.add_argument("--output", required=True)
arguments = parser.parse_args()

TATOEBA_WEIGHT = 2
# Tatoeba's sentences are mostly about Tom and Mary, so the names led the suggestions after a sentence start; they are left out of the tables.
TATOEBA_NAMES = {"tom", "mary"}
PAIR_CONTEXT_MINIMUM = 8
PAIR_FOLLOWER_MINIMUM = 3
PAIR_FOLLOWERS = 8
TRIPLE_CONTEXT_MINIMUM = 30
TRIPLE_FOLLOWER_MINIMUM = 6
TRIPLE_FOLLOWERS = 5

vocabulary = {START: 0}
with open(arguments.dictionary, encoding="utf-8") as dictionary:
    for line in dictionary:
        word = line.split("\t")[0].lower()
        if word and word not in vocabulary and word not in TATOEBA_NAMES:
            vocabulary[word] = len(vocabulary)
words = {index: word for word, index in vocabulary.items()}
SHIFT = 20

def sentences():
    with bz2.open(arguments.tatoeba, "rt", encoding="utf-8") as tatoeba:
        for line in tatoeba:
            parts = line.rstrip("\n").split("\t")
            if len(parts) >= 3:
                yield parts[2], TATOEBA_WEIGHT
    with tarfile.open(arguments.leipzig, "r:gz") as archive:
        member = next(item for item in archive.getmembers() if item.name.endswith("-sentences.txt"))
        for raw in archive.extractfile(member):
            parts = raw.decode("utf-8", "replace").rstrip("\n").split("\t")
            if len(parts) >= 2:
                yield parts[1], 1

pairs = collections.Counter()
triples = collections.Counter()
count = 0
for text, weight in sentences():
    count += 1
    for sentence in SENTENCE_END.split(text.replace("’", "'")):
        previous2 = None
        previous1 = 0
        for match in WORD.finditer(sentence.lower()):
            current = vocabulary.get(match.group())
            if current is None:
                previous2 = None
                previous1 = None
                continue
            if previous1 is not None:
                pairs[(previous1 << SHIFT) | current] += weight
                if previous2 is not None:
                    triples[(previous2 << (SHIFT * 2)) | (previous1 << SHIFT) | current] += weight
            previous2 = previous1
            previous1 = current
print(arguments.language, count, "sentences", len(pairs), "pairs", len(triples), "triples")

def grouped(counter, shift):
    contexts = collections.defaultdict(list)
    for key, total in counter.items():
        contexts[key >> shift].append((total, key & ((1 << SHIFT) - 1)))
    return contexts

lines = []
for context, followers in grouped(pairs, SHIFT).items():
    total = sum(amount for amount, _ in followers)
    kept = sorted((item for item in followers if item[0] >= PAIR_FOLLOWER_MINIMUM), reverse=True)[:PAIR_FOLLOWERS]
    if total >= PAIR_CONTEXT_MINIMUM and kept:
        lines.append((words[context], total, kept))
for context, followers in grouped(triples, SHIFT).items():
    total = sum(amount for amount, _ in followers)
    kept = sorted((item for item in followers if item[0] >= TRIPLE_FOLLOWER_MINIMUM), reverse=True)[:TRIPLE_FOLLOWERS]
    if total >= TRIPLE_CONTEXT_MINIMUM and kept:
        lines.append((words[context >> SHIFT] + " " + words[context & ((1 << SHIFT) - 1)], total, kept))
lines.sort(key=lambda line: line[0])
with open(arguments.output, "w", encoding="utf-8", newline="\n") as output:
    for context, total, kept in lines:
        output.write(context + "\t" + str(total) + "\t" + " ".join(words[word] + " " + str(amount) for amount, word in kept) + "\n")
print(arguments.language, len(lines), "contexts written")
