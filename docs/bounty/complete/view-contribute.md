# Bounty: viewContribute

The Contribute screen, linked from the site menu, gets a page of its own: the basics and the connect picker, with
room to grow.

## Shape
- web common: `contributeShell()` in `web/shell`: `mainBody` with a `pageHeader`, the connect picker under a
  heading, and a few ways to help (feedback, the code, spreading the word), each a short card with a link.
- web js: `viewContribute()` and `viewContributeRoute()` (`routeBlock` with `NullContent`), routed in `viewPortal`.
- server: `renderContribute` in `servePages`, so the page arrives drawn.

## Steps
- [x] contributeShell
- [x] viewContribute, route function, portal
- [x] server render
- [x] compile
- [x] docs

## Done
- 🍻 Every step above; server and web compile.
- The site menu's Contribute item lost its `// td`.
- streetlight.web.view.md Screens table: viewContribute, and viewSkill as the SkillProfile screen (moved from Stars
  and Tools).
- Not seen live: the dev server on 8080 runs the code from before.

## Decisions
- Static content needs no API: the route block supplies `NullContent`, as `viewConnectRoute` does.
