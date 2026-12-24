# Melody Notation Bounty

Nov 5, 2026 · the navigator

## Why two notations

ABC is the ledger we store and play: it has mature tooling (abcjs renders and plays it in a browser) and a large library of existing tunes. Jianpu is the view we read for harmony: its numbers are scale degrees, so function shows at a glance and changing `1=G` transposes the whole tune. Both are plain keyboard text, and each converts to the other with the rules at the end of this doc.

## Jianpu (jianpu-ly ASCII)

Digits are scale degrees of the key; a crotchet (quarter note) is one beat with no mark. Syntax follows Silas Brown's [jianpu-ly](https://ssb22.user.srcf.net/mwrhome/jianpu-ly.html).

| Element | Syntax | Example | Meaning |
| --- | --- | --- | --- |
| Key and meter | `1=<note> <beats>/<unit>` | `1=G 3/4` | Degree 1 is G, three quarter-note beats per bar |
| Scale degree | `1`–`7` | `5` | Fifth degree of the key |
| Rest | `0` | `0` | One beat of silence (standard jianpu; not covered in jianpu-ly's docs) |
| Octave up | `'` after the digit | `1'`, `1''` | One or two octaves above |
| Octave down | `,` after the digit | `5,`, `5,,` | One or two octaves below |
| Hold | `-` | `1 - -` | Each dash adds one beat to the previous note |
| Eighth | `q` prefix | `q3` | Half a beat |
| Sixteenth | `s` prefix | `s3` | Quarter of a beat |
| Dotted | `.` suffix | `q1.` | Adds half the note's value |
| Tie | `~` | `1 ~ 1` | Joins two notes into one |
| Bar line | `\|` | `\| 1 - 2 \|` | Bar boundary |

Octave marks follow the digit; length marks precede it: a low eighth is `q5,`.

## ABC

Letters are absolute pitches; every length is a multiple of the unit set in `L:`. Examples below assume `L:1/8`.

| Element | Syntax | Example | Meaning |
| --- | --- | --- | --- |
| Tune number | `X:` | `X:1` | Starts a tune |
| Title | `T:` | `T:Amazing Grace` | Tune name |
| Meter | `M:` | `M:3/4` | Three quarter-note beats per bar |
| Unit length | `L:` | `L:1/8` | A bare letter is one eighth |
| Key | `K:` | `K:G` | Key of G; must be the last header line |
| Middle octave | `C`–`B` | `D` | D4, the octave from middle C |
| Octave above | `c`–`b` | `d` | D5 |
| Further octaves | `'` up, `,` down | `c'`, `C,` | C6, C3 |
| Length | number after the letter | `D2`, `G4` | Two or four units: quarter, half |
| Shorter | `/` after the letter | `G/` | Half a unit: a sixteenth |
| Fraction | `n/m` | `G3/2` | A dotted eighth |
| Broken rhythm | `>` between notes | `G>G` | Dotted eighth then sixteenth |
| Rest | `z` | `z2` | Quarter rest |
| Sharp, flat | `^`, `_` before | `^F`, `_B` | F♯, B♭ |
| Slur | `( )` | `(BG)` | Notes sung on one syllable |
| Tie | `-` after the note | `d6- \| d4` | Held across the bar |
| Lyrics | `w:` line under the notes | `w: A-maz-ing_ grace` | `-` splits syllables, `_` extends one |
| Bar line, end | `\|`, `\|]` | `G6 \|]` | Bar boundary, final bar |

## Amazing Grace in both

First verse of New Britain, melody over a harmony mostly a third below, as played in the practice page.

```text
1=G 3/4
Melody:  5, | 1 - q3 q1 | 3 - 2 | 1 - 6, | 5, - 5, | 1 - q3 q1 | 3 - 2 | 5 - - | - - 3 |
            5 - q3 q1 | 3 - 2 | 1 - 6, | 5, - 5, | 1 - q3 q1 | 3 - 2 | 1 - - |
Harmony: 5, | 5, - q1 q5, | 1 - 7, | 6, - 4, | 3, - 3, | 5, - q1 q5, | 1 - 7, | 7, - - | - - 1 |
            3 - q1 q5, | 1 - 7, | 6, - 4, | 3, - 3, | 5, - q1 q5, | 1 - 7, | 3, - - |
```

```text
X:1
T:Amazing Grace
M:3/4
L:1/8
K:G
V:1
D2 | G4 (BG) | B4 A2 | G4 E2 | D4 D2 | G4 (BG) | B4 A2 | d6- | d4 B2 |
w: A-maz-ing_ grace, how sweet the sound that saved a_ wretch like me! I
d4 (BG) | B4 A2 | G4 E2 | D4 D2 | G4 (BG) | B4 A2 | G6 |]
w: once was_ lost but now am found, was blind but_ now I see.
V:2
D2 | D4 (GD) | G4 F2 | E4 C2 | B,4 B,2 | D4 (GD) | G4 F2 | F6- | F4 G2 |
B4 (GD) | G4 F2 | E4 C2 | B,4 B,2 | D4 (GD) | G4 F2 | B,6 |]
```

In ABC, `K:G` makes every F sharp, so the harmony's `F` is F♯, jianpu's `7,`.

## Converting between them

Go through absolute pitch: degree plus key gives a pitch, and the pitch picks the ABC letter and case.

1. **Pitch.** Count degrees up the major scale from the `1=` note. In `1=G`, the unmarked octave runs G4 to F♯5.
2. **Letter and case.** ABC's case boundary sits at C, not at the key's root: `C`–`B` is C4–B4, `c`–`b` is C5–B5. So in G, unmarked `4`–`7` become lowercase `c d e f`, and `4,` is `C`.
3. **Accidentals.** Let `K:` carry the key signature; write `^`, `_` or `=` only for notes outside the scale.
4. **Length.** With `L:1/8`, one jianpu beat is `2`: a plain digit → `2`, `q` → bare letter, `s` → `/`, each `-` → add `2`.
5. **Bars and lyrics.** Bar lines carry over unchanged; jianpu has no lyric line, so ABC `w:` lines are kept alongside.

| Degree in `1=G` | `5,` | `6,` | `7,` | `1` | `2` | `3` | `4` | `5` | `6` | `7` | `1'` |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| ABC | `D` | `E` | `F` | `G` | `A` | `B` | `c` | `d` | `e` | `f` | `g` |

Open question: how to spell chromatic notes on the jianpu side; jianpu-ly's docs we read don't cover it.
