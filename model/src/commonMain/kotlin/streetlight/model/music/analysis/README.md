# Package streetlight.model.music.analysis

## Introduction

Reads musical properties from features of a recording, such as its chroma, as pure functions independent of audio capture.

## Guesses

An analysis returns every candidate it weighs, most certain first, each with a `certainty` from 0 to 1, the certainties of one analysis summing to 1. Candidates are kept whole rather than cut to the best, so guesses from several clips, or a prior from the user, combine by candidate.

An analysis long enough to keep a viewer waiting reports each step as it ends, with what it has found so far, so the viewer sees the findings arrive. `listenAnalysisOutcomeOf` reports a `ListenProgress` for each `ListenStep` it takes.

## The Music's Start

A recording is first checked for music, and `listenAnalysisOutcomeOf` gives `ListenProblem.noMusic` where it hears none, before any other step. The rest of the analysis reads from where the music starts, a lead of silence or room noise left out, and its beats are timed from the start of the recording, so playback needs no offset.

## Sections

A section's bounds are kept wherever the music changes, and sections are grouped by aligning one against another, two sharing a group only when each covers most of the other. Neighbors of one group are one section. Each section's role comes from its place in the song and its group, and a role heard more than once is numbered from 1, as `Verse 2`; an intro and an outro never are.

## Listened Notes

`listenedNotesOf` reads the notes of a single voice or instrument recorded against a click, in ticks on the grid the user snaps to, splitting a note at an onset as well as where its pitch strays. It is a separate pipeline from `heardNotesOf`, free to take on new ideas without disturbing stored analyses, and the two are meant to merge: the listen pipeline is to move to ticks and onsets and to `ListenedNote`, and `HeardNote` to retire.

