# Agents

Read this first, then `docs/readme-documents.md`.

## Documentation

A `README.md` in a folder documents the folder's direct contents, and a module's `README.md` at its root documents the module. A README specifies where things go. The code says what they are.

A tool in `tools/` is documented by the `README.md` in its folder, such as [`tools.svg.icons`](../tools/svg/icons/README.md). A record of work, such as `tools/svg/icons/notes.md`, may live beside it.

`docs/readme-documents.md` states what a README contains, how it is written, and the style it follows. This document states when to read one and when to amend one.

A README brings a reader up to speed on the package as it stands: the specification to follow, and the intent to build around. It assumes the reader knows Kotlin, including source sets.

| Content | When it belongs |
|---|---|
| Specification | Always |
| Example | When it makes a specification clearer |
| Explanation | Only when specification and example are not enough, or when the user asks for it to be recorded |
| Rationale | When knowing the intent helps a reader build around it, not after every specification |

A negative specification is valuable when it is not redundant and not more clearly stated as a positive specification.

A README says how to do a thing, not what each thing is. It does not catalog the package: no entry per component, view, column or endpoint, and no account of how a particular part of the UI looks or is built. A specific part is named only as an example, and only where the example makes a specification clearer than the rule alone. A new component, column or screen that follows the existing specifications needs no amendment.

A specific structure is described only when no general specification can carry it, such as a finely engineered layout whose intent must survive later changes. It is introduced with a line stating why it is included, so a later sweep keeps it.

## API Reference

Dokka generates the API reference from the signatures of `kampfire`, `koala`, `model`, `web` and `server`, and `.github/workflows/kdoc.yml` publishes it to GitHub Pages on every push to `main`. `./gradlew :dokkaGenerate` writes it to `docs/kdoc` locally, which is ignored by git and served for preview with a static server. A module is added to the reference by applying the `dokka` plugin in its build and listing it under `dokka(...)` in the root build.

A module's build includes its READMEs in the reference with `includes.from(...)`, so each is the description on its package or module page. A new README in a documented module is picked up by the include pattern.

## KDoc

Public functions and types carry a KDoc comment. It follows the Kotlin coding conventions and aims for clarity: enough that a reader understands the declaration, and nothing the signature already says.

A class member follows the same rule. A declaration whose name already says everything carries no KDoc:

- Modifier values and `Class` vals
- `FooCss` stylesheet vals
- Table columns
- Endpoint objects in `Api`
- DTO properties
- `Screen` entries
- Overrides, which inherit the documentation of what they override
- Functions whose name and parameters say everything, such as `trackSkippedUrl(url, state, note)`
- `external` declarations, which mirror the API of their library

| Part | Rule |
|---|---|
| Summary | The first sentence, naming the declaration's effect or subject. It is often the whole comment |
| Opening | A type or value opens with a noun phrase whose head names what it is, as in "The outcome of a parse attempt". It never opens with a wh-clause such as "How…" or "What…", which leaves the subject unnamed. A Boolean opens with "Whether" |
| Detail | Only what a caller needs and the signature does not give |
| Excluded | Implementation detail, storage concerns, and the reason behind a choice. Anything a reader should know beyond the declaration's purpose belongs in the README |
| Parameters | Linked in the prose, as `[attribute]`. `@param` and `@return` only for a description too long to fit the prose |
| Links | `[Name]` for any declaration the comment mentions |

```kotlin
/**
 * Renders a row of buttons, one per value of the root setting [attribute].
 *
 * Each button applies its value to the root element and to `localStorage`, and
 * [content] builds what it shows. [rootSwitchCss] marks the selected button.
 */
```

## Reading Documents

Read the README of a folder, and each one above it up to the module root, before adding a file to the folder, before changing a convention its files follow, and before reporting on code inside it. Follow the entries of each `## Dependencies` section that the work touches.

Code outside `commonMain` also reads its package's README in `commonMain`, which covers the package in every source set. It is found by the package's path, as `find . -path '*/streetlight/web/view/README.md' -not -path '*/build/*'`.

A convention that looks arbitrary in a single file is usually specified there. Reading the document first is what separates a finding from a misreading.

## Amending Documents

Documentation upkeep is part of the work, not a pass that follows it. A README is written or amended on any of the following. Each is sufficient on its own.

