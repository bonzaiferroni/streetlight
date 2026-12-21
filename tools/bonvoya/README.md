# Module tools.bonvoya

## Introduction

A page that charts bodies of work: the voyage underway, those planned, and those past. One server holds the page and the static labs.

## Data

The voyages live in `logs/bonvoya`, outside git, since they may name open security issues. `fleet.js` lists the voyages in order, the ports with their place on the chart, the labs, and the address of the `site` that items link to. `log.js` holds the lines of the voyage log, oldest first. Every other file is one voyage, named by its id.

| Term | Meaning |
|---|---|
| Voyage | A body of work, `planned`, `underway` or `complete`. One is underway at a time |
| Leg | A part of a voyage, worked in order, that calls at one port |
| Port | An area of the project, shared by every voyage |
| Item | One piece of work: a name, a gist of one sentence, a status, and optionally a note and the path of its full document |

An item's status is `open`, `underway`, `partial`, `done`, or `dropped` for work decided against. A planned voyage with no legs yet lists its `ports`.

The page holds only the gist. Detail stays in the item's document.

A data file is a single call, `voyage({...});`, `fleet({...});` or `log([...]);`, whose argument is strict JSON, so `bonvoya.py` can read it back.

## Workflows

Chart progress, where part of an item's name is enough and the voyage underway is the default:

```sh
tools/bonvoya/bonvoya.py show
tools/bonvoya/bonvoya.py underway StarSession
tools/bonvoya/bonvoya.py done StarSession "Usernames now match without case."
```

An item whose document is a bounty in `logs/bounty` has it moved to `logs/bounty/complete` when it is marked `done` or `dropped`, and moved back when it is reopened. A voyage whose items share one bounty holds it as its own `doc`, moved by `finish`.

The porthole is the panel that shows the item underway. Link an item to the pages of the site that show it, and the links appear there:

```sh
tools/bonvoya/bonvoya.py link serveGalaxies "Found a galaxy" /galaxy-foundry
```

A side quest takes the porthole's place from the item underway until it is cleared, with the steps that reproduce it:

```sh
tools/bonvoya/bonvoya.py porthole "Blank page" "The page is blank after a sign-in." --link "Start here" /location-update/foo --step "Sign out." --step "Open the link."
tools/bonvoya/bonvoya.py porthole --clear
```

The voyage log, below the chart, reports bounties added and completed. Completing a bounty as above adds its line. New bounties are logged once their documents are written, those written together on one line:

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

`finish` marks a voyage complete. An open page picks up a change within a few seconds.

## Moon Log

`moon.py` keeps the log of a moon voyage, described in [`AGENTS.md`](../../docs/AGENTS.md), and speaks its lines through Kokoro. The agent runs it as it works:

```sh
tools/bonvoya/moon.py start "Music tests" --tokens 7500000 --item "MixTimeline"
tools/bonvoya/moon.py begin "MixTimeline" "Tests for where each capture lands."
tools/bonvoya/moon.py done "12 tests, all green." --stash server
tools/bonvoya/moon.py bounty moon-foo "What the bounty wants, in a sentence."
tools/bonvoya/moon.py ask "The question?" "the recommendation."
tools/bonvoya/moon.py end "What was found and built." --first "what to look at first"
```

A question and its recommendation may hold code marks and web links in markdown.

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

The page opens from disk as `index.html`. `bonvoya.py serve` serves it at `http://127.0.0.1:8765/`, or the `--port` given, with `tools`, `logs` and `data` beneath it. The page takes replies only when it is served, and the server takes them only from its own page. A static lab is listed under `labs` in `fleet.js`, which gives it a link on the page and the address `/labs/<id>`. A lab that needs a server of its own keeps it, and is stopped when its work is done.
