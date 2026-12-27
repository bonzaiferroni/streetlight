# Module tools.bonvoya

## Introduction

A page for sailing together: it charts the voyage underway, those planned and those past, and holds the porthole, the shared workbench where the navigator and the agent meet on whatever is on deck. One server holds the page and the static labs.

## Pages

| Page | Role |
|---|---|
| Overview | Where we stand: the voyage underway and what is on deck, a link to watch a moon voyage, the voyages past and planned, and the map of the realm |
| Voyage | The bench, with the porthole over the log, beside a sidebar of the map and the plan of the voyage. Below its name, the porthole gives the place in the realm of what is on deck |
| Moon voyage | One feed on the bench, oldest first and the newest at the foot: a card for each quest, its kind and its steps in a row, each bounty and question as it was raised, and the summary to close it, under a line of what waits on the navigator. A bar stuck to the foot of the feed shows one kind at a click, more with a shift-click, and every card when none is pressed. The sidebar holds our exchange, opened at its foot on the last word |

The crow's nest, held at the top of the bench, gives the crumbs and the status: whose move it is. The porthole is the focus, "what is on deck". Below a level that waits on the navigator is the helm, where they answer, ask, steer, or greenlight. At the foot, below the log, the lamp gives the agent's status in one line, colored by whose move it is, with a toggle that hides the log and the settings beside it. A new porthole is read from its top. The log is the history, "where we have been". The sidebar is the overview, "where we are going".

## The Code

`bonvoya.py` and `moon.py` are tables of commands, and what the commands do lives in `core`. The server calls the same modules, so a rule is written once whether the agent or the page asks. `page` draws what `core` writes, with a script and a stylesheet to each part.

| Part | Role |
|---|---|
| `core/store.py` | The charts on disk. Every change goes through `edit`, under one lock, so writers at the same moment never lose each other's work |
| `core/voyages.py`, `bounties.py`, `log.py` | The charts of the voyages, the documents of their bounties, and where we have been |
| `core/focus.py`, `exchange.py`, `sunrise.py` | The porthole: its levels, what is said across it, and the moon stashes taken up in it |
| `core/rulings.py` | The navigator's rulings on our wording, to learn from |
| `core/moonlog.py` | The record of a moon voyage |
| `core/speech.py`, `chimes.py` | What is said and rung aloud |
| `core/harbor.py` | The server, which restarts itself when its code changes |
| `page/charts.js` | Reads the charts and has the page drawn when one changes |
| `page/levels.js` | The view of each kind of level, and the parts they are made of |
| `page/main.js` | Draws the page in view |

To add a command, write a function in `core` and name it in the table of its script, its parameters named as its arguments. To add a kind of level, give it a depth and a spoken name in `KINDS` of `focus.py` and a function that `put`s it, then a label and a view in `levels.js`. What cannot be done raises `Astray`, whose words are all the agent sees.

The page's scripts are plain ones, loaded in the order `index.html` lists them, since a browser takes no modules from disk.

The tests sail a throwaway repository with the real commands and server, and look at the page in Chrome. They touch nothing of ours and say nothing aloud:

```sh
python3 -B -m unittest discover -s tools/bonvoya/tests
data/voice/venv/bin/python -B -m unittest discover -s tools/bonvoya/tests -p test_voice.py
```

The second is for the ear, whose tests need its venv but no GPU, and are skipped without it.

## Data

The voyages live in `logs/bonvoya`, outside git, since they may name open security issues. `fleet.js` lists the voyages in order, the labs, and the address of the `site` that items link to. `log.js` holds the lines of the voyage log, oldest first, each under the voyage it was written on. `focus.js` holds the focus, and `events.js` and `heard.js` what the navigator sent from it. Every other file is one voyage, named by its id.

| Term | Meaning |
|---|---|
| Voyage | A session of work, such as a chat between the navigator and the agent, or a moon voyage that sails on without the navigator. A charted voyage is `planned`, `underway` or `complete`, one at a time underway, and some run over several sessions |
| Bounty | A section of work. A voyage may cover several, and each is free to take its own shape, organized as it helps by questions, cargo and sweep items |
| Leg | A part of a voyage, worked in order, that may follow a trade route |
| Trade route | An area of the project, as its way through the code. Shared by every voyage |
| Item | One piece of work: a name, a gist of one sentence, a status, and optionally a note and the path of its full document |