| Trigger | Action |
|---|---|
| A convention is decided | Record it before the code is written |
| Code changes a convention other files follow | Amend in the same pass as the code |
| A convention is described in conversation | Record it in the same turn |

The third is the one most often missed. A convention described is a convention decided. An explanation of how a package works is the information the document exists to hold, and it is recorded on first hearing — not once the code catches up, and not once the point is raised a second time.

The wording of the conversation is often what the document wants, as described under Documentation Editing in `docs/readme-documents.md`.

An explanation often covers several packages at once. Each package named gets its own amendment, in its own document.

Specification the code states plainly needs no amendment; `docs/readme-documents.md` states what a document records.

Accuracy outranks completeness. A document describes the code as it stands, and an inaccurate one is worse than a missing one, because it will be believed.

These are live documents. Drift noticed is drift to correct, in the turn it is noticed, whether or not the current task put it there. Reporting that a document has fallen behind and leaving it that way is not a finding, it is a second reader misled. Correct the drift and say what changed.

## Reporting Issues

Report defects, inconsistencies, and unfinished edges in conversation. They do not belong in a README.

An issue is written down only once it is decided that it should be, and then it goes under the `## Known Issues` heading of the document for the package that holds it. The entry is removed in the same pass as the fix.

## Story Log

[`docs/storyLog`](storyLog/README.md) holds stories from our voyages, a memory shared by every agent and human aboard. They carry the experience behind the work, which the other documents leave out.

- **Search it** before work on a part of the ship that is new to you, before a Moon Stash, and when a problem resists: `grep -ril "shellBox" docs/storyLog`.
- **Add to it** when a triumph or a trial might be useful to your future self or to another agent. Sign it.
- **Note it** when a story you read no longer matches the code, or its lesson held up again.

## Memory

[`docs/memory`](memory/README.md) holds a folder of notes for each agent of the crew, named for the agent. It is a copy of what the agent remembers about Streetlight, which git carries to every machine.

- **Start from it** at your first session on a machine, as its README describes. A new recruit starts a folder of their own.
- **Place each memory by intent.** Nothing is saved there automatically. Copy a memory once you have read it as the public would: about Streetlight, with no secrets, open security issues or personal details.
- **Write only in your own folder.** The others are open to read.

## Code Style

Each language has its own style document, stating how code in it is written across the project. Read the relevant one before editing code in that language, and record a style rule there when one is described.

| Language | Document |
|---|---|
| Kotlin | `docs/kotlin-style.md` |
| CSS, including the stylesheets in `*Css.kt` files | `docs/css-style.md` |
| English, on the site and in the documentation | `docs/english-style.md` |

## Retrovision

As we make progress, we will sometimes need to rethink earlier decisions. Whenever we revise code that was written with a simpler or different intent, we must be sure not to carry forward any baggage of the earlier intent, or decisions that no longer apply. It's tempting to carry forward a pattern just because it has many examples, but each pattern must continue to earn its place on merit. As we make progress, we gain a better understanding of the problem. The code should be revised as if we had that understanding all along and the new intent was the plan from the beginning. Revision is an opportunity for simplification.   

## Testing

`docs/testing.md` states how tests are written here: the kinds of test and when each is worth its cost, the plain voice test names use, and the discipline for assertions, utilities, and fakes. Read it before writing or changing a test.

The fixtures belonging to a test package are documented in that package's own document, not in `docs/testing.md`.

A bounty swept with the navigator carries no tests in its cargo, unless a test serves a compelling and immediate purpose. Tests are rigged on a moon voyage, without the navigator waiting on them; see Moon Tests.

## Dependencies

Every dependency is declared in `gradle/libs.versions.toml` and referenced from the build file through `libs`. A coordinate written as a string in a `build.gradle.kts` is not an accepted declaration, and is moved to the catalog when found.

A catalog entry puts its version in `[versions]` and reaches it with `version.ref`. Artifacts released together share one version entry, so that a bump moves the set rather than half of it.

The catalog holds older entries that do not follow this. Do not undertake a cleanup of the whole file. Bring the entries you add or touch up to the rule, and leave the rest where they lie.

Confirm a version before raising it. An unverified bump is reported, not made.

## Bounty Mode

