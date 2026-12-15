# Package streetlight.model.music.sound

## Introduction

The instruments that sound notes, and the models that render their notes as samples, as pure functions independent of audio playback.

## Instruments

A `SynthInstrument` is a `NoteSound` with settings. An instrument of a kind already modeled is a new entry alone.

## Sounds

A `NoteSound` holds the settings of one way of sounding. A `RingingSound` is struck and rings on its own, so it is rendered without knowing its note's length, and its player fades it over `releaseSeconds` when the note ends. A rendered note can then be kept for every note of its instrument, pitch and strike. `ToneSound` holds for its note's length, and is left to its player to sound.

A new sound joins the sealed interface with a `renderFoo` in its own file. The settings are tuned by ear in [`tools/webLab/synth`](../../../../../../../../tools/webLab/synth/README.md), whose `synth.js` renders the same samples. A change to a model is made in both.
