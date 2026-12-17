# Web Lab

Prototypes of web UI in plain HTML, CSS and JavaScript, each in a folder of its own, worked out here before they are written in Kotlin. A lab draws the ship's look from `lab.css` and its view transition rule from `lab.js`, so what works here carries over.

## Serving

The [bonvoya](../bonvoya/README.md) server serves the labs along with `data`, so a lab can reach files such as `data/listen/captured`:

```sh
../bonvoya/bonvoya.py serve
```

A lab is at `http://127.0.0.1:8765/tools/webLab/<lab>/`.

## Shared Rigging

| File | Holds |
|---|---|
| `lab.css` | koala's root vars as the site computes them, its backdrop and type, koala's view transition base and Presto's classes by their `view-transition-class`, and the lab panel |
| `lab.js` | `store`, `viewTransition` (the rule of koala's `Document.viewTransition`), `el` to build elements, stroked `icons`, `labPanel`, `speed` and `wait` |
| `shoot.mjs` | Playwright: `openLab`, `shot`, and `frames`, which catches the next view transition paused at fractions of its run |
| `sheet.py` | Tiles the frames of each transition in a shots folder into one contact sheet |

`lab.css` stays in step with koala: a change to the ship's theme or Presto's rules is made here too. Every duration in a lab is multiplied by `--speed`, which the lab panel sets so motion can be studied slowly.

A lab's controls go in a `labPanel`, marked `data-lab`, which shots leave out. A lab exposes `window.lab` for its scenario scripts.

## Scenarios

A lab's `scenario.mjs` walks its flow with `shoot.mjs`, writing a screenshot of each state and the frames of each transition to a folder given as its first argument. A second argument runs `frames` only for the steps whose names start with it.

```sh
node wizard/scenario.mjs /tmp/wizard-shots
python3 sheet.py /tmp/wizard-shots
```

Playwright comes from `tools/promo/node_modules`, and `shoot.mjs` launches the newest headless shell in Playwright's cache. A shot hides the lab panel through the page before a transition starts: a screenshot's injected style, or a change to the page while a transition runs, ends it.