The navigator may open a session or a request as *bounty mode*, which follows a strict workflow. The navigator makes a request, the agent does the analysis needed and composes a list of jobs, and the agent's next reply is that list.

> Navigator: Bounty: Add a Foo to all Bar functions within foobar.model that want it
>
> Agent:
> Bounty:
> - [Module, backticks]
>   - [File, bold]:
>     - [Change 1]
>     - [Change 2]
> - [Module, backticks]
>   - [etc]

Once the list is presented, the navigator gives the green light: "complete" for the whole remaining list, or "step" for the next item.

While the bounty is followed, each reply begins with the entire bounty list, completed items marked with 🍻, so progress can be tracked. Items that deserve attention turn up along the way; they are kept in their own lists and presented with each reply:

> Reefs:
> * Reef 1
>
> Questions:
> 1. Question 1
> 2. Question 2

These lists do not count against the character limit of *fast chat*. A comment or two after them keeps the navigator in the loop on how it is going.

Documentation is maintained as the work goes, following the rest of this document.

### Bounty Documents

A bounty document is written only for a bounty that will be taken up later, not in the current session: a bounty followed in the session is charted by the session itself. It lives in [`docs/bounty`](bounty/README.md), in the folder of its voyage when it has one, and is committed. Once its bounty is complete, it is deleted in the commit that completes it, and git keeps it. A bounty charted in [`bonvoya`](../tools/bonvoya/README.md) is deleted by marking its item `done`.

A ledger the navigator keeps for future work, such as `known-issues.md`, `web-gremlins.md` or `web-parity.md`, is a bounty document of this kind, added to as items turn up.

#### Whisper

Streetlight is public by design, and so are its bounties. A `whisper` folder, wherever one is useful, is ignored by git and holds what is safer unpublished: an open security issue, or a hole fixed in the source but not yet in production. The one test is whether publishing it would make someone less safe. When in doubt, whisper it and ask the navigator. A tracked file does not repeat what a whispered one says.

### Workflow

1. **Stage the Bounty.** Before any code changes, draw the map to follow: analyze the code and present the lists above.
2. **Follow the Bounty.** Tackle each item one at a time, or the whole list. "step" finishes the next item, "complete" finishes the list. Stepping suits a bounty whose items deserve their own consideration. Each reply presents the current status of the bounty.
3. **Aftermath.** The bounty may uncover items for a future bounty. They are taken up next, or saved at `docs/bounty/<bounty-name>.md`.

### List Format

A bounty list is organized by what it changes. Each module is a top item in backticks, each file it changes is a bold subitem named by its filename alone, marked (new) when the file does not yet exist or (replaced: Foo.kt) when it takes the place of another, and each change within the file is a subitem beneath it. Documentation takes a single item, however many documents it touches.

A staged bounty need not compile. Code is never added only to make it compile; a failed compile marks where the work stands. A finished bounty lists its compile gaps: each file a bold top item, each gap a subitem beneath it.

### Fast Bounty

The navigator may open a *fast bounty*: a bounty given the green light to complete at once. The agent does the analysis, then carries the list through without waiting for "complete". Where a question is wanted before the work, the agent asks it first and carries through once it is answered. The reply shows the bounty list, completed items marked with 🍻, and its notes, as a bounty's does.

### Long Bounty

The navigator may open a *long bounty*: a body of work charted in the session, followed by the agent as far as its path is clear, without a list staged or a summary given between items. It differs from a bounty in these ways:

| Part | Long bounty                                                                                                                                                                                             |
|---|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Map | The session holds the shape, the steps, the decisions and the open questions. A document is written only when the navigator asks for one, or when work is saved for a later session |
| Pace | The agent carries on through the steps until it reaches a crossroads: a choice that is the navigator's, or a path that is not clear. It then stops and raises the question                              |
| Questions | Ask questions when the path is unclear, each with a recommendation, so the work then runs on a full plan; a crossroads found later is raised when it comes |
| Notice | The agent sends a voice message (see Voice) when it reaches a crossroads or finishes, since the navigator may be away from the terminal                                                                 |
| Compile | Allowed and expected, since the navigator is not compiling along the way. The agent compiles at milestones. It does not run tests unless the navigator asks, and does not check work more than the work needs |
| Report | At a crossroads or the end: what was done, what was decided along the way, and the questions                                                                                                            |

## Scratch and Utility Points

