# Music Analysis Lab

Findings from `tools/listenLab`, a Python port of the shipped analysis scored against ground truth. Nothing here is applied to Music Studio yet.

## Setup

- `baseline.py` ports `MusicAnalyzer.clipChroma`, `fluxes`, `keyGuessesOf` and `tempoGuessesOf` exactly; it reproduces `ListenAnalysisTest`.
- Data: GuitarSet (CC BY 4.0), 360 clips of solo acoustic guitar, 30 pieces × 6 players, each as `comp` (chords) and `solo` (single line). Five genres: Bossa Nova, Funk, Jazz, Rock, Singer-Songwriter. Labels: key, tempo, beats with bar positions, chords. All in 4/4, so it tests downbeats, not meter. Audio, features and the venv live in `data/listen` (gitignored); `guitarset.py` rebuilds GuitarSet from the `taohu/guitarset` Hugging Face mirror.
- Also in `data/listen`: SALAMI (sections, 128 live recordings from archive.org), MIR-1K (voice over accompaniment, from a Hugging Face mirror), Groove MIDI Dataset (drums, from Magenta's storage). Each is described where it is used.
- Scores: exact, MIREX weighted (fifth 0.5, relative 0.3, parallel 0.2), top 3, mean certainty on the truth, log loss (lower is better).

## Key

Comp clips, n = 180 unless noted.

| Front end | Profile | Exact | Top 3 | Loss |
|---|---|---|---|---|
| Shipped (2048 rect frame, thinning 0.8) | KK | 0.40 | 0.71 | 1.80 |
| Same, no thinning | KK | 0.44 | 0.77 | 1.61 |
| Long frame (16384 Hann, from 55 Hz), no thinning | KK | 0.53 | 0.86 | 1.34 |
| Long frame | Albrecht–Shanahan | 0.63 | 0.88 | 1.19 |
| Key of chords recognized per second (NNLS chroma, triads) | Albrecht–Shanahan | 0.68 | 0.89 | 1.12 |
| Ground-truth chord labels (ceiling) | Albrecht–Shanahan | 0.96 | 0.99 | — |

Findings:

- Harmonic thinning hurts on real guitar at every share; the gain on synthetic chords does not carry over. The fifth lean seen on At the Bottom is better treated by the steps below.
- The low strings matter: the shipped 150 Hz floor drops the bass, and a 2048 frame cannot resolve semitones there. A long frame (no time resolution is needed for a clip's key) is the largest single front-end gain.
- Albrecht–Shanahan profiles beat Krumhansl–Kessler by about 10 points on comp; Temperley is close behind and slightly better on solo lines.
- Key through recognized chords cuts fifth errors from 15% to 6%. A per-second triad match is enough; 7th templates do not help.
- By genre (chord route): Singer-Songwriter 0.97, Rock 0.86, Funk 0.56, Bossa Nova 0.53, Jazz 0.50. Folk and pop, the studio's material, sit at the top.
- Solo lines are harder: 0.48 at best (soft chord match, Albrecht).
- Chord labels give 0.96, so a music whose notation already holds chords has a near-certain key prior. That beats any audio front end.
- Log-compressed spectra (`log1p(100·|X|)`) scored badly as scaled; untested with a normalized gain.
- A bass-tonic term (bass chroma added to the tonic's fit) hurt at every weight.

Clips combine as the plan predicts (sum of log certainty per key):

| Evidence | Exact | Top 3 | Certainty on truth |
|---|---|---|---|
| One comp clip | 0.68 | 0.89 | 0.53 |
| Comp + solo of one take | 0.73 | 0.95 | 0.62 |
| Two comp clips (two players) | 0.80 | 0.96 | 0.73 |
| Three comp clips | 0.82 | 0.96 | 0.80 |

Temperature: the best log loss sits at 0.08–0.11 for comp, 0.13–0.17 for solo; the shipped 0.1 is fair for chords and overconfident for melody.

## Tempo

Truth within 4%. Acc 2 also accepts double, half, triple and third.

| Variant | Comp exact | Comp acc 2 | Comp top 3 | Solo exact | Solo acc 2 |
|---|---|---|---|---|---|
| Shipped (rect flux, 50–200, bars 1/2/4 at 1, ½, ¼, prior 1 octave) | 0.53 | 0.73 | 0.89 | 0.66 | 0.82 |
| Hann frame | 0.61 | 0.74 | 0.93 | 0.71 | 0.83 |
| Hann, log flux `log1p(100·|X|)` | 0.69 | 0.81 | 0.96 | 0.67 | 0.81 |
| + range 40–240, interior peaks only | 0.69 | 0.81 | 0.97 | 0.62 | 0.82 |
| + bars 1/2/4 weighted equally | 0.76 | 0.88 | 0.97 | 0.64 | 0.87 |
| + bars 1/2/4/8 equal, prior 0.75 octave | **0.82** | **0.91** | **0.99** | 0.72 | 0.88 |

Findings:

- The log flux suits strummed chords: compression stops a few loud strums from ruling the curve. On solo lines plain magnitude flux does as well.
- GuitarSet holds 200 bpm pieces, so the shipped ceiling of 200 made the edge "peak" occasionally right by accident. With a wider range, interior peaks are the honest rule.
- Repetition across the bar is the strongest cue against the wrong octave: weighting 2, 4 and 8 beats as much as 1 cut half and 2/3 errors. Clips here loop a progression at a steady tempo; a live take that drifts will gain less from the 8-beat lag.
- The prior center stays at 120; 0.75 octave is the best spread. Solo lines err mostly at double tempo (running eighths); the tighter prior halves that.
- Certainty is underconfident: the top guess is right 82% of the time on comp but carries 0.48. The best temperature for the new front end is 0.024 on comp and 0.012 on solo (shipped 0.05).

## Beats and Downbeats

Beat tracking by dynamic programming (Ellis 2007) over the log flux with its 0.5 s running mean removed, tightness 300. F-measure within 70 ms against GuitarSet's beats.

| Setup | Comp F | Solo F |
|---|---|---|
| Estimated tempo | 0.68 | 0.54 |
| True tempo | 0.71 | 0.58 |
| True tempo + one marked downbeat (the user's anchor) | 0.80 | 0.70 |

- About a fifth of the clips lock half a beat off, on the "and"; syncopated bossa and funk most, Rock least (0.87). Choosing between a grid and its half-beat shift by chord change made things worse. The user's downbeat marker is the honest cure: one anchor lifts F by 0.09.
- A frame's time is its center. The lab's first pass stamped frame starts and read 27 ms early; the Kotlin analyzer already stamps centers.

Downbeat phase (which beat of four is 1), on true beats:

| Cue | Comp | Solo |
|---|---|---|
| Onset accent | 0.13 | 0.08 |
| Bass energy | 0.44 | 0.13 |
| Chord change, chroma between beats | 0.64 | 0.22 |
| Chord change, chroma window centered on each beat | **0.86** | 0.34 |

- Accent points away from the downbeat: players strum the "and" and anticipate the change on the "and" of 4. Chord change is the cue, read in windows centered on each beat so an anticipated change counts on the beat it leads into.
- Fully automatic (estimated tempo, tracked beats, chord change) gives downbeat F 0.56 on comp; the shortfall is the off-beat lock above.
- Solo lines carry little harmonic rhythm, so downbeats there need the user.

## Meter

GuitarSet is all 4/4, so 3/4 versions were made by cutting beat 4 from every bar of each comp clip, with 10 ms crossfades. The 4/4 control is crossfaded at every beat in the same way, so no splice marks the bar. The cut also drops the anticipated changes on the "and" of 4, so this flatters chord-change cues somewhat. n = 180 per meter.

| Cue (positive favors 3) | 3/4 called 3 | 4/4 called 4 | Balanced |
|---|---|---|---|
| Onset repetition at 3 and 6 beats against 4 and 8, true beats | 0.94 | 0.92 | 0.93 |
| Chord-change phase contrast for 3 against 4, true beats | 0.78 | 0.93 | 0.86 |
| Beat-chroma similarity at 3, 6 against 4, 8 | 0.89 | 0.32 | 0.61 |
| Joint comb: tempo scored with a duple (1, 2, 4, 8) and a triple (1, 3, 6, 12) comb, the winner names the meter | 0.79 | 0.78 | 0.78 |
| Onset cue at the estimated tempo | 0.78 | 0.84 | 0.81 |
| Onset + chord change + joint comb, each scaled by its spread | 0.78 | 0.88 | **0.83** |

- The 4/4 tempo comb (1, 2, 4, 8) misreads 3/4 tempo badly (0.36 exact). The joint comb keeps 3/4 at 0.69 and 4/4 at 0.79, so tempo and meter should be guessed together as (bpm, meter) candidates.
- Meter rides on tempo: with the tempo right, the onset cue calls 3/4 correctly 0.97 of the time; with it wrong, 0.36. Two downbeat markers, which pin the tempo, should make meter near-certain.
- A 4/4 prior trades 3/4 recall for 4/4 accuracy (prior 1.0: 4/4 0.96, 3/4 0.49). Folk and pop are mostly 4/4, so a mild prior is fair, with the user confirming.

- Synthetic meter tests need harmony free of stray repeats: G C D G repeats G three bars apart, a 12-beat echo the triple comb takes for 3/4 even in 4/4. Alternating G and C gives each meter at 0.86 with no accent.

## Sections

SALAMI, Internet Archive subset: 128 live recordings (rock, folk, jazz, world) from archive.org, median 11 large-scale sections each, most with labels from two annotators. Pipeline over beats tracked through the whole song (so the grid follows live drift): chroma (NNLS) and timbre (13 MFCC) averaged per beat, then the methods below. Boundaries are scored with hit F within ±3 s and ±0.5 s against annotator 1's large-scale (uppercase) sections; labels with pairwise frame F.

| Method | F ±3 s | F ±0.5 s | Pairwise label F |
|---|---|---|---|
| Annotator 2 against annotator 1 (human ceiling, n = 65) | 0.73 | 0.64 | 0.69 |
| Foote novelty, kernel 2 × 32 beats, chroma + timbre | 0.49 | 0.18 | — |
| Laplacian segmentation (McFee & Ellis), any k | 0.23–0.36 | ≤ 0.12 | 0.37–0.57 |
| Foote boundaries, labels by k-means of the Laplacian embedding per segment (k = 3) | 0.49 | 0.18 | **0.57** |
| Foote + structural features (Serrà), z-scored and summed | **0.52** | 0.20 | — |
| Same, snapped to estimated downbeats | 0.52 | **0.23** | — |

Findings:

- Self-similarity finds about two thirds of what a second human finds at ±3 s. Published unsupervised systems sit near 0.5 on SALAMI, so this is about par.
- Chroma alone is the weakest boundary cue (0.40); timbre carries as much as harmony in live recordings (a verse and chorus over the same chords differ in texture). The 50/50 mix is best.
- Long kernels win: 32 beats (8 bars of 4/4) beats 8 or 16. Sections in songs are long and live playing is noisy.
- Laplacian segmentation labels beat by beat and fragments into 18–76 pieces; smoothing does not save its boundaries. Its embedding still labels well once Foote fixes the boundaries: repeats get the same letter as often as 0.57 pairwise (human 0.69).
- Timing within half a second is poor (0.20 against the human 0.64); the long kernel blurs the exact beat. Snapping to downbeats helps a little; the user's measure grid should do better, since a section starts on a bar line.
- Figures (`tools/listenLab/viz.py`): [Dont Slip Away on me Tonight](assets/music-analysis-lab/sections-1238.png) (F 0.60) and [San Francisco](assets/music-analysis-lab/sections-1022.png) (F 0.44). Repeated passages show as stripes parallel to the diagonal, sections as blocks. Most estimated boundaries land on annotated ones; letters catch the large repeats but merge or swap close neighbors (a verse and chorus over shared chords).
- How many letters (`letters.py`): k-means at k = 3 always gives three letters, so a three-part A B A comes out A B C. Joining clusters whose centers lie within a distance in the unit embedding fixes it: a synthetic A B A has its two As 0.07 apart and A from B 1.38. On SALAMI pairwise F rises 0.581 → 0.590 on a plateau from 0.4 to 0.6, and the capture keeps its three letters up to 0.6, so 0.4.
- Onto the bar line (`barsnap.py`): a novelty peak lands a beat or two off, early where chords are pushed ahead of the bar (the capture), late where the long kernel lags (a synthetic A B A, one beat late). Snapping forward, the lab's first fix, loses a whole bar on a late peak. On SALAMI at ±0.5 s: raw 0.204, nearest downbeat 0.236, forward 0.171, the most contrasting downbeat within a bar 0.226, and the downbeats within half a bar chosen by contrast 0.240. Contrast is the unlikeness of the 2 bars before and after by chroma and timbre; one bar mostly measures the chord change. Within half a bar by contrast also gets the capture's first bridge and the synthetic's bar lines right, so it is the rule.
- For the studio: estimated boundaries snapped to the measure grid, repeated sections pre-lettered (A, B, A…), the user accepts, nudges by a bar, merges or splits, and names them. The output is the list of named sections with measure counts.

## Chords

GuitarSet comp clips against the lead sheet chords (maj 64%, min 22%, 7 9%, hdim7 5% of the time), scored per frame on root plus major/minor (MIREX majmin: 7 counts as major, hdim7 left out). The JAMS holds a second chord annotation, voicings transcribed from the played notes, with roots taken from the sheet; the key ceiling above used that one.

| Step (each adds to the one above) | Bossa | Funk | Jazz | Rock | S-S | All |
|---|---|---|---|---|---|---|
| NNLS chroma per frame, triad templates, HMM (self 0.99) | 0.36 | 0.35 | 0.33 | 0.65 | 0.72 | 0.48 |
| Chroma averaged per beat, HMM over beats (self 0.7) | 0.39 | 0.36 | 0.36 | 0.67 | 0.80 | 0.52 |
| + 7th templates (7, maj7, min7, hdim7) mapped back to major/minor | 0.51 | 0.38 | 0.41 | 0.70 | 0.77 | 0.55 |
| + bass term: bass chroma (below E3) at the template root, weight 0.25 | 0.55 | 0.39 | 0.42 | 0.74 | 0.79 | 0.58 |
| + prior from the estimated key: diatonic chords +0.2 | 0.59 | 0.39 | 0.48 | 0.80 | 0.87 | 0.63 |
| + changes cheap on bar lines (stay 0.3 on 1, 0.6 on 3, 0.97 elsewhere) | 0.61 | 0.43 | 0.51 | 0.84 | 0.89 | 0.65 |
| Same as the key-prior row, the true key as prior | 0.63 | 0.50 | 0.51 | 0.83 | 0.89 | 0.67 |

Pooling takes, as section repeats would be pooled: the six players of each piece play the same chart at the same tempo, so their beat chroma is summed by beat index (key prior from the summed key evidence, flat stays):

| Takes pooled | S-S | Rock | All |
|---|---|---|---|
| 1 | 0.87 | 0.80 | 0.63 |
| 2 | 0.95 | 0.91 | 0.72 |
| 3 | 0.97 | 0.95 | 0.76 |
| 6 | 1.00 | 0.95 | 0.81 |

Findings:

- Repetition pays: three pooled repeats take singer-songwriter chords from 0.87 to 0.97. Different players err more independently than one player's repeats do, so real section repeats will gain somewhat less; the direction is clear.
- The analyses feed each other. The key prior is worth 5–8 points; a key the user confirmed is worth 2 more. Estimated beats instead of true ones cost 2 points. Bar lines from the downbeat add 2.
- NNLS earns its place for chords: whitened chroma without NNLS scores 0.57 with bass split, plain chroma 0.46. Log-compressed linear chroma fails (0.23): high octaves hold many more bins, and compression lets their noise outvote the notes.
- Jazz and funk stay near 0.5: extended voicings, rootless chords and fast changes. Folk and rock, the studio's material, reach 0.84–0.89 from one take.

## Melody

Two cases: a single line (GuitarSet solo takes, notes labeled per string; the reference is the top sounding note) and a voice over accompaniment (MIR-1K: 1000 karaoke clips at 16 kHz, voice and accompaniment on separate channels with the voice's pitch every 20 ms, mixed here at +5, 0 and −5 dB voice to accompaniment; a quarter of the clips scored). Frame scores: pitch within 50 cents of voiced reference frames (raw pitch accuracy, RPA) and overall accuracy with voicing (OA). Note F: onset within 50 ms and pitch within 50 cents.

Single line (GuitarSet solo):

| Variant | RPA | Note F |
|---|---|---|
| Shipped YIN (threshold 0.15), notes where pitch holds within 0.6 semitone | 0.70 | 0.68 |
| + quiet frames unvoiced (rms under 10% of the 95th percentile) | 0.67 | 0.70 |
| + each note's start snapped back to the onset before it (Hann flux peaks, within 100 ms) | 0.67 | 0.79 |
| + YIN threshold 0.25 | 0.71 | **0.80** |

- YIN locks on a few frames after the attack (median 28 ms late), so snapping starts to onsets is the largest gain. Onsets: plain Hann flux peaks above a running median find attacks at F 0.87; log flux, good for tempo, is worse here (0.71).
- YIN is right on 92% of frames where one note sounds and 23% where a double-stop sounds; its misses fall an octave or a twelfth low. NNLS top note (8192 frame, 512 hop) is worse (note F 0.72): its long window smears notes together. Lifting notes that dip a subharmonic below both neighbors changes nothing.
- Onset-driven notes (one note per onset, the median pitch after the attack) reach 0.77, a shade under snapping.
- Even across genres: 0.77–0.83.

Voice over accompaniment (MIR-1K):

| Method | Voice alone RPA | +5 dB RPA | 0 dB RPA | −5 dB RPA |
|---|---|---|---|---|
| YIN (threshold 0.25) | 0.90 | 0.52 | 0.22 | 0.07 |
| Salience (harmonic sum of spectral peaks, 12 harmonics, α 0.8) + Viterbi path | 0.95 | 0.82 | 0.62 | 0.33 |
| Same, 6 harmonics, α 0.6 | 0.94 | **0.86** | **0.71** | **0.41** |

With voicing by the path's salience against its median (best threshold 0.5 alone, 0.7 at +5 dB, 0.9 at 0 dB): OA 0.90 voice alone, 0.80 at +5 dB, 0.64 at 0 dB.

- YIN reads a lone voice well and collapses under accompaniment; a predominant-pitch tracker (Melodia style) is needed for any take with a backing.
- Salience favors the fundamental best: fewer harmonics and a steeper decay beat 12–20 harmonics; compressing magnitudes (β 0.5) hurts.
- Voicing is the weak part in a mix: accompaniment is always salient, so silence in the voice reads as accompaniment pitch. Salience against the median is the only useful cue found (AUC 0.92 at +5 dB); pitch wobble and slope, meant to catch vibrato, carry nothing (AUC near 0.5).
- MIR-1K's accompaniment is synthetic and its voices amateur; a guitar under a voice, the studio's case, is likely nearer +5 dB.

- Sung notes in a mix (`voicenotes.py`): the salience melody cut where its pitch strays 0.6 semitones from the note's median, notes under 0.1 s dropped. On MIR-1K against its labeled pitch cut by the same rule (a proxy, since MIR-1K labels pitch, not notes), note F at 50 ms is 0.68 with the voice 5 dB over the accompaniment and 0.52 at equal level (0.74 / 0.58 at 100 ms). A 1-semitone cut and median smoothing of the path both do no better; strum onsets belong to the guitar, not the voice, so they are left out.
- Keeping the guitar out (`voicerange.py`, MIR-1K at 0 dB): raising the lowest pitch from E2 to C3 and the voicing share from 0.5 to 0.7 lifts note F 0.52 → 0.57, and leaves 72% of frames voiced against 70% labeled. C3 to E3 as the floor is too high (0.48). On the capture the guitar still leads in places (81% voiced, C3 and G3 among the sung F4, G4, A4): a mic-captured mix of voice and guitar in one range is the hard case.

## Drums

Groove MIDI Dataset (Gillick et al. 2019, CC BY 4.0): 1150 performances by 10 drummers on a Roland TD-11, audio with the played MIDI. Its 503 grooves ("beat" pieces, 13 hours; the rest are fills) are used, 72 of them in the test split. Three classes: kick, snare (with rim), timekeeper (hi-hat and ride). Onset F within 50 ms. Nearly all are 4/4 (5 in 3/4, 5 in 6/8), too few to test meter.

| Method | Kick | Snare | Timekeeper |
|---|---|---|---|
| Log flux in one band each (30–150 Hz, 150–1000 Hz, 5–16 kHz), best threshold per class | 0.79 | 0.61 | 0.79 |
| NMF (KL) with one fixed template per class, learned from isolated hits in the training split | 0.84 | 0.73 | **0.81** |
| Same + 4 free components to absorb toms and cymbals | **0.88** | **0.74** | 0.71 |
| Three templates per class (k-means) | 0.86 | 0.73 | 0.79 |

Recall by how hard the hit was struck (one template, no free components):

| Velocity | Kick | Snare | Timekeeper |
|---|---|---|---|
| Under 40 (ghost notes) | 0.76 | 0.09 | 0.52 |
| 40–79 | 0.94 | 0.46 | 0.93 |
| 80 and over | 0.98 | 0.99 | 0.99 |

The groove: hits folded onto a 16-step bar at the true tempo, a step on when hit in at least half the bars, scored against the same folding of the MIDI:

| | Kick | Snare | Timekeeper |
|---|---|---|---|
| Steps right, against all hits | 0.97 | 0.87 | 0.88 |
| Whole bar right, against all hits | 0.81 | 0.33 | 0.57 |
| Steps right, against hits of velocity 60+ | 0.83 | 0.94 | 0.77 |
| Whole bar right, against hits of velocity 60+ | 0.15 | 0.56 | 0.18 |

Findings:

- Fixed-template NMF is the classic non-learned transcriber and it holds: the backbeat and the firm hits are found nearly always. What it misses are ghost notes, which a chart of the groove can leave out.
- The snare's misses are its ghost notes, so its groove matches firm hits best; kick and hi-hat patterns lean on soft hits too, so they match the full MIDI best.
- Free components help the kick and hurt the timekeeper: they soak up cymbal wash that the hi-hat template would otherwise claim.
- The tempo estimator tuned on guitar reads the drum grooves at 0.68 exact and 0.93 within an octave: busy hi-hats pull it toward double tempo, and the user's tap or downbeat markers settle the octave.
- Against a guitar: a GuitarSet comp take laid under each groove (unrelated tempo, a stress test), drums to guitar by rms, thresholds as tuned on drums alone:

  | Mix | Kick | Snare | Timekeeper |
  |---|---|---|---|
  | Drums alone | 0.86 | 0.68 | 0.79 |
  | Drums +6 dB over guitar | 0.83 | 0.54 | 0.76 |
  | Drums level with guitar | 0.78 (0.81 with free components) | 0.45 | 0.73 |
  | Drums −6 dB under guitar | 0.70 (0.76 with free) | 0.40 | 0.68 |

  The snare suffers most: a strum's broadband attack sits where the snare's does. Kick and hi-hat hold up, and free components help the kick once something else is in the mix. Folding over many bars, as the groove does, should forgive much of the snare's loss, since a missed hit in one bar is outvoted by the others.
- Templates come from one drum module's kits; real recorded drums will want templates learned from them, or free components seeded from the take.

- One template per class, no free components (`drumnmf.py 1`): kick 0.836 on the activation itself at 1.0 standard deviation, snare 0.731 on its rise at 1.0, timekeeper 0.810 on its rise at 0.5. These are the studio's settings; the templates are `data/listen/groove/templates.npz`.
- Telling drums are there (`drumgate.py`), on Groove alone, Groove under a GuitarSet take, GuitarSet alone and the capture: the share of the band spectrum the drum templates explain beside 4 free components overlaps (guitar 0.12–0.36, drums 0.15–0.58; the capture 0.20), and so do the energy above 6 kHz (drums 6 dB under guitar 0.006–0.047, guitar 0.001–0.013) and how peaky that band's onsets are (a pick's attack is as sharp as a hi-hat). A mic capture of a speaker barely carries above 6 kHz (the capture's share 0.001). No gate: the drum track is heard when the user asks for it.

- The capture's drums (the studio's fourth export): the snare on nearly every sixteenth of every section, almost no kick, no hi-hat. The capture holds no drum kit to speak of; the three templates had to explain the whole mix, and the snare's took the strums. Relative peak picking always finds peaks, drums or none.
- On Groove test pieces alone and under GuitarSet comp takes, and GuitarSet alone (`drumhpss.py`, `drumshare.py`, `drumstrum.py`; onset F kick/snare/hat, false hits a second on guitar alone):

  | Setting | Drums alone | Level with guitar | 6 dB under | Guitar alone, false hits/s |
  |---|---|---|---|---|
  | Plain (as shipped) | 0.84/0.70/0.82 | 0.75/0.45/0.75 | 0.67/0.41/0.71 | 1.5/3.5/1.7 |
  | Harmonic/percussive split first (Fitzgerald) | 0.89/0.70/0.81 | 0.84/0.48/0.75 | 0.78/0.42/0.72 | 4.0/3.9/3.4 |
  | 4 free components | 0.88/0.69/0.72 | 0.85/0.44/0.74 | 0.84/0.43/0.70 | 3.7/3.6/4.3 |
  | 4 fixed strum templates (k-means of GuitarSet onsets, takes kept apart) | 0.87/0.70/0.80 | 0.86/0.50/0.75 | 0.85/0.44/0.71 | 3.2/3.2/3.1 |
  | Strum templates, share test 0.1/0.2/0.2 | **0.87/0.71/0.80** | **0.82/0.52/0.74** | **0.78/0.47/0.69** | **0.9/2.0/1.0** |
  | Strum templates, share test 0.2/0.3/0.3 | 0.84/0.71/0.80 | 0.72/0.54/0.71 | 0.63/0.47/0.63 | 0.4/1.2/0.4 |

  The share test counts a peak only where the drum's template explains that share of the frame's band spectrum; alone it never moves the snare (its template is a strum to the NMF), but beside strum templates it does. Free components take drums too and cost the hi-hat; the split sharpens strum attacks and raises false hits.
- Groove steps lit of 16 on guitar alone, voted over a take's bars on its true beats (kick/snare/hat): plain 1.0/6.6/2.3; strum templates with shares 0.1/0.2/0.2, 0.2/2.5/1.2; with a vote of 0.75 instead of 0.5, 0.1/0.5/0.3. The studio takes the strum templates and shares 0.1/0.2/0.2 at the 0.5 vote; the stricter vote is untested on true grooves and stays open.

## The Chain

The whole pipeline on assembled songs (`songsim.py`): GuitarSet comp takes of two pieces sharing a tempo, laid end to end as A B A B A, each repeat by another player and cut to whole bars, about 2½ minutes each. Five piece pairs × six player rotations = 30 songs. Beats are tracked over the whole song, sections found by self-similarity (Foote + structural novelty, Laplacian letters, k = 2), each section's chords charted with its repeats pooled beat by beat, scored against the lead sheets. The two pieces of a song are in different keys, which a real song would not be; it makes the key prior's scope matter here.

| Step | Boundary F ±3 s | Pairwise letters | Chords |
|---|---|---|---|
| Sections as found | 0.76 | 0.86 | — |
| Adjacent segments with the same letter merged | **0.86** | 0.86 | — |
| Each segment charted alone, one key prior for the song | | | 0.56 |
| Each section alone, key prior per letter | | | 0.64 |
| Repeats pooled (aligned within ±4 beats), key prior per letter | | | **0.67** |
| Same, aligned at any offset | | | 0.63 |
| True sections, each alone, key per letter | | | 0.66 |
| True sections, repeats pooled, key per letter | | | 0.70 |

On the true beat grid, standing in for the user's measure grid (every fourth beat a bar line):

| Step | Chords |
|---|---|
| Sections as found, merged, each alone | 0.65 |
| Same, repeats pooled with a chroma alignment search (±4 beats) | 0.69 |
| Boundaries snapped to bar lines, repeats pooled bar for bar, no search | 0.71 |
| True sections, each alone | 0.67 |
| True sections, pooled with the alignment search | 0.71 |
| True sections, pooled bar for bar, no search | **0.77** |

Findings:

- On a measure grid, pool repeats bar for bar and do not search for an alignment: the search finds false matches and costs 6 points even with true boundaries. With boundaries the user has confirmed, pooling takes the chart from 0.67 to 0.77; with estimated boundaries snapped to bars, to 0.71. The gap is boundaries a bar or more off, the nudge the user makes.
- Charting per bar or half bar scores the same as per beat (0.65–0.66 on GuitarSet takes): the misses are wrong chords, not wrong timing, so a chart by measure loses nothing.
- Structure comes through: after merging, most songs read exactly ABABA (the rest drop a final repeat), boundaries land within 3 s 86% of the time.
- A section cut in two must be merged before pooling; otherwise its halves pool against whole repeats and misalign (0.51, worse than alone).
- With estimated beats, pooling gains 3 points (0.64 → 0.67): beats tracked over a whole song drift in phase between repeats.
- Each letter's key, read from all its beats, is the right scope for the prior when sections differ in key; in a real song one key read from the whole is the same thing.

## A Captured Clip

At the Bottom, captured mic-to-speaker from a semi-live recording (2:53, Opus, `data/listen/captured`), run through the whole chain by `field.py`. The chart in `docs/chords` is a loose guide, not a label, so the reading is by ear against it.

- Key: C major 0.88 (F 0.04). The shipped analyzer said G 46% / C 44%, so the fifth lean is cured.
- Tempo and meter: 106 in 4 at 0.67; meter 4 at 0.82. The beats drift from 108 to 106 over the take, which the DP tracker follows.
- Downbeat by chord change: a clear phase (0.24 against at most 0.12).
- Sections with k = 3: A 0:00, B 0:13, C 0:46, B 1:09, C 2:17, A 2:42. Read as instrumental, verse, bridge, verse, bridge, instrumental. With k = 2 the instrumental joins the verse.
- Chords change on beat 4, ahead of the bar line, and an F or G often lasts 2–3 beats. Summing by bar smears them out, and the GuitarSet HMM (temperature 0.1, stay 0.7) swallows them. Temperature 0.05 and stay 0.5 hold them: verse lines read C F C / C F G / C F / C G C. The same setting also lifts the assembled songs (alone 0.67 → 0.71, pooled by true sections 0.77 → 0.82), so it is the new default. A bass weight of 0.5 fixes the capture's Em-for-G but costs GuitarSet (pooled 0.82 → 0.77); 0.15 to 0.25 is best there.
- Boundaries land 1–5 beats early, because the pushed chord change sets off the novelty. Snapping up to the next bar line fixes the first bridge. The second still sits a bar off its repeat, so unaligned pooling mixes F against C. Alignment by whole bars (±2 bars) lines them up: the pooled bridge reads F G C F | F G Am F | G, with G heard as Em where the bass is G.
- Long, uneven sections (a verse with an instrumental and spoken part) do not pool at one offset: pooled verses lose their F and G. Pool only sections of matching length, or chart such sections alone.
- Ruled out on the assembled songs: smoothing by the recurrence matrix (Cho & Bello) with no sections, 0.705 → 0.704 / 0.696 / 0.677 at weights 0.5 / 1 / 2; and a minor chord yielding to its relative major when the bass sits on the major's root, 0.705 → 0.702.

- The studio's own port (2026-12-05) heard A 0:00, B 0:13.6, C 0:47.0, B 1:09.4, C 2:17.0, A 2:42.0. The navigator reads them as intro and outro, verse, chorus (or bridge). Notes and directions for the next round live beside the clip in `data/listen/captured/At The Bottom Of Everything listen 4.md`: underlap (sections share a letter only when each covers the other), a prior toward bar counts in 4s and 8s, and voicing per beat to tell sung, spoken and instrumental apart.

## Directions: Tracks in Stages

From the navigator's listen to the first melody track (2026-12-05): on At the Bottom the melody caught the bass line and the voice as one, "bassvocals". Notes for the next round:

- Bass gets its own track. It is mostly a single line, so it fits the melody model: a `MelodyType` on the melody track, Vocal and Bass to begin with.
- A catchall notation track for guitar or piano parts: notes that may sound together or alone, free of a lyric, like a piano roll. Bass may want it someday, though a single line fits it well.
- Analyze tracks in stages, each informing the next: beats and chords, then bass, then voice. Bass sits in a steady, limited range with an upper limit to lean on; once its line is known, subtract it (its notes and their harmonics) before reading the voice, which has a softer lower limit of its own.
- Removing is easier than adding: a user can listen and scuttle notes that do not belong far more easily than find the missing ones. Aim for output that is easy to work with rather than perfect, leaning toward recall.

Leadline's additions:

- Bass is half heard already: the chord stage reads note activations below E3 for its bass term. A bass line could come from those activations per half beat, with the chord's root as a prior (a bass plays the root most of the time) and a path that keeps the line in a steady range. A bass guitar reaches E1, below the dictionary's E2, so the notes and the spectrum would extend down, wanting a longer frame to part semitones there.
- Bass notes mostly land on beats and their halves, so reading bass per half beat on the grid, rather than per frame, suits it and is cheap.
- For the voice, besides subtracting the bass: the voice's range above the bass's upper limit, and vibrato or formants as a later cue to tell it from a guitar in the same range.
- Recall with a handle: keep each note's salience as its confidence, so the user can sort or thin the weak ones, or a sensitivity setting re-thresholds the saved line without analyzing again.
- The stage order also suits the drums, which stand apart: they can run beside bass and voice once beats are known.

## Directions: The User's Word Before Analysis

From the navigator (2026-12-05): the user knows what the recording holds, so they guide the analysis before it runs. The analyzer then doesn't crunch away at parts that aren't there or barely sound, like the drums on At the Bottom. There is no bottom to what a user might give to sharpen the output.

- **Expected tracks:** first, a row of checkboxes for chords, melody, bass and drums. A stage runs only when its track is checked, and the drums join the main pass rather than standing apart. Anything unchecked is never heard, so it can't be wrong.
- **Lyrics given before analysis:** align the text to the voice by phonemes. Turn the text into phonemes with a pronouncing dictionary, then match them against the audio's phoneme posteriors, or against plain voicing and onsets, with forced alignment (Viterbi over the phoneme sequence). This is likeliest on a voice-only take, but sung syllables tied to melody notes might work under a guitar too. Each syllable lands on a melody note as its lyric.
- **Other givens worth asking for:**
  - **Key and meter:** a known key fixes the chord prior, and a known meter skips the 3/4 or 4/4 question.
  - **Tempo, or a tap along:** a few taps seed the beat tracker and settle doubling and halving.
  - **Capo or tuning:** for chord names as played.
  - **Instruments:** guitar alone, guitar and voice, or a full band. This picks the note dictionary (bass guitar reach, E1), the strum templates and the drum share test.
  - **A section map:** marking where the verse and chorus start, or just how many sections, turns section finding into labelling.
  - **Where the voice sings:** a marked passage teaches the voice's range and timbre, which helps tell it from the guitar.
  - **A chord chart:** turns chord recognition into alignment, a far easier problem. The song's chart, rough as it is, already exists for At the Bottom.
- **Corrections that feed back:** after a pass, the user fixes a downbeat, a section bound or a chord, and the later stages run again from that point. This fits the staged chain, since each stage reads only what came before it.
- **Saved with the clip:** the givens live on `ListenClip` beside the analysis, so a second run reuses them and an export carries them for the lab.

## Bass

GuitarSet comp takes on true beats (`bassline.py`): the reference is the lowest note sounding at the middle of each half beat, the guitar's own bass. Read from NNLS note activations per half beat:

| Method | Exact | Pitch class |
|---|---|---|
| Loudest of E2 to D♯3 | 0.483 | 0.554 |
| Loudest of E2 to G3 | 0.512 | 0.591 |
| Lowest above half the loudest | 0.526 | 0.582 |
| Octave-folded pitch class, then an octave | 0.447 | 0.521 |
| Path through E2 to G3, 0.05 a semitone | 0.523 | 0.599 |
| Same, true chord root +1.0 | 0.573 | 0.660 |
| Same, estimated chord root +1.0 | **0.556** | **0.643** |

- Per half beat beats per beat (0.512 against 0.499); decay 0.8 beats 0.6.
- The estimated root prior holds up to +1.0; at +2.0 it trusts wrong chords (0.540).
- On the capture the line reads like a bass, walk-ups included: F | G B | C | F through the bridge, G2 B2 C3 into the verse's C. A bass guitar reaches E1, below the dictionary's E2, so its octave may read high; its pitch class is what this tests.
- Staging bass before voice (`voicebass.py`): taking the bass's pitch (±0.5 semitone) out of the voice's salience cuts the capture's notes below A3 from 131 to 82, but costs MIR-1K at 0 dB 0.570 → 0.519, where the low path often follows a male voice itself. Left out for now; a bass note doubled in the melody is easier to scuttle than a sung note lost.

### The capture's three tracks (2026-12-05)

From the studio's export (`At The Bottom Of Everything listen 4.analysis.json`): melody 381 notes C3–C♯6, bass 118 notes E2–G3. The navigator heard the melody steal the bass: played alone the bass track had few notes for a plucky line, played with the rest it was all there.

- Theft by octave: of 425 voiced melody half beats, 242 sit on the bass's pitch class, 151 of them an octave above it and 57 on it. A bass note's second harmonic sits on the octave above, and harmonic-sum salience takes it for a fundamental. In verse 1 the bass holds C3 under a melody of C4, C3 and G3.
- The voice in C major also sings C4 over a C chord, so dropping melody notes on the bass's octave would cut real singing (the MIR-1K cost of zeroing bins says as much).
- Notes running together: the bass merges each run of half beats on one pitch into one note, so a line plucking C3 every eighth reads as one long C3.
- Ideas: subtract the bass's harmonics from the spectrum, scaled to its loudness, before reading the voice; split bass runs at low-band onsets; the voice glides and wavers where a bass note sits still and starts on the beat; a confidence on each melody note that drops where it doubles the bass.

- Splitting the bass at re-plucks (`basssplit.py`, GuitarSet comp, reference the notes on the two lowest strings below G♯3, onsets within 100 ms, pitch class): note F with runs merged 0.249 (32 notes a take against 72); split where the note's activation rises 1.2× 0.348; split at onsets of the spectrum below 300 Hz 0.408–0.411 (82 notes), flat from 1.0 to 1.5 standard deviations and 0.05 to 0.1 s of reach. Taken at 1.0 and 0.07 s, leaning to recall.
- Taking the bass's harmonics out before the voice (`voiceharm.py`): during each bass note, the spectral peaks at its first 8 harmonics scaled down. Unguarded it costs MIR-1K at 0 dB (0.570 → 0.548–0.555), the low path there often being a male voice. Guarded to bass notes below C3, the voice's floor, where the line cannot be the voice: 0.580 at half strength, 0.574 at 0.2. On the capture it moves melody notes an octave over the bass 162 → 147 and on its pitch class 262 → 226: modest, since 60% of this bass reads at C3 or above, likely a bass guitar an octave below where the E2 floor lets it read. Extending the bass down to E1 would bring the guard to bear.

- The capture's bass sounds an octave below where it read: the melody's thefts in verse 1 were C3, G3 and C4, the 2nd, 3rd and 4th harmonics of C2, and the spectrum holds more energy at C2 (65 Hz) than at C3.
- Reaching the dictionary down to E1 (`basslow.py`, notes from E1, spectrum from C1) costs a guitar: on GuitarSet comp, key 0.683 → 0.650 and the guitar's bass exact 0.556 → 0.509 (read an octave low), chords 0.708 → 0.714. Its share of low activation below E2 cannot tell a bass guitar is there (guitar alone, median 0.37, up to 0.59; the capture 0.58).
- The raw spectrum can: energy from 30 to 78 Hz against 82 to 330 Hz is at most 0.006 on GuitarSet comp, 0.28 on the capture. Above 0.05, the bass is read from the E1 dictionary in its own pass, chords and key keeping the E2 one.
- On the capture with the bass from E1 and its harmonics quieted for the voice below C3: the bass sits below C3 75% of the time (C2, F1, G1, B1), and melody notes on the bass's pitch class fall 226 → 137, those below A3 133 → 94. A dearer jump (0.1, 0.2) steadies the octave but holds the wrong one longer (161 on the bass's class at 0.2); 0.05 stays.
- Open: the bass still flips between C2 and C3 (52 octave jumps); a prior toward the lower of two active octaves, a bass being the lowest voice, is the next idea.

- The studio's third export (bass from E1, harmonics quieted below C3): the bass reads in its own octave (C2 182, F2 88, G1 46, F1 26), yet still plays C3 142 times, and under the melody's C3 and C4 the bass sits on C3 75 times: the navigator's "high bass C dancing up". The guard stopped just short, C3 being the voice's floor.
- Widening the guard (`voicebassguitar.py`, MIR-1K at 0 dB on the 130 of 200 clips that sound below a guitar, and the capture's notes on the bass or its 2nd to 4th harmonics): none 0.606; below C3 0.612, capture 179; through C3 0.609, capture 130; every bass note 0.601, capture 129; every note at 0.2, 0.585. Through C3 takes nearly all the capture's gain at little cost, so the guard now includes the voice's floor.

## Calibration

Fitted temperatures give honest certainty. Key, chord route, comp at 0.105: guesses saying 0.43 / 0.61 / 0.81 were right 0.36 / 0.70 / 0.87 of the time. Tempo, comp at 0.024: saying 0.59 / 0.81 / 0.97, right 0.69 / 0.92 / 0.94. The shipped tempo temperature 0.05 is badly underconfident: guesses saying 0.18 were right 0.76 of the time. Temperatures were fit on the same clips they are checked on, so expect slightly less in the field.

## Reference Sets

A clip may come as a capture (the target), the official audio (truth for timing, start and sections) and a chart in `docs/chords` (may drift). `reference.py` aligns the chart's chords to the official audio's beats (a monotonic path through triad templates with a bass term), finds the music's start where the official audio leaves digital silence, and carries both onto the capture by the offset between the two recordings' onset envelopes. Its input is a hand-written chart file in `data/listen/refs/<song>.chart.json`, its output `<song>.truth.json`. New Slang: the capture runs 2.51 s behind the official audio with no drift, the music starts at 4.31 s, and the ten sections run Intro, Verse, Chorus, Verse, Chorus, Instrumental, Verse, Chorus, Instrumental, Outro (notes beside the clip).

## Audio Check and Start

`audiocheck.py`, against the wrong-mic capture, room tone, white, pink and brown noise, a 60 Hz hum, random knocks, the two captures, GuitarSet and SALAMI.

- Music is heard when 1% of the frames repeat at a pitch (YIN dip under 0.3, 70 Hz–1 kHz) or the level from 150 Hz to 4 kHz ranges 6 dB from its 10th to 95th percentile. Every noise clip scores no periodic frames and at most 3.2 dB; the least periodic SALAMI song scores 0.004, and every music clip passes one cue or the other.
- Level alone fails: dense live rock ranges only 5 dB, and brown noise ranges 15 dB across the full band. A steady pulse fails too: a hum scores 0.97 and some music 0.11, against knocks at 0.15.
- The start: only when the opening second (after half a second for the mic to settle) is 12 dB below the recording's median level is there a lead to cut. The music then starts where the band level rises 6 dB over the opening and holds a quarter of the next second, walked back while the 4 s before it hold periodic frames (5% of them), since noise never repeats at a pitch, then backed off 1 s. New Slang's capture: 3.90 against 4.31, its intro faint enough to sit near the room. Room added before a clip: within the lead every time, the walk stopping at once.
- A floor read from the whole recording, rather than its opening, takes a quiet passage of the music as the floor and starts late. Periodicity alone misses faint music in room noise (New Slang at 9.95).
- On SALAMI, live recordings whose leads are crowd noise, the start is early (harmless) for most. By level alone 10 of 128 cut into a soft intro, two by most of it (10.5 of 14.4 s, 2.3 of 3.5 s). The walk brings those back: 5 now start late, by 2.1 s at most, each an intro with no notes in its first seconds (drums, swells). A walk of 1 s stops at the gaps between phrases; 4 s bridges them.
- A 50 or 60 Hz hum with its harmonics is not heard as music (no periodic frames, under 2 dB). Speech would likely pass, untested.

## Section Names

`sectionnames.py`, by place alone, on SALAMI's function labels (intro, verse, chorus, bridge and pre-chorus, solo and instrumental, outro) and New Slang.

- The rules: the first section is the Intro and the last the Outro, given four or more sections. A short section (8 bars or fewer) that always comes just before the same repeated section is a Bridge, and that section the Chorus. Of the remaining repeated groups, the first is the Verse and the next the Chorus. The rest: the intro's group in the middle is Instrumental, a short section a Bridge, a longer one Instrumental. A name that occurs more than once is numbered, Verse 1, Verse 2; Intro and Outro never are.
- On SALAMI's own sections the names agree with the labels for 0.51 of the time, against 0.26 for calling everything a verse. Intro 0.90, Outro 0.94, Verse 0.60, Chorus 0.50, Bridge 0.19, Instrumental 0.32. New Slang, on its own sections: every name right.
- Always taking the edges beats taking them only when short (0.48) or when their group never recurs. The louder of the two repeated groups as the chorus costs 0.06: live levels do not mark the chorus.
- On the lab's sections the names agree 0.32 of the time. The names are only as good as the sections: New Slang's novelty puts a bound 5 s into a 38 s intro, and its letters regroup when the lead is cut (0.52 uncut, 0.22 cut). Section bounds and letters are the next round.
- Instrumental is the weakest name, since place cannot tell it from a verse. Voicing per section (the melody's salience against its median) is the cue to try.

## Profiles and the Dev Set

- Waveform Profiles (`waveprofile.py`, `data/listen/profiles/<name>.npz`): each recording's features worked out once, on three clocks (10 ms frames, 50 ms ticks, tracked beats): level, band level, onset, periodicity, voice salience, NNLS chroma and bass, MFCC, the downbeat phase and the music's start. Section experiments read arrays, and their heavy intermediates (Foote and structural novelty, the Laplacian embedding) are kept beside each profile as `<name>.derived.npz`.
- Music Profiles (`musicprofile.py`): a song shaped like a `MusicSheet`, each fact with its source (chart, ear, official audio, lab) and certainty: `refs/<song>.profile.json` for the truth, `profiles/<clip>.heard.json` for what the lab heard, compared side by side.
- The dev set (`devset.py`, `refs/dev.json`): 24 SALAMI songs, 4 from each of six strata (section count in thirds, verse and chorus form or not), seeded. A run scores the dev set and every reference set in about a minute; the full set waits for milestones. Dev and full agree on the rankings in the table below; close neighbors (z 1.25 against 1.5) can swap.
- Reference sets now: New Slang (sections by chart), Bruises and Pardon Me (sections by the navigator's ear: Bruises plays C F Am G throughout, and Pardon Me's chart has no chords for its intro or solo). Bruises' tempo was the lab tracker's 139 until V1; its truth is now 185.1, the gated tracker's reading of the official audio (Beat This: 187.5).

## Section Bounds and Letters

`bounds.py`, method against method: SALAMI's large-scale sections (hit F within 3 s and 0.5 s, pairwise label F), the reference sets (hits within half a bar and a bar and a half), and names end to end.

| Method, full set | F 3 s | F 0.5 s | Pairs | Names |
|---|---|---|---|---|
| Shipped shape: peaks snapped, k-means letters, same-letter neighbors merged | 0.31 | 0.16 | 0.60 | 0.29 |
| Every snapped peak kept, k-means letters | **0.51** | **0.26** | 0.60 | 0.33 |
| Peaks lettered by alignment (z 1.5), merged, edge material | 0.49 | 0.25 | 0.43 | **0.45** |

- Merging neighbors of one letter is what lost the bounds: an intro and a verse over one progression (New Slang, At the Bottom), or a verse and an instrumental, share a k-means letter, and their bound went with the merge. The novelty peaks already held them.
- Letters by alignment: two segments share a letter when, aligned at their best offset within 2 bars, their beats are alike on average 1.5 spreads above the song's typical pair, and the shorter is at least half the longer (the underlap rule). A window may not lie over the other's own beats, or a short segment matches its neighbor at 1.0. Letters this strict keep intro, verse, chorus and instrumental apart, so merging same-letter neighbors is safe again. Pairs fall because a long section split by a stray bound matches nothing; names rise because the groups that remain are true.
- Edge material: a group heard only within the first two and last two sections plays both intro and outro, and the Intro and Outro run on through it. On detected sections it lifts names 0.49 → 0.52 (dev), since detected edges fragment (New Slang's quiet first bars, then its intro proper). On SALAMI's own sections it costs 0.51 → 0.47, so it belongs to detected sections only.
- Names on the references, aligned z 1.5: New Slang 0.46, Bruises 0.67, Pardon Me 0.68; with k-means letters 0.57, 0.18, 0.08. Bruises, one progression throughout, finds 8 of its 10 bounds by tone color.
- Pardon Me's choruses start 4 bars early: the bound lands on the pre-chorus line ("I know that I can be…"), where the harmony turns, which the ear folds into the verse. Named by place, a short section before the chorus is a Bridge, so the shape is sound and the ear is the finer reading.
- No lateness on SALAMI: the nearest bound to each true one sits 0.07 s early at the median.

Ruled out:

- Bounds chosen together on the bar grid by DP, with a cost per section and a prior for 4, 8, 12 and 16 bars: F 3 s 0.31–0.35 on the dev set, against 0.51 for every peak kept. The prior pulls bounds off their peaks.
- Steps in level or in periodic share added to the novelty: 0.25–0.32. New Slang's 6 dB step into its first verse and its instrumentals' periodicity drop (0.05 against 0.25) are real, but across SALAMI the steps fire inside sections as often as at bounds.
- Voice salience (the strongest pitch from E3 to C6 against its median): a guitar fills the same range, so it marks no vocal entry.
- Letters by beat chords (a triad per beat, agreement at the best offset): names 0.37–0.43; chord estimates are too noisy per beat to match repeats.
- More k-means letters (k 4, 5) or a looser join: pairs fall, bounds unchanged. A lone segment joining its nearest group at a looser threshold: names fall 0.03–0.06.
- Peak spacing and kernel width: 4 bars apart on an 8-bar kernel stays best on SALAMI; 2 bars apart helps Pardon Me (0.55) and costs SALAMI 0.04.

Next: a long section split by a stray bound (New Slang's second chorus at 2:02) matches nothing under the underlap rule; joining bounds whose two sides align with one earlier section would heal it. New Slang's third verse (6 bars) and Bruises' Verse 2 and Verse 4 bounds are still missed.

## Tempo and Meter, V1

Bruises read 139 bpm in 3/4 (the studio's v0) or 139 in 4/4 (the lab), where Beat This reads 187.5 on the official audio and 93.7 on the capture, and Tunebat 185. 139 is ¾ of 185: the triple comb at 139 lays its 3, 6 and 12 beats on the true bar, 2 bars and 4 bars, while its own beat (0.43 s) does not repeat at all (onset autocorrelation −0.06, against 0.39 at 185's beat). The bars were right and split in three.

`tempometer.py`, the joint comb against variants that ask the beat itself to pulse, on GuitarSet's spliced 3/4 and 4/4 (`meter.py`) and the reference sets:

| Variant | 4/4 tempo / meter | 3/4 tempo / meter | Bruises official, capture |
|---|---|---|---|
| Joint comb (as in the lab) | 0.79 / 0.86 | 0.69 / 0.76 | 139 in 3, 139 in 3 |
| A candidate whose beat does not repeat (autocorrelation ≤ 0) scores nothing | 0.79 / 0.86 | 0.69 / 0.76 | 185 in 4, 93 in 4 |
| Fit capped at the beat's own autocorrelation | 0.72 / 0.85 | 0.62 / 0.69 | 93 in 4, 93 in 4 |
| Beat lag weighted as much as the rest together | 0.77 / 0.87 | 0.66 / 0.71 | 93 in 4, 93 in 4 |

- The gate costs nothing on GuitarSet and New Slang and Pardon Me keep their tempo. `jointmeter.guesses` carries it now; Bruises' truth was rebuilt with it (185.1 bpm on the official audio, sections 15–17 bars; the v0 truth is kept in `refs/v0/`).
- 185 against 93 is a plain octave, which the prior settles; Beat This reads 93.7 on the capture too. Which one the ear wants is the navigator's call.
- At 93 the lab's beats lock on Beat This's off-beats (F 0.98 against its half-beats, 0.00 against its beats): the backbeat of a 185 grid. The downbeat cannot come out right from there; this is the timing the navigator hears as wrong, and the user's downbeat marker or Beat This is the cure.

Beat This (Foscarin, Schlüter & Widmer, ISMIR 2024: a transformer giving beats and downbeats with no DBN, the state of the art on Western pop; MIT licensed, weights public):

- Agrees with the lab on New Slang and Pardon Me (beat F 0.97, 0.98 against the lab's beats); its downbeats agree with the lab's phase on both (F 0.68, 0.58, Beat This marking some bars 2 beats long).
- Cost on a 4-minute song: small model 8.2 s on one thread, 2.7 s on four; full model 14.0 s and 4.3 s. ONNX export is untested.
- Sections built on its beats (`beatthis.py`, profiles `bt.<name>`) score worse: dev names 0.598 → 0.578, Bruises and Pardon Me well down. Its tempo octave differs from the lab's on 6 of 24 dev songs, and the section kernels count beats, so the comparison is not even; sections would want kernels in bars or seconds before it could be.
- GuitarSet is in Beat This's training data, so it is not scored there. Its published GTZAN scores (held out) are beat F 0.89, downbeat 0.78; a DP tracker of the lab's kind sits well below.

## Ghost Sections

New Slang and Bruises open on a near-silent Intro before the real one and close on a near-silent Outro after it. Two faults make them (`ghosts.py`):

- Edge material: the rule that lets the Intro and Outro run on through a group heard only at the edges names two neighbors Intro, and each stays a section. Joining runs of one edge name makes them one: dev sections 6.4 → 5.1 over the truth, refs New Slang 14 → 12 of 10, Bruises 12 of 11 → 10, Pardon Me 11 → 9 of 9, bounds up on all three, names unchanged.
- The tail after the music: the analysis runs to the recording's end, so the room after the last note is a section. The music's end is found as its start is, run backward (the closing second 12 dB under the median, the level rising 6 dB over it and holding, walked on while periodic ticks continue, a 1 s tail). New Slang ends at 230.2 of 233.6, Bruises at 242.9 of 244.0, Pardon Me at its last sample. On SALAMI the end sits 0.07 s from the truth at the median; where it is late, applause is kept; where it is early (24 songs, by 1–20 s), it cuts tails the annotators counted that sit 15–45 dB under the song.
- A section far under the song's level (15 dB) joined to its neighbor costs SALAMI names 0.457 → 0.433, and is ruled out.

## Separation

Rustbeard's writeup (`docs/bounty/instrument-separation.md`) lists deep separation, transcription and classical DSP. Tried here: HTDemucs (`stems.py`), Spleeter's 2- and 4-stem models as ONNX (`spleeter.py`), and Basic Pitch.

| Model | 4-minute song, 1 thread | 4 threads | Stems |
|---|---|---|---|
| HTDemucs (PyTorch) | 221 s | 75 s | drums, bass, other, vocals |
| Spleeter 2-stem, vocals model alone | 3.8 s (+0.5 s STFT) | 2.7 s | vocals (the accompaniment is the rest of the mix) |
| Spleeter 2-stem, both models | 7.0 s | 5.4 s | vocals, accompaniment |
| Spleeter 4-stem, all four models | about 20 s | | vocals, drums, bass, other |
| Basic Pitch (ONNX) | 20.4 s, all cores | | notes |

HTDemucs is past the budget; Spleeter's vocal model is not. Spleeter's U-Net runs on magnitude frames (4096 Hann, hop 1024, the lowest 1024 bins, so stems stop at 11 kHz), a few 512-frame splits at a time, or a long song runs out of memory. Its stems are the mix's spectrum under a ratio mask. The 4-stem files use ELU activations; read through a 2-stem port they return noise.

### The voice as a section cue

`vocals.py`: the vocal share of each frame, vocal energy against the rest from 200 Hz to 4 kHz in dB. A section is sung when 0.15 of its frames stand above −6 dB.

- On the references every instrumental section, and each intro and outro without singing, reads unsung (vocal share −38 dB or under at the median, 0.00–0.07 of frames voiced), and every sung one above −14 dB (0.26–0.81 voiced). The vocal model alone gives the same share as both (correlation 0.998). HTDemucs gives the same picture.
- On the navigator's own capture (At the Bottom) the instrumental after the first chorus, which the second verse swallowed, reads unsung from 1:10 to 1:35.

| Sections (end cut and edges joined throughout) | SALAMI dev names | Full set names | Full F 3 s | Full F 0.5 s | New Slang | Bruises | Pardon Me |
|---|---|---|---|---|---|---|---|
| Alignment letters | 0.464 | 0.427 | 0.502 | 0.257 | 0.45 | 0.49 | 0.68 |
| Unsung middle sections named Instrumental, kept out of verse and chorus | 0.581 | **0.526** | 0.502 | 0.255 | 0.60 | 0.56 | 0.68 |
| + steps in the voice added to the bound curve (0.5, over 8 beats) | 0.586 | 0.515 | **0.516** | **0.266** | **0.73** | 0.56 | 0.68 |
| + neighbors of one letter merged | 0.598 | 0.503 | 0.512 | 0.263 | 0.73 | 0.56 | 0.68 |
| + an unmatched section split where both halves match | 0.605 | 0.505 | 0.511 | 0.261 | 0.84 | 0.56 | 0.68 |

- Naming by voice is the largest gain the names have had: the instrumental was the weakest name, and the mix's own voice salience could not find it (a guitar fills the same range).
- Voice steps as bounds catch vocal entries: New Slang bounds 0.50/0.60 → 0.67/0.78 (half a bar / a bar and a half). Over 4 beats they fire at phrase gaps (names fall); over 16 beats SALAMI likes them (F 3 s 0.540 dev) and Pardon Me does not (names 0.30).
- The sung threshold is flat from 0.08 to 0.22 of a section's beats; 0.15 is taken.
- Merging and healing help the dev set and the references and cost the full set a shade; both stay open. The heal finds New Slang's fused third verse and chorus, but splits them 10 s late.

### The sung line from the stem

MIR-1K, the salience melody (6 harmonics, decay 0.6) on the mix and on Spleeter's vocal stem (`vocalmelody.py`, `stemnotes.py`):

| Voice over accompaniment | Mix RPA / OA | Stem RPA / OA | Mix note F | Stem note F |
|---|---|---|---|---|
| +5 dB | 0.84 / 0.76 | 0.85 / **0.87** | 0.68 | **0.76** |
| 0 dB | 0.70 / 0.57 | 0.79 / **0.82** | 0.52 | **0.70** |
| −5 dB | 0.41 / 0.33 | 0.64 / **0.69** | | |

- The stem cures voicing: false voicing at 0 dB falls from 0.71 to 0.09, with salience against its median still the voicing rule (0.5). Voicing by the vocal share instead does no better on the stem.
- On At the Bottom the stem's melody is voiced 58% of the time against 95% on the mix, and its notes below A3, where the guitar and bass were stolen, fall from 45% to 23%. The bass guards of the Bass section become needless when the voice is read from its stem.
- Basic Pitch on the stem: note F 0.57 / 0.54 at +5 / 0 dB, under the salience melody on the same stem, at 20 s a song. Ruled out for the voice.

### Drums from the stem

Groove test pieces under GuitarSet comp takes (`drumstem.py`), the studio's NMF (strum templates, shares 0.1/0.2/0.2), onset F kick/snare/hat, and false hits a second on guitar alone:

| Read from | Drums alone | Level with guitar | 6 dB under | Guitar alone |
|---|---|---|---|---|
| The mix (as shipped) | 0.87/0.71/0.80 | 0.82/0.52/0.74 | 0.78/0.47/0.69 | 0.9/2.0/1.0 |
| Spleeter's drum stem | 0.86/0.71/0.75 | 0.74/**0.67**/0.66 | 0.60/**0.61**/0.64 | 0.0/**0.3**/1.5 |

- The stem frees the snare from the strums: F 0.52 → 0.67 under guitar, false snare hits 2.0 → 0.3 a second. It costs the kick (part of it goes to the bass stem) and the hi-hat (the stem stops at 11 kHz).
- The snare from the stem and the kick and hi-hat from the mix would take the best of each; untested together. The drum model costs about 6 s more.

Untested: the bass stem (no labeled bass in the lab's data), Open-Unmix, RoFormer models, and the classical streaming pipeline of the writeup. The vocal stem settled the voice and guitar sharing one range, its sharpest case.

## Cost

The studio's budget is about 30 s for a whole analysis; past that, the work is chosen by the accuracy it buys per millisecond. Python times on New Slang's capture (3:54), one core, as a heuristic for the Kotlin:

| Step | ms | What it buys |
|---|---|---|
| Beats, NNLS chroma and bass, MFCC (`songsim.analyze`) | 5400 | Everything after it; NNLS is most of it |
| Music check, periodicity over the whole recording | 480 | Stops early: the first 20 s take 33 ms and settle any recording with music |
| Music check, band level range | 140 | The cue for dense mixes periodicity misses |
| Start, band levels and the walk over the lead | 150 | The lead cut |
| Laplacian embedding (k-means letters) | 46 | Pairs 0.60, names 0.33; alignment letters replace it |
| Structural novelty | 21 | Half the bound curve |
| Foote novelty | 5 | The other half |
| Alignment letters | 7 | Names 0.45 |
| Music end, from the profile's band levels and periodic ticks | under 5 | The trailing ghost section |
| Spleeter vocal model (ONNX, one thread) | 3800 | Names 0.43 → 0.53 (full set), bounds F 3 s +0.014, a sung line clear of the guitar (note F 0.52 → 0.70 at 0 dB) |
| Spleeter drum model | about 6000 | Snare F 0.52 → 0.67 under guitar, false snare hits 2.0 → 0.3 a second |
| Beat This, small model, one thread (four) | 8200 (2700) | Beats and downbeats off the backbeat (Bruises) |
| HTDemucs, one thread (four) | 221000 (75000) | Nothing the Spleeter vocal model does not give; past the budget |

Section work is cheap next to the front end: the bounds and letters of this round cost under 100 ms. Each new step records its time and its gain here, so later rounds can choose among them.

## For Music Studio

In order of payoff for effort:

1. Tempo: Hann window and log flux; range 40–240 with interior peaks only; bars 1, 2, 4, 8 weighted equally; prior spread 0.75 octave; temperature about 0.024. Comp exact 0.53 → 0.82.
2. Key: drop harmonic thinning; a long frame (16384, Hann) reaching down to 55 Hz for the clip chroma; Albrecht–Shanahan profiles; temperature about 0.1. Comp exact 0.40 → 0.63.
3. Key from notation chords when the music has them, as a strong prior (0.96 alone).
4. Clips combine: sum log certainty per key across a music's listen clips (one clip 0.68 → three 0.82).
5. Key through recognized chords (per-second triad match on NNLS chroma), 0.63 → 0.68 and fifth errors 15% → 6%. NNLS is the heaviest piece; the triad match also works on plain chroma, untested.
6. Tempo and meter together: duple and triple combs as (bpm, meter) candidates; the onset cue at 3 against 4 beats confirms once tempo is set.
7. The downbeat marker: one marked downbeat fixes beat phase (F 0.71 → 0.80) and with a second marker pins tempo, which makes meter near-certain. Automatic downbeat suggestion by chord change, read in beat-centered windows (0.86 on true beats).
8. Sections: beat-synchronous chroma + MFCC, Foote (32 beats) + structural novelty, snapped to the measure grid, lettered by Laplacian embedding.

9. Chords: NNLS chroma averaged per beat, triad and 7th templates mapped to major/minor, bass term, key prior, an HMM whose changes are cheap on bar lines; repeats of a section pooled bar for bar on the measure grid, after merging split sections, aligned by whole bars only (±2), and only sections of matching length; HMM temperature 0.05, stay 0.5, so pushed 2-beat chords survive (one take 0.87 on singer-songwriter; three pooled repeats 0.97; on assembled songs 0.67 → 0.77 with confirmed boundaries).
10. Melody: for a lone line, YIN at threshold 0.25 with notes snapped to Hann-flux onsets (note F 0.80); under accompaniment, salience of 6 harmonics at decay 0.6 tracked by Viterbi, voicing by salience against its median (pitch 0.86 at +5 dB).
11. Drums: fixed-template NMF (a template per class learned from isolated hits), activations peak-picked, folded onto a 16-step bar and voted across bars into the groove.

V1 (2026-12-07):

12. Tempo: a (bpm, meter) candidate whose beat lag does not itself repeat (onset autocorrelation ≤ 0) scores nothing. Bruises 139 in 3 → 185 or 93 in 4; no cost on GuitarSet.
13. Ghost sections: the analysis ends at the music's end, found as the start is, run backward; runs of one edge name (Intro, Outro) join into one section.
14. The voice: Spleeter's vocal model (ONNX, 3.8 s a song) gives each frame's vocal share. An unsung middle section is an Instrumental and stays out of the verse and chorus (names 0.43 → 0.53 on SALAMI); steps in the voice join the bound curve at 0.5 over 8 beats (F 3 s +0.014, New Slang 0.50 → 0.67); the melody is read from the stem (note F 0.52 → 0.70 at equal level, the guitar and bass no longer stolen).
15. Drums: the snare read from Spleeter's drum stem (F 0.52 → 0.67 under guitar) at about 6 s more; open.
16. Beats and downbeats from Beat This (2.7–8 s a song), against the backbeat lock the lab's tracker falls into on Bruises; open, as the section code first wants kernels in bars.

App model candidates (2026-12-08), light enough for the browser, each to be tried in the lab:

- Basic Pitch's pitch posteriorgram in place of NNLS chroma for chord scoring; its notes lose to the lab's tracker (0.54 vs 0.70 on the vocal stem).
- PESTO, a tiny pitch tracker, for the sung line on the vocal stem.
- Beat This (small) for beats and downbeats (see 16).
- Essentia.js tempo and key models, as a check against the lab's own.

Open:

- At the Bottom is confirmed C major, no capo, and the captured clip confirms the cure (C 0.88; see A Captured Clip).
- Applying to Music (2026-12-05) replaces the music's sections and arrangement. Clips that cover a song in pieces would want append and insert as well; the navigator means to support both.
- A chord pushed onto the last beat of a bar is moved onto the downbeat when applied, which reads like a lead sheet. Writing it as heard keeps the feel; both stay on the table, perhaps as a choice offered to the user.
- Meter is tested only on spliced 3/4; real waltzes (Ballroom audio refuses direct download) would confirm it.
- Section boundaries depend on whole-song beat tracking, which the studio's short listen clips do not reach; sections want a full take.
