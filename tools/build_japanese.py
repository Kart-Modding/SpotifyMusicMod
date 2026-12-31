"""Packs the IPADIC dictionary into the file media/Japanese.java reads.

    python tools/build_japanese.py <folder with the IPADIC .csv and .def files>

IPADIC: https://github.com/taku910/mecab/tree/master/mecab-ipadic
"""
import csv
import glob
import gzip
import os
import shutil
import struct
import sys

OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "spotifywidget")
COST_STEP = 100  # Same as in Japanese.java
JOINS_PREVIOUS, JOINS_NEXT, NUMBER = 1, 2, 4
# Names of people, places and companies fill half the dictionary, so only the short common ones stay
NAMES = {"Noun.name.csv", "Noun.place.csv", "Noun.proper.csv", "Noun.org.csv"}
NAME_MAX_COST = 6000
# Spellings common in lyrics that IPADIC lacks, and the ones it has for the same word
SPELLINGS = {"暗": "昏", "亡く": "失く"}
# "Alone" and "the two of us", which IPADIC would rather count as one and two people
CHEAPER = {("一人", 1285): 2000, ("二人", 1285): 2000}


def hiragana(text):
    return "".join(chr(ord(c) - 0x60) if "ァ" <= c <= "ヶ" else c for c in text)


def reading(row):
    """As written, but the particles ha and he the way they sound."""
    written, spoken = row[11], row[12]
    if len(written) == len(spoken):
        written = "".join(s if w + s in ("ハワ", "ヘエ") else w for w, s in zip(written, spoken))
    return hiragana(written)


def flags(feature):
    f = feature.split(",")
    if f[0] == "助動詞":
        return 0 if f[4] in ("特殊・ダ", "特殊・デス") else JOINS_PREVIOUS
    if f[:2] == ["助詞", "接続助詞"]:
        return JOINS_PREVIOUS if f[6] in ("て", "で", "ば", "ちゃ") else 0
    if f[0] in ("動詞", "形容詞", "名詞") and f[1] == "接尾" or f[:2] == ["動詞", "非自立"]:
        return JOINS_PREVIOUS
    if f[0] == "接頭詞":
        return JOINS_NEXT
    return NUMBER if f[:2] == ["名詞", "数"] else 0


def main(source):
    words = {}
    for path in glob.glob(os.path.join(source, "*.csv")):
        name = os.path.basename(path) in NAMES
        with open(path, encoding="euc-jp", newline="") as file:
            for row in csv.reader(file):
                word, cost = row[0], int(row[3])
                if max(word) > "\uffff" or name and (len(word) > 3 or cost > NAME_MAX_COST):
                    continue
                key = (word, int(row[1]))
                if key not in words or cost < words[key][0]:
                    words[key] = (cost, reading(row))

    for (word, kind), value in list(words.items()):
        for known, other in SPELLINGS.items():
            if word.startswith(known):
                words.setdefault((other + word[len(known):], kind), value)
    for key, cost in CHEAPER.items():
        words[key] = (cost, words[key][1])

    with open(os.path.join(source, "matrix.def")) as file:
        ids = int(file.readline().split()[0])
        matrix = bytes(max(-128, min(127, round(int(line.split()[2]) / COST_STEP))) & 255 for line in file if line.strip())
    with open(os.path.join(source, "left-id.def"), encoding="euc-jp") as file:
        joins = bytes(flags(line.split()[1]) for line in file if line.strip())
    assert len(matrix) == ids * ids and len(joins) == ids

    # Column by column, which packs far smaller than word by word
    shared, endings, readings, previous = bytearray(), [], [], ""
    entries = sorted(words.items())
    for (word, _), (_, spoken) in entries:
        same = len(os.path.commonprefix([previous, word]))
        shared.append(same)
        endings.append(word[same:])
        previous = word
        # Empty when the word is already written the way it sounds
        readings.append("" if spoken == hiragana(word) else spoken)
    endings = "\n".join(endings).encode("utf-8")
    readings = "\n".join(readings).encode("utf-8")
    count = len(entries)
    data = (struct.pack(">ii", ids, count) + joins + matrix + shared
            + struct.pack(f">{count}H", *(key[1] for key, _ in entries))
            + struct.pack(f">{count}h", *(value[0] for _, value in entries))
            + struct.pack(">i", len(endings)) + endings + struct.pack(">i", len(readings)) + readings)
    packed = gzip.compress(data, 9, mtime=0)
    with open(os.path.join(OUT, "japanese.bin"), "wb") as file:
        file.write(packed)
    shutil.copyfile(os.path.join(source, "COPYING"), os.path.join(OUT, "japanese-LICENSE.txt"))
    print(count, "words,", len(packed), "bytes")


main(sys.argv[1])