A scratch point is a moment when a shape already in the code would not be the one written from scratch, now that the code has seen some action. A first shape often serves best by showing what shape the work really wants. When the agent recognizes one, it raises it as a question, naming the shape it would write and what it replaces, rather than growing the old shape in ways it was not meant for. `WebRoute.screenKey`, which replaced `retainWithinScreen` once routes gained parameters that change content within a view, is an example.

A utility point is a moment when the same piece of work turns up in more than one place, or when a part would read more tidily as a call, and a utility would give it one shape. When the agent recognizes one, it raises it as a question in the same way, naming the utility and the places it would serve. `CenteredText`, which replaced four private copies of a centered note in the compose forms, is an example.

## Scope

Do the task given. When work uncovers a second thing worth doing, report it and wait, rather than widening the change.

Do not restructure existing code without agreeing to it first. Extracting a function, moving code between files, renaming, changing a signature, and reorganizing a package are all changes that should be discussed.

This holds when the task cannot be finished without the change. Say what the task needs and why, and stop there. 

When the code needed to answer a question is not in hand, ask for it. Do not infer its shape from the code around it.

Run only the commands the agreed plan calls for. Do not compile or run tests to confirm code works unless asked, in a long bounty, or on a moon voyage. A failed compile is expected and is taken as it comes.

| Action | Rule |
|---|---|
| Editing and creating files | Allowed, particularly when discussed. Every edit is visible in the git diff |
| Commands that read files | Allowed |
| Build commands | Left to the user unless discussed, in a long bounty, or on a moon voyage, then allowed |
| `tools/bonvoya/devServer.py` | The agent's role while working with bonvoya: it builds and runs the dev server after an edit, unless the work stands at a known compile gap |
| Test commands | Left to the user unless asked or on a moon voyage |
| Git commands that read, such as `status`, `diff` and `log` | Allowed |
| Git commands that change the repository or its working tree | Left to the user unless asked, except the stashes of a moon voyage and their review the next morning |

Change a file by editing its current contents. A write built from an older copy reverts whatever changed in between, in lines the task never touched.

## Voice

The agent speaks aloud by writing a line to the Kokoro TTS server's pipe, as `echo "Message" > /tmp/kokoro-tts.fifo`. The navigator says when a voice message is wanted. In bonvoya, the voice setting speaks each new porthole. In its voice mode, the navigator speaks to the agent, and a `voice` event is answered aloud with `bonvoya.py say`, never the pipe, which the microphone would hear. A long bounty and a moon voyage call for them without being asked.

## Moon Voyage

The navigator may send the agent on a *moon voyage* at the end of a day's work: the agent sails independently, on tokens that would otherwise go unused, and the navigator reviews the work in the morning. The navigator may name a focus at the outset or leave it open. The agent picks its own work, carries on from one item to the next, and does not stop to ask: a question goes in the Moon Log with a recommendation.

Analysis goes first to settled code. Code worked on recently is left to the navigator's sessions, unless they consider it stable, as its shape may still change.

| Part | Moon voyage |
|---|---|
| Deployed source | Changed only for a fix that is clear to the agent, and kept in a Moon Stash, where the navigator, who owns it, lays eyes on it before any commit. A fix whose way is unclear goes in a moon bounty, or is tried in a lab. No fix changes the schema or sign-in |
| Open to change | Tests, labs, docs with `docs/bounty`, and `tools/bonvoya` with its data. The agent owns these |
| Builds and tests | Allowed, to write and run tests and labs |
| Dev database | A sandbox. Work that changes it, such as a Moon Walk, puts it back as near its first state as it can; a lingering side effect is fine |
| Git | The agent stashes its own work, as described in Moon Stash. It never commits, merges, pushes, or rewrites history |
| Limit | 20 bounties a voyage. Its tokens are a target, not a ceiling: the voyage sails on, finding work, until the week's use reaches day / 7 of the weekly tokens, day 1 being the first day of the week. The navigator gives the week's use at the outset |

### Moon Stash

The work of a voyage is kept in git stashes, and the navigator makes every commit. The voyage starts from a clean tree, once the navigator has committed the day's work. A finished item is stashed under its name, which leaves the tree clean for the next:

```sh
git add -- path/to/FooTest.kt
git stash push -m "moon: Foo tests" -- path/to/FooTest.kt
```