An item's status is `open`, `underway`, `partial`, `done`, or `dropped` for work decided against. A planned voyage with no legs yet lists its `routes`.

The page holds only the gist. Detail stays in the item's document.

A data file is a single call, `voyage({...});`, `fleet({...});` or `log([...]);`, or `onDeck({...});` for the focus, whose argument is strict JSON, so `bonvoya.py` can read it back.

## The Realm

The code is drawn as a realm, so that work has a place to be remembered by. A language is a realm, a module a continent, a package a region, and a file a place. `realm.py` draws the map and `page/realmMap.js` shows it with MapLibre.

What is fixed is charted by hand, and a place never moves once charted. A `realm.json` in each module gives every region its spot, relative to the continent, and its size, terrain and line of lore. Those of the labs are `tools/python.realm.json` and `tools/javascript.realm.json`. `realms.json` lists the realms, and the trade routes by the places they call at. A file lies where its name puts it in its region.

Each file is a kind of place, and each kind has an icon from `www/icon` and a line of lore: a `Dao` is a well, over the cistern of its `Table`. `placeKinds.json` lists them. The last word of a file's name gives its kind, then a verb it opens with, as `serve`, and for the rest what the file declares, as a data class is a house. A new suffix that settles into a habit earns a kind of its own there. The file also gives each terrain its icon.

The color of an icon is its family, the part of the work the place does: what is seen, what decides, what carries, what is kept, what is crafted, and what is tried. An icon with no filled cut in the library is drawn as an outline with a tint inside.

What changes is read from the code: the glow of recent commits, and the fog over a region with no README. The server draws the map again as it is read.

A route is found with A* over land and sea. The work on deck has a course of its own, through the files it touches: those a stash changed, those its text names by path, or those given with `focus where`.

Chart new packages, which leaves the rest where they lie, then give them their terrain and lore. `build` says what is wrong with the charts:

```sh
tools/bonvoya/realm.py chart
tools/bonvoya/realm.py build
tools/bonvoya/bonvoya.py focus where web/src/jsMain/kotlin/streetlight/web/view/viewEditHistory.kt
```

## Spacing

Spacing is measured in `--unit`, the half rem of koala's `Units`, so the page and the Kotlin realm share one language. Parts that work together, such as an item's impact, cargo and questions, sit one unit apart; the helm stands off by a larger gap.

## Workflows

Chart progress, where part of an item's name is enough and the voyage underway is the default:

```sh
tools/bonvoya/bonvoya.py show
tools/bonvoya/bonvoya.py underway StarSession
tools/bonvoya/bonvoya.py done StarSession "Usernames now match without case."
```

An item whose document is a bounty names it as `docs/bounty/<name>.md`, whichever folder the bounty is in: bonvoya finds it by name, so it may move between voyages. Marked `done` or `dropped`, the bounty is deleted, to be committed with the work that settles it, and it can still be read in the page, from git. Reopened, it is brought back to its voyage's folder. A bounty git does not hold as it is, such as one in a `whisper` folder, is kept. A voyage whose items share one bounty holds it as its own `doc`, deleted by `finish`.

Link an item to the pages of the site that show it, and the links appear in the porthole when its bounty is on deck:

```sh
tools/bonvoya/bonvoya.py link serveGalaxies "Found a galaxy" /galaxy-foundry
```

The voyage log, below the map, reports bounties added and completed. Completing a bounty as above adds its line. New bounties are logged once their documents are written, those written together on one line:

```sh
tools/bonvoya/bonvoya.py log added data-export data-deletion
```

Plan a voyage, then make it the one underway:

```sh
tools/bonvoya/bonvoya.py new publish-studio "Publish Music Studio" "Put the studio before the public." studio
tools/bonvoya/bonvoya.py leg "Last details" studio -v publish-studio
tools/bonvoya/bonvoya.py add "Last details" "Loop trim" "A partial loop plays past its end." -v publish-studio
tools/bonvoya/bonvoya.py sail publish-studio
```

