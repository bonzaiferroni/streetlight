# Interface Guidelines Quest

A moon quest: Leadline sails it alone and drafts the content of the Interface Guidelines, and the navigator reads it afterward. Called for by the navigator on 2026-12-26, and named on 2026-12-27.

The guidelines are for Streetlight and koala what the Human Interface Guidelines are for Apple: an overview for people, a rich source of examples for agents who build UI, and a place to work through the questions we already face.

## Where They Live

`SiteDoc.Guidelines` is the top of their tree. Each guideline is a doc under it, with its text in `streetlight.server.docs`, so the guidelines can grow without growing the bundle.

## The Pattern

**Page Intro** comes first, written with the navigator. The quest waits for it, and follows its shape: what it covers, how a section reads, and how a screenshot is taken and shown.

Each thing described is a section of four parts: its title, a screenshot, a description and a code example.

The screenshots are taken by `tools/docShots/shoot.mjs`, from the list in `shots.mjs`.

## On the Quest

- Describe what the site does today, checked against the code. Where the site does the same thing in two ways, list both and bring the choice to the navigator as a question.
- Show a screenshot of each thing described.
- Mark each doc as a draft until the navigator has read it.

## Topics

To be chosen with the navigator once Page Intro is settled.