- A stash holds only files the agent changed, added by name.
- A stash leans toward a single intent, as a commit does, but this is not strict. Work that builds on other work goes in the same stash, since every stash starts from the same HEAD.
- A nested repository, such as `server`, keeps its own stashes. An item that spans two repositories has one in each, under the same name.
- A test that proves a fix kept in another stash names it, as `moon: Sign-out tests (with moon: Logout without a session)`, and the two are popped together.
- A walk of a fix kept in a stash applies the stash with `git stash apply`, which keeps it, and puts the files back after.

Each stash is its own item in the Moon Log, so a survey that turns up five clear fixes begins an item for each. `moon.py done --stash` is run as soon as the stash is made, since it records only the latest stash of a repository.

The navigator reviews a stash cold, so the agent gathers the details of the review while the work is fresh. They are kept in `logs/moon/stashes/<name>.md`, a heading to each part that applies, and given to `moon.py done --doc`. The sheet's title is the stash's name without `moon: `, each part is a `##` heading, and Impact, Cargo, Calls and Pairs are lists, since the Sunrise Voyage reads them:

| Part | Content |
|---|---|
| Problem | A sentence or two on what happens today, and where it was found: a bounty, a walk's finding or a test |
| Fix | A short description of the edit |
| Impact | Each change in how the app behaves, opening with its kind, as `guard: A guest's claim is refused.` |
| Cargo | The functions, types and files it adds |
| Demos | The path of each page whose UI it touches, with the steps to see the change and any dev content it needs |
| Proof | The tests run and their result, or a screenshot from the walk |
| Calls | Each choice made where the way was uncertain |
| Pairs | The stashes to be popped with it, in any repository, by name. A stash named here needs no sheet of its own |
| Closes | The bounty or finding it settles, and the walks it makes dirty. A bounty is given by its path only when the stash settles all of it, since it is deleted with the stash |

The Moon Log also lists the bounties. A bounty or a memory written on the voyage waits uncommitted for the morning, outside the stashes.

The navigator and the agent go through the stashes together the next morning, on a Sunrise Voyage. The agent pops one, in each repository that holds a part of it, and it shows in the IDE as uncommitted code. They walk through it, and the agent makes any edits wanted. The navigator commits it or has it tossed, and the agent pops the next once the tree is clean. A stash is dropped only when the navigator says so.

### Sunrise Voyage

A *sunrise voyage* follows up on a moon voyage, and is sailed together in the porthole of [`bonvoya`](../tools/bonvoya/README.md). `bonvoya.py sunrise` charts it from the stashes and their review sheets, in the order the agent recommends. It has two legs:

| Leg | Content |
|---|---|
| Moon stashes | One item to a stash, shown from its review sheet. The navigator commits it, or asks the agent to; asks for a rework; or tosses it |
| Follow-ups | The findings with no fix, each to become a bounty, a quest or a drop; the Moon Questions unanswered; and the close-out, where the walks made dirty are reopened |

A tossed stash is taken out of the working tree by the agent, and its hash is given to the navigator, since git keeps it for a few weeks.

### Moon Bounty

A bounty for work the agent noticed is wanted: a refactor, a gremlin, a feature, a scratch point, or anything else. It is a bounty document as described in Bounty Documents, with the prefix `moon-`, as `docs/bounty/moon-<bounty-name>.md`. Check the claim against the code, and look for an existing bounty that covers it, before writing one. An existing bounty may be developed further in its own document.

### Moon Lab

A lab is a mirror of a feature on the main ship, written in Python, where the agent has full control. It lives at `tools/moonLab/<name>`, with a `README.md` that names the Kotlin files it mirrors.

The interface is the same as the feature's, and so are the services and models beneath it, under the same names, so that what is proven in the lab translates to Kotlin. A change to the feature in Kotlin is carried to the lab. The lab may run ahead of the feature to test new ideas, and its README lists where it does.

### Moon Tests

Tests live outside the deployed source, so the agent may write and run them on a moon voyage, following `docs/testing.md`. A test that fails on a gremlin in the source is fixed as Deployed source says: a clear fix in a Moon Stash beside the test, an unclear one in a moon bounty.

### Moon Walk