`finish` marks a voyage complete. An open page picks up a change at once: the server watches the charts and names each one that changes, over `/changes`, and the page reads only those.

## The Focus

Humans work best with a single focus, and the porthole holds it. The focus is a stack, broadest first, and the porthole shows its deepest level, with a trail of those above it:

| Level | What it holds |
|---|---|
| Parlay | The talk between bounties, of ideas, issues and which to take up next: the bounties still open on the voyage, in the order the agent recommends (`--bounty`), each with Set sail, above the exchange and the helm. A greenlight sails the first |
| Bounty | Its intent and its sweep, the items it will be worked in |
| Item | One item of the sweep, or a side quest: what it is, its impact, its cargo and the questions to settle |
| Question | A question given the whole porthole: a choice among options, or wording, a section of documentation to flag and reroll |

The agent sets each level as the work reaches it. Setting a level replaces those as deep or deeper, and the porthole then waits on the navigator:

```sh
tools/bonvoya/bonvoya.py focus bounty "Doc roller" --sweep "Focus stack" --sweep "Wording"
tools/bonvoya/bonvoya.py focus item "Focus stack" --gist "One sentence." --cargo "fun focus_item(args)" --impact "What changes." --ask "A question?"
tools/bonvoya/bonvoya.py focus ask "Which name?" --option "Focus: the plain word" --option "Deck: the ship's word" --recommend 1
tools/bonvoya/bonvoya.py focus roll "Deleting your account" draft.md --source server/.../PrivacyDoc.kt
tools/bonvoya/bonvoya.py focus note "Rerolling the second paragraph"
tools/bonvoya/bonvoya.py focus pop --done
tools/bonvoya/bonvoya.py focus
```

A bounty takes its gist, document and links from the voyage's item of that name. An item of the sweep is marked underway when it is focused, and done when it is popped with `--done`. An impact may open with its kind, as `--impact "guard: A guest's claim is refused."`, and the porthole shows the kind by its icon from `www/icon`: `ui`, `ux`, `guard`, `communication` or `database`. `--body` takes markdown, or `-` to read it from the input. A side quest is an item with `--side`, or set with `porthole`, which `porthole --clear` takes off.

A question of an item with a `**Recommendation:**` has a switch beside it, on by default: we are on the same page. Turned off, it opens a field for where the navigator stands instead. Nothing is sent until the greenlight, which carries a line for each question and anything typed at the helm.

`roll` puts up a section of documentation, and the same title again puts up its next version. The navigator selects passages to flag, gives a reason if they like, and sends the flags for a reroll, or settles it when we are both proud of it. The parts that changed from the version before are marked: those a flag fell in as rerolled, and the rest as carried by a ruling. The trash can sends one passage at once, flagged to be removed, and the agent mends the text around it. Earlier versions stay to be read. The source is changed once, when the roll is settled, following Documentation Editing in [`readme-documents.md`](../../docs/readme-documents.md).

A round of flags sent with the Training switch on is kept in `logs/bonvoya/rulings.jsonl`, with the text before and after, and so is the settled text of its roll, so that the navigator's rulings can guide documents to come. The switch is off by default, since not every flag holds beyond its document. A ruling given in the terminal is kept by hand:

```sh
tools/bonvoya/bonvoya.py ruling "Privacy policy headings" "Name the thing directly." --passage "What you share" --after "Information you share"
```

With the voice on in the settings, kept in `config.js`, setting a level speaks it aloud through Kokoro, as "Sweep item on deck: Report dialog." `--say` gives a line of its own.

With the bell on, a pair of strokes rings for whatever wants the navigator: a new level, a new version of a roll, and a question or a bounty of a moon voyage. Eight bells end the voyage. `bonvoya.py ring wanted` plays one to try. The strokes are made in `core/chimes.py`.

### The Wake

An item swept with `pop --done` leaves its wake on the bounty, shown at the top of the next item: what it did, its demos, its commit and delta, the calls made where its shape was uncertain, what it spawned, and the moon quests it queued. `focus wake` amends it after a follow-up edit.

