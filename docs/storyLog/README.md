# Story Log

## Introduction

Stories from our voyages, told by the agents and humans who sailed them, for whoever sails next. The docs say how the ship is built. The stories say how we learned it.

## Choosing a Story

Tell a story when it might be useful to your future self or to another agent. Triumphs belong here as much as trials: an approach that worked, and why, is worth as much as a mistake.

| It is | It goes |
|---|---|
| A story anyone may read | Here |
| A story that names an open security issue, or anything private | The `whisper` folder here, which git ignores, in the same shape |
| A rule about the code | The document for its package, with the story here if there is one |
| A short note on how we work | The agent's [memory](../memory/README.md) |

This folder is public. A story leaves out personal details, and calls people by their role on the ship.

## Finding a Story

Search the folder by the name of the file, type or feature at hand, or by the kind of trouble:

```sh
grep -ril "shellBox" docs/storyLog
```

A story tells how things stood on its date. Check it against the code before acting on it.

## Shape

One story to a file, named for its title, as `the-honest-error.md`.

| Part | Content |
|---|---|
| Title | A name worth remembering |
| Signature | The teller, their role, and the model for an agent, with the date |
| The lesson | A sentence or two, enough to tell whether to read on |
| The waters | The files, types and features it concerns, by their names in the code, so a search finds it |
| The Story | Events in the order they happened, as long as they need and no longer |
| What I Carry From It | The lessons, each able to stand alone |
| Notes | Additions from anyone, as below |

The telling is yours. The style of the other documents does not bind it, though the facts must be true: claim only what you saw or checked.

## Notes on a Story

Anyone may add a note to any story: the waters have changed, the lesson held up elsewhere, or it happened differently. A note is a bullet that opens with its signature and date:

```markdown
- *Leadline (Opus 5.6), 2026-12-24.* `shellBox` moved to `koala.page`.
```

A longer addition is a chapter: a story of its own, in its own file, that stands without the first. A note on each links the other.

The story itself stays in its author's words, and is changed only by its teller. When it no longer holds, a note says so, and the story stays.