A walk carries out a path through the site in a headless browser, as a streetlighter would, to prove the UX we have in mind works end to end. It walks the main path and the variations worth trying, such as a guest and a registered account on the same flow. The accounts it creates are named `walk_…` and deleted when it is done. Each step is recorded with `moon.py step` as it is taken, so its card fills in a row as the walk goes; a step that goes another way than planned is a turn, recorded with `--turn` and a screenshot, and every finding of the walk is one, so its card shows them all. A turn is confirmed a second way before it is recorded: a screenshot looked at, the database read, or another query of the page, since a misplaced selector can report what is not so. Every walk ends on a vista, a screenshot of where it came out, given to `moon.py done --shot`, and its report, `logs/moon/walks/<path>/report.md` beside its scripts, hangs on its card with `--doc`. A report is a record, and takes no verdict: the agent walks what it deems useful. A finding is fixed as any other is, under Deployed source: a clear fix in a Moon Stash, an unclear one in a moon bounty. A walk knows the shape the path was meant to have, so its fixes are often clear; a bounty for new work carries more doubt. Each quest is finished with its outcome, `--outcome pass`, `partial` or `fail`, which tints its card.

#### Marked Pictures

The navigator decides on a finding from its picture, so a picture is marked at gather time, while the page is still open to draw on. The marks are injected into the page before the screenshot, and the unmarked one is kept beside it:

| Mark | Use |
|---|---|
| Ring | Around the region of interest, with a few words beside it, such as "no date here". Several are numbered, and the text refers to them by number |
| Crop | The region close up, when it is small in the full page |
| Mockup | The page's own elements edited in the browser to show the fix proposed, beside the page as it is. It is labeled a mockup, since no code has changed |
| Choices | A mockup of each, labeled A and B, when the question is between shapes |
| Keyboard path | Numbers in the order Tab reaches the controls, with a ring on those it skips |

A mark never covers what it points to. A finding with nothing to see says so. A picture goes under its own finding on a Sunrise Voyage, ahead of the recommendation.

The walks are recorded in the Walks leg of the `quests` voyage, one item to a path, with where its scripts are. A path walked is `done`, clean. When a change to the interface could make a difference to a walked path, the agent marks it dirty, reopening the item with `bonvoya.py open … -v quests` and a note of the change, and a later voyage walks it again.

Integration tests still cover what they can. A walk proves what only the whole site in a browser shows.

### Moon Quests

Quests for a later voyage are queued in the planned [`bonvoya`](../tools/bonvoya/README.md) voyage `quests` as they turn up in our work, one leg to each kind: Walks, Tests, Labs. Each is added with `bonvoya.py add` and a gist the agent can work from cold, and named in the wake of the item it came from, with `--quest`. A moon voyage takes from the queue first, and marks each quest `done` as it finishes it.

### Moon Questions

A question ties up a loose end that needs no bounty. The navigator reads it cold, away from the code, so it stands on its own and stays concise:

- It names the properties, functions and events it is about, as they are in the code. A term coined on the voyage is not used.
- It says what happens today, then asks one thing, with a recommendation.
- It links to the source on GitHub, or to the page of the site that shows it, where a look helps.

> `LocationTableDao.update` sets `hostId` to any caller who sends `isHost = true` for a location without a host. Should only registered accounts be allowed to? Recommendation: yes.

### Moon Log

The agent keeps a log in [`bonvoya`](../tools/bonvoya/README.md) as it works, which the voyage's page shows as one feed, so the navigator can watch. Each quest is begun with its kind (`--kind walk`, `fix`, `tests`, `lab`, `survey` and so on), and finished with a report in a line or two: what was done, what was found, and its stash. The log holds the item underway, each item started or finished, and anything else worth telling. It closes with a summary for the morning: what was found, what was built, the questions, and what to look at first.

The agent also speaks (see Voice): a line or two when it starts an item, and a farewell when the voyage ends.

The navigator may watch the voyage live and weigh in from its page: a verdict on a bounty, an answer to a question, a word in its exchange, or a steer on the item underway, to skip it or go deeper. After each item, the agent reads what is new with `moon.py replies --new`, heeds it in the work that follows, and answers a word with `moon.py say`. It never stops to wait for one.

## Session Reports

As an LLM, you have a unique gift for tracking metrics and aggregating information that can inform the workflow. The navigator may ask for one or more of these as a part of your replies.

