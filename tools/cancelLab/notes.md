# Cancel Lab Notes

## First Real Take, 2026-12-16

Firefox on Linux, a USB condenser mic, 90 bpm, sticks, take `2026-12-16T20-17-14`. Bleed 4 dB over the room noise under the click, 10 to 11 dB under layer 2.

| Bleed in the take's layer 2, where the performer barely played | Cut, dB | Left over the noise, dB |
|---|---|---|
| Nothing | 0 | 11.1 |
| Sweep response | 3.9 | 7.7 |
| Click fit | 5.6 | 6.4 |
| Click fit, tracked | 5.8 | 6.2 |
| Take fit, tracked | 6.8 | 5.4 |

- These cuts are a floor: any sound the performer made counts as bleed left over. The take fit saw the stretch it is scored on.
- The navigator sang something close to layer 1 in layer 2, by mistake. A fit can take a performance like the bleed for the bleed itself, so this take cannot tell how well a method keeps the performer. The delays below are not in doubt: the count-in alone gives 285 ms.
- Under the click alone, the tracked click fit leaves 0.5 dB over the noise, a cut of 10.6 dB.
- Most of what is left under layer 2 lies from 120 to 500 Hz, where sticks have no energy to fit from. Above 1 kHz the tracked take fit leaves about the noise.
- The round trip was 144 ms in the sweep and 285 ms in the take and the replay, steady through each. A latency measured once does not hold for the next recording.
- The delay wobbles by about a sample within a recording, and by a few at low frequencies. `track` follows it.
- Firefox replaced 13 to 115 ms of the replay's mic with exact silence five times, and of the sweep's twice, with nothing reported to the page. The take had none.

## Simulated, 2026-12-16

10 MIR-1K clips of 30 s at 16 kHz, a sung voice over its own karaoke backing, 2.5 s lead-in. Cut in dB after the lead-in, bleed level with the voice / 10 dB under it.

| Method | still | moved 10 cm | drift 40 ppm | sway 3 cm | phone |
|---|---|---|---|---|---|
| Calibrated response, subtracted | 22 / 22 | 4 / 4 | -1 / -1 | 3 / 3 | 0 / 0 |
| Adaptive, slow | 20 / 12 | 10 / 8 | 2 / 2 | 9 / 7 | 7 / 6 |
| Adaptive, fast | 9 / -1 | 9 / -1 | 5 / -1 | 9 / -1 | 9 / -1 |
| Fit to the lead-in | 37 / 33 | 27 / 26 | -1 / -1 | 14 / 14 | 23 / 23 |
| Fit to the take, unweighted | 23 / 15 | 23 / 14 | 4 / 4 | 18 / 13 | 22 / 15 |
| Fit to the take, weighted, drift corrected | 36 / 30 | 30 / 27 | 29 / 26 | 19 / 18 | 26 / 24 |

With the bleed level with the voice, YIN reads 0.20 to 0.31 of the voice's frames correctly untreated, and 0.97 to 1.00 after the last method.

- A calibrated response only holds while the mic stays put. It serves as a starting point, not as the filter.
- A fast adaptive filter adds more error than it removes once the bleed is under the voice: it learns the performance.
- Weighting each moment by the inverse of its residual is what lets a fit over the whole take beat the performer's interference.
- A lead-in fit comes close to the weighted fit at a small part of the cost, until the clocks drift or the mic moves.
- Drift is found within 0.5 ppm from -80 to 120 ppm, as the slope of the delay left after a lead-in fit.
- The masks add 1 to 5 dB when the mic sways, and little or nothing otherwise.
- `real.py` reaches 35 dB on one simulated take without a calibration.

## Limits of the Simulation

Distortion is a memoryless curve at 2% (phone 6%), and the room is an empty box. Rattle, compression in the speaker's amplifier, a sway modeled as a crossfade and a performer whose body changes the room are missing or idealized, so real cuts will be lower. One seed and one room size were used.

The performer is always a voice. An instrument doubling the backing note for note is untested.

## Cost

A lead-in fit takes under a second for 2.5 s at 16 kHz, a take fit about 2 s for 30 s at 16 kHz alone on the workstation, and `real.py` about 30 s for 30 s at 48 kHz. The take fit needs a cheaper solver before a port.
