# Band Lab Notes

Record of the first session (2026-12-05). Nothing here is in Kotlin yet.

## The Shape

- The drummer (or a click, with no drummer) plays two bars at the UI's tempo and meter. The performer comes in on bar 3. The others join on bar 5 once two bars have been heard: key, chords and the sung line need that long.
- Everything is causal. Each beat is committed `LATENCY` (40 ms, mic in plus speaker out) before it sounds, from frames whose windows have closed by then. Notes for beat k are decided before beat k.
- The test performer is open loop: it does not hear the band. That is the pessimistic case; a real performer also follows the band.
- Test songs (`songs.py`): steady strumming, a voice alone 5% slower than the UI says, voice and guitar ramping 88→102, a waltz, a key lift of a step, rubato with a ritardando, and a dead stop. Melodies repeat by verse. The real capture, At the Bottom (106 bpm), is scored for beats against the studio's batch beat grid.

## Beats

Mean error of the band's beats against the performer's, from the band's joining:

| Follower | Strum | Voice alone | Voice + guitar, drifting | Rubato | Capture | All |
|---|---|---|---|---|---|---|
| Open loop at the UI tempo | 8 | 176 | 184 | 97 | — | 80 |
| PLL: nudge phase and period by the offset of the onset nearest each beat | 11 | 50 | 30 | 64 | 63 | 28 |
| **DP: the shipped beat grid's dynamic program run forward, the last 6 beats of its path fitted with a line** | 10 | 25 | 14 | 64 | 26 | 22 |

- The DP follower integrates many beats, so one busy strum or a syncopated sung note does not pull it. On the capture it holds 101–109 bpm, and 92% of its beats land within 60 ms of the studio's grid; the PLL slid to half tempo there.
- The PLL's capture range is narrow: with a tight window it loses lock past ~150 ms of error. Widening it with peak picking helped, and raising its gains only while errors lean one way helped the voice, but the DP beat it everywhere except rubato.
- Rubato stays hard (64 ms). The band follows a beat late by nature; a performer who hears the band would close much of this gap.
- Ruled out: pitch changes of the sung line as extra onsets (worse at every weight); refitting a grid by search over period and phase each beat (locked to the off-beat on drift).

## Chords and Key

| Committed before the beat | Strummed songs | Voice alone |
|---|---|---|
| Hold the last heard chord | 0.75 | 0.27 |
| **Loop: what came 1, 2, 4 or 8 bars ago, once the last two bars repeat it** | 0.86–0.93 | — |

- Heard chords, after the beat, are 0.98–1.00 on strummed songs once chroma comes from spectral peaks at their interpolated frequency. Plain bin chroma smeared the bass between the wide low bins and read Em as G.
- Hearing the chord over the bar so far, rather than the beat alone, helped the waltz and rubato.
- The key prior must be light (0.08) and the key's memory short (24 beats), or a lifted key keeps its chords in the old key.
- On the capture the band agrees with the studio's batch chords on 72% of beats.
- A voice alone does not pin a chart: my melodies lean on passing tones, and the chart the band hears is one of several that fit. A voice-only take wants the band to harmonize the line (choose the chords) and is better judged by clash with the line than by the chart.

## Members

Share of sounding time on the true chord's tones (bass, keys) or consonant with the true line (harmony):

| Take | Bass | Keys | Harmony | Harmonized notes | Harmony lag |
|---|---|---|---|---|---|
| Strum | 0.93 | 0.92 | (oohs) 0.95 | — | — |
| Voice + guitar, drifting | 0.97 | 0.92 | 0.78 | 0.94 | 132 ms |
| Key lift | 0.83 | 0.79 | 0.88 | 0.95 | 146 ms |
| Waltz | 0.83 | 0.85 | 0.87 | 0.79 | 156 ms |

- **Drums**: lead-in, groove by meter, a crash at each 8-bar phrase and a fill before it, louder as the performer is louder.
- **Bass**: root on the bar and on each change, the fifth on 3, eighth pushes; `walk` approaches the next bar's root, which only the loop prediction knows.
- **Keys**: `comp` (the chord on 1, stabs on the off-beats) or `pad`, voiced with the least motion between chords, under the singer's range.
- **Harmony**: `shadow` takes the nearest chord tone above the melody, or a diatonic third when the melody is off the chord, and drops an octave above E5. `third` is the plain diatonic third. `held` joins only notes held a quarter second, so the lag reads as an entrance rather than a flam. `ooh` holds two chord tones while the performer sings, which has no lag. With no voice in the take, harmony sings oohs.
- **Rests**: when the performer goes still past their longest gap of the last eight bars (by half a beat when playing, a beat when singing), the band lays out, and it rejoins on the next downbeat once they are heard. A false rest then costs a short break, where a false end cost the rest of the song. The band stops 1–1.7 s after a final strum.

## The Sung Line

- Predominant pitch (the listen lab's salience) is right on 91% of frames for a voice alone. Its octave fails in a mix, but its pitch class holds 80–94%, so harmony works from pitch class and places its note near the singer's register.
- An octave check fixes the strong second harmonic of a voice: the octave below wins when its odd harmonics are present.
- Notes are confirmed after 3 frames (35 ms) of one pitch class, held through vibrato within 0.8 semitones, and through salience down to half the starting threshold.
- Precision in a mix is the weak spot: the guitar's top note is taken for the voice 10–50% of the time. The performer's word ("I sing", "I play", or both) sets the threshold; a learned voice range or timbre would do more.
- Harmony lags its note by ~140 ms: the pitch window, the confirmation, the singer's scoop and the output latency.
- Ruled out for now: foreseeing the next sung note from the line's last pass, by grid place or by its last few pitch classes. It predicted under a fifth of the notes on time; the sung line in a mix is too noisy to match against. Worth a second try on a voice alone, once the notes are cleaner.

## For the Interface

- Setup: tempo (with tap tempo), meter, the band members, and the performer's word on what they bring (voice, instrument, both). Key is heard, not asked.
- A count-in that is the drummer's two bars, or a click when no drummer is chosen. Show the bar count and "band joins in 2 bars".
- Live view: a beat light, the current and next chord as the band believes them, the key, and a quiet sign of how sure the band is.
- Per member: a mute, a level, and a style (keys comp or pad, harmony shadow, held or ooh, bass root, root-fifth or walk).
- Endings: the band lays out when the performer stops. An explicit "last time" or "end" gesture (a button or a foot tap) would let the band land the final chord with them instead of after.
- Recording the take with the band, and saving it as a listen clip for the studio.

## Questions

1. **Echo**: the band will be heard by the mic. Subtracting its own known output (it knows every note it plays) is the natural route; worth staging before the interface, since every follower here assumes a clean input.
2. **Voice alone**: should the band harmonize a bare voice with its own choice of chords (I, IV, V, vi over the melody), keeping that choice stable by loop? Recommendation: yes, judged by clash with the line.
3. **Where it runs**: the followers need a few hundred milliseconds of compute per beat at most. Kotlin in an AudioWorklet-fed worker should carry it; the DP's forward pass is the heaviest part.