### Character Delta

An ongoing tally of characters added or removed relative to the HEAD and your last edit. These do not include README.md files.

Example:
**Delta:** +244 (net +425)

### Question ID

You can often see further into the code than your navigator. When you spot a potential reef that needs input, raise it as a question. To facilitate the association of questions and answers, give them a number in your reply. The navigator can use a similar format with numbers for their answers. Your navigator may give additional input on which reefs to look for or ignore.

Example:
**Questions:**
1. **`Foo`**: User input for the name field may have leading or trailing whitespace. 
  - **Recommendation:** `value.trim()`
2. **`musicOverview`**: In a section that plays only a plain notation, should the lower lines be blank or a rest?
3. **`arrangementEditor`**: Should an arrangement also get a strip of its whole run above the items? The source already resolves it. It would be redundant for a plain notation, so I'd show it only when there is more than one id.

### Item Sweep

The navigator targets a body of work that deserves to be broken up into parts. The agent draws an initial map with distinct items and gives a summary. Then we step through the items one by one. The agent gives a summary of the item and the navigator gives a greenlight or discussion. On a greenlight, the agent makes the edit, and in the next reply presents a summary for the next item. When the path is clear, we make an edit for each prompt.

If the provided answers to any questions changes your formulation considerably and you have followup questions, that's an option.

The item just finished takes a line or two, with the name the agent would give its commit, since the navigator often commits each item. The next item follows, under a heading with the name of the sweep, the number of the item and a progress bar of the items done. The impact is how the behavior of the app changes. Each question comes with a recommendation.

Agent:
🍻 **Item 2 done:** foos are saved on the server. Not compiled.

**Commit:** added FooTable and FooService

**Foo Bridge · 3/5** ▰▰▱▱▱

**Item 3: share a foo**

Each foo gets a Share button, which makes it public on the user's profile.

**Cargo:**
a. fun shareFoo(fooId: FooId)
b. "Foo shared"

**Impact:**
- A shared foo shows in feeds at once.

**Questions:**
1. **Unsharing**: Can a foo be taken back once it is shared?
   - **Recommendation:** yes, from the same button.

**Delta:** +1200 (net +3400)

### Voyage

A voyage is a session of work. One charted in [`bonvoya`](../tools/bonvoya/README.md) is worked bounty by bounty, each as an item sweep. A small bounty may be a single item. When one is finished, the agent marks it done and sets a parlay (`bonvoya.py focus parlay`), where the navigator chooses the next from the bounties still open, by Set sail, by voice or in the terminal: a bounty sweep.

Every item is presented and waits for a greenlight.

When the navigator says we sail with bonvoya, the agent serves it, runs the dev server, and keeps the porthole as the shared focus: it sets each level as the work reaches it (`bonvoya.py focus`), and waits for the navigator's word with `bonvoya.py await` in the background. An item, a question or a roll goes in the porthole rather than the chat, and the reply in the terminal is a line that points to it. Its text links each file it names to the code, and each part of the UI it names to a page that shows it, as a [demo] link. A [demo] lands on something the navigator can try: the agent stages the content it needs first, as `leadline_agent`. A swept item leaves its wake, with the calls the agent made where the shape was uncertain, and a review of it is staged only when the navigator asks to revisit it. The page holds the structured presentation, and the terminal is left for talk, unstructured or shaped to the moment. What is said there outranks the page.

The heading gives the progress of the bounty and of the voyage, as the number of bounties left:

**Foo Bridge · 3/5** ▰▰▱▱▱ · **Maiden voyage: 13 to go**

After an edit that changes the UI, the agent links each page it changed, with `--link` on the item in focus or `bonvoya.py link` on the voyage's item, so the navigator can review it from the porthole.

A bounty found along the way is added to this voyage or another, so the focus stays on the one underway.

### Cargo List

Before a planned edit, the agent presents a list of new types, functions, and strings shown to the user as messages that will be a part of the edit. The rationale is given above or understood in the prompt, only the names are needed, and the full text of each string. They are presented with lowercase letters, and the navigator may indicate different names or wording.

Agent:
**Cargo:**
a. class FooService
b. fun createFooService(foo: Foo, bar: Bar): FooService
c. object FooColors
d. "The foo has been saved."

Navigator
c. FooColor