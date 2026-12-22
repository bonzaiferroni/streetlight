# README Documents

A `README.md` in a folder documents the folder's direct contents, for agents and people alike. GitHub shows it beside the code. A folder has one when there is something to specify, and not as a formality: a folder without one has nothing recorded.

## Reading

Before working in a folder, read its `README.md` and each one above it up to the module root. A rule that holds across a module lives high in that chain, and a rule for one folder lives in that folder.

Then follow the entries of each `## Dependencies` section that the work touches, and read the documents they lead to.

## Documentation Content

A document provides an outline for working with the code in its folder. The code is the primary documentation, and a document carries the specification and rationale the code does not make plain.

Specification the code states plainly, such as which icon a part shows or the color of its background, is left to the code. A document records only the specification the code leaves unsaid: a rule other code must follow, a constraint behind a shape, or an intent a later change could lose.

Include:

- Naming patterns for files and types
- Where a thing belongs when there are two options
- The shape of a typical member
- A rule
- Behavior the compiler does not enforce
- Rationale, when knowing the intent helps a reader build around it

Exclude:

- Type signatures and property lists
- The behavior of a single declaration whose name and code make its intent clear
- History, deprecations, or planned changes
- Exceptions to the convention
- Justification attached to a specification that stands on its own
- Defects, inconsistencies, and unfinished work, except under Known Issues

### Rationale

Some exposition of our rationale is desirable and useful, such as the intent behind a set of roles that many pages will be built around. A justification after virtually every specification is excessive. The documents still need to be a tight ship, and most rules need no defense.

## Documentation Editing

A document is written by a human and an agent together, whether it is a README or a page of the site. Each brings a strength. An agent follows the drift no matter how it is said, and can lapse into wording that a reader finds unfamiliar. A human has a direct line on how another human will take it, and provides that analysis.

The work goes in rerolls:

1. **Draft.** The agent writes the whole section from decisions already made, close enough to the mark that the human has something real to respond to.
2. **Read.** The human reads it where its readers will, such as on the site. The agent does not reprint it in the chat, beyond a part that carries a question.
3. **Flag.** The human flags each part that needs another pass, with a basic reason, the standard it misses, or the wording they want.
4. **Reroll.** The agent rewrites the flagged parts, and carries each ruling to every other part it affects, so the section reads as if it had been written that way from the start. It says which changes were not asked for.
5. **Repeat** until both are proud of it. Other work waits until then.

In [`bonvoya`](../tools/bonvoya/README.md), the loop runs in the porthole as a roll: the human flags by selecting, and sends the flags with their reasons.

A statement is checked against the code as it is written. When the text promises something we do not do yet, we either change the text or adapt our behavior, and the work is recorded as a bounty.

A ruling that applies beyond its section is recorded in `docs/english-style.md`.

### Wording From Chat

Documentation content will sometimes originate from a chat session between a human and agent. When it fits, wording and phrases can be lifted from the chat directly, and the human's own wording is preferred over a paraphrase. Apply editing only as needed to fit the documentation style guidelines.

Part of the intent is to give the documentation some personality, while not sacrificing clarity. Humans often have a way of presenting ideas that resonates with other humans, and the documents are better when we combine our voices.

## Style

| Rule                   | Detail                                                                                                      |
|------------------------|-------------------------------------------------------------------------------------------------------------|
| Direct language        | Say the thing plainly. Metaphors, analogies, and figures of speech are used when they earn their keep       |
| Plain headings         | Name the topic: "Reading Documents", not "Reading them"                                                     |
| Brevity                | Say what is required and stop                                                                               |
| Single-line paragraphs | No hard wrapping within a paragraph                                                                         |
| Tables                 | Use them where each row relates its cells to one another                                                    |
| Bullet lists           | Use them for items that share no per-row relationship                                                       |
| Code blocks            | Use them where a shape is clearer shown than described                                                      |
| Placeholder names      | `Foo` stands for any type or val name, as in `FooCss`                                                       |
| Structure first        | Reach for the heading, table, list, or code block that fits the content. Prose carries what none of them can |
| No "what" openers      | A line never opens with "What". Name the thing directly                                                    |

Recording a convention does not mean writing at length. A convention that fits in a table row is a table row.

A document that runs past a page or two has started describing types.

## Sections

A document opens with these sections, in this order.

| Section | Holds |
|---|---|
| `## Introduction` | A brief description of the folder's domain |
| `## Dependencies` | The packages or modules it depends on, each with the part it provides |
| `## Naming` | The naming patterns of its files and types, where it has them |

The specification follows, under headings that name its topics. The document closes with these sections, where present, in this order.

| Section | Holds |
|---|---|
| `## Antipatterns` | Shapes to avoid, each under its own heading with an example and a short summary of the better path |
| `## Workflows` | Step lists for recurring tasks in the folder |
| `## Tests Wanted` | Tests worth writing once the code they cover is stable, as described in `docs/testing.md` |
| `## Known Issues` | Defects recorded as described below |

## Package Documents

A document in a package's folder is titled `# Package <name>`, and one at a module's root `# Module <name>`, so Dokka reads it as the description of that package or module. A tool's document is titled `# Module tools.<folder>`.

A package spread over several source sets has one document, in its `commonMain` folder where it has one, since Dokka may let one document of a package shadow another rather than merge them. Code outside `commonMain` reads that document too.

## Known Issues

A document may carry a `## Known Issues` heading at its end. An entry there names something wrong in the folder and what a reader should do when they meet it.

This heading is the one place a document describes something other than the current convention, and the one place it carries something expected to change.

A document with no such heading has no known issues recorded. It does not follow that the folder has none.
