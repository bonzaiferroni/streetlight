# Text Delta

*In a stash, 2026-12-23: moon: Text delta by word.*

The edit history compares texts letter by letter, and its memory grows with the square of their length. Two long descriptions can take a browser tab down.

## Measured

`createTextDelta` on two unrelated texts of prose, on the JVM:

| Characters in each | Memory for its trace |
|---|---|
| 500 | 3 MB |
| 1000 | 14 MB |
| 2000 | 58 MB |
| 4000 | 230 MB |
| 8000 | About 920 MB, by the same growth. Not run |

The memory is worked out from the number of edits found, as each step keeps a whole array of `2 * (old + new) + 1` ints. It is worst for a rewrite. A small edit to a long text is cheap. `deltaRow` runs it in the browser for each field of an edit.

## Fix

Compare by word in place of by letter. A 4000 character text is about 700 words, so the same rewrite takes a few megabytes. It also reads better: a letter diff of a rewritten sentence is confetti, with stray letters kept from unrelated words.

Then, if it is still wanted, each step needs only the part of its array it has reached, which is `2 * d + 1` long.

## Barnacle

`if (old == new) TextDelta.allCommon(old!!)` has no `return`. The result is thrown away and the long way round gives nearly the same answer, so nothing shows. `allCommon` also counts the whole text as both added and removed, which the long way counts as none.

## Tests

The rebuilding is sound: for 3000 random pairs, the common and removed parts give back the old text, and the common and added parts the new. That is worth keeping as a test once the shape settles.
