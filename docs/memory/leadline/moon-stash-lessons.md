---
name: moon-stash-lessons
description: "What Sunrise reviews taught about deciding on a moon voyage; read before making a moon stash, add to it when a stash is reworked or tossed"
metadata:
  type: feedback
---

## Oops pages stay as served (reviewed 2026-12-24, reworked four times)

The smoke walk saw every Oops page log `no shell found`. The stash silenced it by making `routeBlock`'s `provideData` nullable. In review we tried healing the page with a fetch, then waiting with `awaitCancellation`, and ended with `RouteScope.kt` untouched. The real harm turned up only by clicking on from the page: the next screen's `shellBox` adopted the leftover error shell, so the visitor was stuck. The fix was one line in each portal, plus `ErrorRoute` as the portal's fallback.

- **Find who is harmed before fixing an error.** A line in the console is a symptom, and may be the honest shape. The navigator is not opposed to errors.
- **On a walk, take the next step past a failure.** Sail on from the error page, and go back to it.
- **Do not recover from every mistake.** When the server says Oops, the user should see it, so they can fix the address or report it.
- **Do not bend a shared signature to quiet one case.** Look for the owner of the leftover state instead.
- **Check a claimed consequence against the code before it goes in a report.** "The script stops there" was wrong, and the stash was built on it.
- **Read the piece that owns the thing first**, here `shellBox`, before trying shapes in the browser.

The full story is in `docs/storyLog/the-honest-error.md`, see [[story-log]].

## Location scout shows a failed post (reviewed 2026-12-24, reworked once)

I copied the event scout's pattern and added a second message box. The navigator asked why the message could not go in the first one. It could, and better: one store holds one message, so the error replaces a stale "sending".

- **Look for the place that already does the job before adding another beside it**, even when a sibling screen has two.

## Claim date goes with its host (tossed 2026-12-24)

I cleared a claim's date when its host's account was deleted, with two dao functions and a test. Tracing the readers in review showed that only the claims list reads the date, and only for a place that still has a host. I recommended the toss and the navigator agreed.

- **Trace who reads a stale value before fixing it.** Untidy data that nobody reads is a note, not a stash.

## An emptied comment goes with its last reply (tossed 2026-12-25)

A deleted comment is kept as "[deleted]" to hold its replies. I made the last reply take it along, up the thread and on account deletion, with some 60 changed lines in the dao and three tests. It worked, and the navigator called it overboard: a lone "[deleted]" in a thread is no issue.

- **Weigh the size of the fix against the harm.** Harmless leftovers, with no name or text in them, are a note and not a stash, even when a walk lists them as a finding.

## Each page has its own title (tossed 2026-12-25)

Pages reached from inside the site keep the last page's title. I had `viewPortal` title every route, in 19 files. The navigator called it a valiant effort at a real issue, but it waits on upstream decisions. The hash is `42a2e7b5f`, for a few weeks.

- **A `td:` note at the spot may mean the shape is undecided.** `viewPortal` said "set title, maybe not here". Raise a Moon Question before settling a design the navigator has left open, above all one that touches many files.

**Why:** the navigator found the exercise useful and wants it to inform decisions on later moon voyages.
**How to apply:** read this before stashing a fix; at a Sunrise review, add a short story for a stash that is reworked or tossed, with the rule it teaches. Related: [[moon-voyage]], [[tests-sparse-no-runs]].