```sh
tools/bonvoya/bonvoya.py focus pop --done --summary "What it did." --demo "Posts to report" /g/clear-creek-wanderers --commit "added report dialog" --delta "+948" --call "The button sits on the flair's corner." --follow "post-menu-place.md" --quest "Walks: Guest venue onboarding"
```

The navigator may press Revisit on the wake. Only then does the agent stage a review over the item on deck with `focus review`: what they will see, the calls, each with a switch to wave it through, and the follow-ups. The code is read in the IDE. "All good" carries the switches back, and `pop` returns to the item.

### Moon Stashes

A sunrise voyage, described in [`AGENTS.md`](../../docs/AGENTS.md), uses the same porthole. `sunrise` charts it from the moon stashes of the main repository and `server`, pauses the voyage underway, and `finish` resumes that one:

```sh
tools/bonvoya/bonvoya.py sunrise "Foo fix" "Bar fix"
tools/bonvoya/bonvoya.py focus stash "Foo fix"
tools/bonvoya/bonvoya.py focus pop --done --summary "What it did." --commit "fixed foo"
tools/bonvoya/bonvoya.py focus pop --toss
tools/bonvoya/bonvoya.py finish sunrise-2026-12-24
```

`focus stash` pops the stash and its pairs, refusing while either tree has uncommitted changes, and shows its review sheet from `logs/moon/stashes`. The helm offers Committed, sent as a greenlight, and Toss, sent as the answer "Toss it." Both `pop` forms mark the item on the voyage; a bounty the sheet closes is filed with `--done`, and stays open with `--toss`.

### Links

Markdown in the porthole links wherever a link helps, and shows a picture kept under `logs`, `data` or `tools`, such as a walk's screenshot, as `![what it shows](logs/moon/walks/…/shot.png)`. A file of a repository goes to its code on GitHub, on `main` as last pushed, with the lines of interest when they are given. A path from the site's root goes to the dev site, and a link named `demo` shows as **[demo]** after the text it demonstrates:

```markdown
[`wirePostMenu.kt`](web/src/jsMain/kotlin/streetlight/web/interop/wirePostMenu.kt#L18-L40) shows "report". [demo](/m/testing-123)
```

The repositories and their addresses are listed under `repos` in `fleet.js`.

### Listening

What the navigator sends from the porthole, a greenlight, an answer, flags or a settled roll, is kept in `events.js`, which only the server writes. The agent waits for it in the background, at no cost while it waits:

```sh
tools/bonvoya/bonvoya.py await
```

The voyage log tells both sides: each level set, and each event sent. `await` returns with each event not yet heard, one to a line, and tells the porthole the agent is on it. The agent acts, sets the next level, and waits again. The page holds the structured presentation, and the terminal stays open all the while for talk, unstructured or shaped to the moment. What is typed there outranks the page. `heard.js` counts the events heard.

## The Exchange

The helm stands at the foot of the bench, below the porthole, which scrolls above it; read at the bottom, the porthole follows what is added there. Above the helm, under the level, is the exchange: what the navigator sent about the level, typed or spoken, and the agent's replies, written with `bonvoya.py say`, as a chat.

## Voice Mode

The mic at the helm turns voice mode on and off, and turning it on opens a turn at once, as the wake word does. While it is on, the page sends the microphone to `voice.py`, the ear, through `bonvoya.py serve`, and the ear listens for the wake word, "Leadline", said *led-line*. Once woken, it gathers what follows, pauses and second thoughts included, until a turn ends in "over", and hands the turn on as a `voice` event, which `await` returns like any other. For a while after an exchange, a turn opens without the wake word. "Greenlight" at the end of an utterance sends the turn as a greenlight of the level on deck, with or without the wake word, and said alone it greenlights the level as it stands. The mic shows what the ear listens for: off, the wake word, or a turn.

A turn is written into the helm's field as it is heard, and may be sent by hand as well as by "over".

The agent replies with `bonvoya.py say "..."`. While the page is sending, `say` and the porthole's own voice write a wav to `logs/bonvoya/voice` for the page to play, so the browser cancels its echo, and the microphone is not heard while it plays. The Kokoro pipe would be heard as speech, and is not used then.

