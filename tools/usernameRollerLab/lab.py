#!/usr/bin/env python3
"""Tallies the names each template can make within MAX_LENGTH, or draws samples."""
import random
import sys
from collections import Counter

from dictionaries import DICTIONARIES
from templates import MAX_LENGTH, RESERVE_TEMPLATES, TEMPLATES


def slot_words(slot):
    if isinstance(slot, str):
        return [slot]
    return sorted({word for name in slot for word in DICTIONARIES[name]})


def tally(template):
    """Counts the names within MAX_LENGTH, by convolving the length counts of each slot."""
    lengths = Counter({0: 1})
    for slot in template:
        step = Counter()
        for length, count in lengths.items():
            for word in slot_words(slot):
                if length + len(word) <= MAX_LENGTH:
                    step[length + len(word)] += count
        lengths = step
    return sum(lengths.values())


def draw(rng, weights):
    """Draws a template by the share of names it can make, then a word for each slot."""
    while True:
        template = rng.choices(list(TEMPLATES.values()), weights)[0]
        name = "".join(rng.choice(slot_words(slot)) for slot in template)
        if len(name) <= MAX_LENGTH:
            return name


def main():
    if len(sys.argv) > 1 and sys.argv[1] == "sample":
        count = int(sys.argv[2]) if len(sys.argv) > 2 else 30
        rng = random.Random()
        weights = [tally(template) for template in TEMPLATES.values()]
        print("\n".join(draw(rng, weights) for _ in range(count)))
        return
    total = 0
    for name, template in TEMPLATES.items():
        count = tally(template)
        total += count
        print(f"{name:24} {count:>10,}")
    print(f"{'total':24} {total:>10,}")
    print("reserve")
    reserve = 0
    for name, template in RESERVE_TEMPLATES.items():
        count = tally(template)
        reserve += count
        print(f"{name:24} {count:>10,}")
    print(f"{'reserve total':24} {reserve:>10,}")


if __name__ == "__main__":
    main()
