# Speech Trial Notes

## 2026-12-23: Whisper turbo against Parakeet TDT v2

99 utterances, 393 seconds of audio, all kept by the ear on the first day of voice mode, at a desk with a fan running and no guitar. No transcript is labeled: each difference was judged against what the navigator went on to say and correct.

| | Whisper large-v3-turbo | Parakeet TDT 0.6B v2 |
|---|---|---|
| Time, all 99, on the RTX 3060 | 30.7 s | 9.7 s |
| "Leadline", 3 times | 3 heard | 0: "Ledby", "Neadline", "lead line" |
| "over", alone, 5 times | 5 heard | 0: "Oh.", "Okay.", "Oh, first." |
| "matey", 5 times | 5 heard | 0: each "maybe" |
| "greenlight" | "Greenlight." | "Green light.", once "Three light" |
| Plain sentences | Matched Parakeet word for word, fillers dropped | The same, with "um" and "uh" kept |
| Quiet audio, 20 or so | "Thank you." each time, now dropped by the ear's loudness gate | Mostly empty, some junk ("I think it's your dance.") |

Whisper's edge is its prompt: "Ahoy, Leadline, matey. Aye, greenlight. Over." steers it to our words, and the voice mode hinges on the wake word and "over". Parakeet takes no prompt, and misses every one of them. On ordinary speech the two are level, and Parakeet is three times faster, though both are far faster than speech.

**Verdict:** stay on Whisper. Parakeet would need its own way to the ship's words, such as matching sounds rather than spellings ("lead line", "Ledby"), and "over" heard as "Oh." would still end turns badly.

## Open

- The guitar. A trial with the navigator playing would test both models on the noise that matters.
- Hand labels. A dozen corrected transcripts would turn the judgments above into a word error rate.
