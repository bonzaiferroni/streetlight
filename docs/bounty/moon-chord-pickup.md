# Chord Pickup

How text should write a chord pickup shorter than a pulse. Split from [notation-pickup](moon-notation-pickup.md), which holds the gremlin and its fix, for the navigator to settle.

## Today

Each token of a chord pickup is a pulse long, so a shorter one grows when it is read back.

| Meter | Pickup on the canvas | Written | Read back |
|---|---|---|---|
| 4/4 | An eighth | `C \| C \|` | A quarter |
| 6/8 | An eighth | `C \| C \|` | A dotted quarter |

## Choices

| | An eighth in 4/4 | For | Against |
|---|---|---|---|
| A whole measure, with rests first | `_ _ _ _ _ _ _ C \| C \|` | Reads as every other measure does. Songs already written keep their meaning | Long |
| Refuse it | None | No new notation | The canvas would have to stop at a pulse as well, or keep losing it |

Recommendation: the whole measure. A pickup that does not open with `_` still reads as a pulse for each token.

## Question

1. Which of the two?