The ear keeps its last 300 utterances in `data/voice/turns`, each a wav beside its transcript, so other models can be tried on the navigator's own voice. The ear runs on its own venv, built with `faster-whisper` and the CUDA libraries from pip, and transcribes with Whisper large-v3-turbo. The agent starts it beside the page:

```sh
python3 -m venv data/voice/venv && data/voice/venv/bin/pip install faster-whisper nvidia-cublas-cu12 "nvidia-cudnn-cu12==9.*"
data/voice/venv/bin/python tools/bonvoya/voice.py
```

## Moon Log

`moon.py` keeps the log of a moon voyage, described in [`AGENTS.md`](../../docs/AGENTS.md), and speaks its lines through Kokoro. The agent runs it as it works:

```sh
tools/bonvoya/moon.py start "Music tests" --tokens 7500000 --item "MixTimeline"
tools/bonvoya/moon.py begin "MixTimeline" "Tests for where each capture lands." --kind tests
tools/bonvoya/moon.py step "Guest opens the onboarder"
tools/bonvoya/moon.py step "Venue name" --turn "the most cut cell" --shot logs/moon/walks/claims/claims.png
tools/bonvoya/moon.py done "12 tests, all green." --stash server
tools/bonvoya/moon.py done "The guest path holds end to end." --shot logs/moon/walks/guest/vista.png
tools/bonvoya/moon.py bounty moon-foo "What the bounty wants, in a sentence."
tools/bonvoya/moon.py ask "The question?" "the recommendation."
tools/bonvoya/moon.py replies --new
tools/bonvoya/moon.py say "On the walk now; the guest path holds so far."
tools/bonvoya/moon.py end "What was found and built." --first "what to look at first"
```

A question and its recommendation may hold code marks and web links in markdown.

While a voyage sails, its page shows the item underway with Skip and Go deeper, and an exchange. What the navigator presses or writes is heard at the agent's next look, `moon.py replies --new`, between items.

`done` records the latest stash of each repository given with `--stash`, where `.` is the main one. The stash is made first, and is named `moon: ` and the item. `tokens` counts the tokens used since the start against the limit, each kind weighted by what it costs the week's use.

A voyage is `moon-<date>.js`, listed under `moons` in `fleet.js`. Only `moon.py` writes it. What the navigator answers on the page, a verdict on a bounty, an answer or a word for the agent, is kept in `replies-moon-<date>.js`, which only the server writes. The agent reads it with `moon.py replies`.

Served, the page is also a review desk: a bounty opens to be read and sorted, and an item's stash opens as its diff, under `/work/<hash>`, as do the commits of the first voyages. The server shows only work a moon voyage names. Git keeps a popped stash for a few weeks, and its diff can be read until then.

## Dev Server

`devServer.py` builds the site and runs it on port 8080, apart from any terminal or session:

```sh
tools/bonvoya/devServer.py refresh
tools/bonvoya/devServer.py log --find error
tools/bonvoya/devServer.py stop
```

`refresh` builds the web bundle and the server, and restarts the server only when what it runs on changed. A change to `jsMain` alone needs only a reload of the page. A failed build prints its errors and leaves the running server as it was. `--koala` also builds `koala.js`, which holds the handlers written in markup, and is needed when those change.

The server's output is in `logs/devServer/server.log`, begun again at each start, and the last build's in `build.log`. The script never stops a server it did not start: it says the port is held, and the navigator stops it.

## Serving

The page opens from disk as `index.html`, to view only: it shows the charts as they were when it was opened, and sends nothing. `bonvoya.py serve` serves it at `http://bonvoya.localhost:8765/`, which every browser sends to this machine, or at the `--port` given, with `tools`, `logs`, `data` and the site's `www/icon` beneath it. The page takes replies and events only when it is served, and the server takes them only from its own page. A static lab is listed under `labs` in `fleet.js`, which gives it a link on the page and the address `/labs/<id>`. A lab that needs a server of its own keeps it, and is stopped when its work is done.
