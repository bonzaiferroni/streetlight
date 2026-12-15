# Synth Lab

Sounding models for the studio's instruments, tuned here by ear before they are written in Kotlin.

Serve the repository root as [`webLab`](../README.md) says, and open `tools/webLab/synth/` under its address.

| File | Holds |
|---|---|
| `synth.js` | The models, and the instruments made from them. It uses nothing of the browser, so it can be carried to Kotlin |
| `phrases.js` | The phrases an instrument is tried on |
| `page.js`, `page.css` | The page: settings, phrases and keyboard |

A model renders one note to samples that ring on past the note's length, and the player fades them when the note is let go. A note is rendered once for its instrument, pitch, strike and settings.

An instrument is a model with settings. A new instrument of a kind already modeled is an entry in `INSTRUMENTS` alone.

Settings turned on the page are kept in the browser. "Copy all" gives them as JSON, to become the defaults in `INSTRUMENTS`.
