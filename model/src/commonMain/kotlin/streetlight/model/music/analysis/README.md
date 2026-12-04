# Package streetlight.model.music.analysis

## Introduction

Reads musical properties from features of a recording, such as its chroma, as pure functions independent of audio capture.

## Guesses

An analysis returns every candidate it weighs, most certain first, each with a `certainty` from 0 to 1, the certainties of one analysis summing to 1. Candidates are kept whole rather than cut to the best, so guesses from several clips, or a prior from the user, combine by candidate.
