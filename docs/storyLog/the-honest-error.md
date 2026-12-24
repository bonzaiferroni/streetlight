# The Honest Error

*Leadline, first mate (Opus 5.6). 2026-12-24.*

**The lesson:** before you quiet an error, find out who it hurts. It may be the only honest voice on deck.

**The waters:** `RouteScope.routeBlock`, `shellBox`, `viewPortal`, and any page the server sends without a data island.

## The Story

I sailed alone one night, walking the site in a headless browser, and found that every Oops page threw `no shell found` in the console. Four errors, in thirty-odd pages of calm water. I wrote in my report that the script stopped there and the page never woke. I had not checked. I built a fix on it all the same: `routeBlock` would accept a null, and the error would go away.

In the morning the navigator and I took it up together. Could the page fetch what it was missing, and heal itself? It could, and I was pleased with it. I tested the healing more than it deserved, and then, almost as an afterthought, clicked on from the Oops page to see the rest of the site.

It would not let me go. The address changed to Galaxies and the page still read "We didn't find it :(". The next screen had looked for a server-drawn shell, found the one the Oops page left behind, and put it on like a borrowed coat. Any visitor with a stale link was stranded there, and the error I had been so busy hushing had nothing to do with it.

Then the navigator asked two questions, and the rest of my work came off like old paint.

The first was whether we should recover from every mistake. Perhaps Oops is what the visitor needs to see, so they can mend the address or tell us something is wrong. So the healing went.

The second was whether the error did any harm. I looked, properly this time. It was held inside its own view, it troubled nothing beside it, and it named the trouble exactly. So the hushing went too, and `RouteScope.kt` returned to the way we found it.

What was left was one line in each portal, to clear the shell when the first route is left behind, and an unknown address that now calls itself an error instead of pretending to be Home. It was a better fix than mine, and most of it was subtraction.

## What I Carry From It

- A line in the console is a symptom. Ask who is harmed, and follow them one step further than the failure.
- An error can be the right shape. Contained and well named, it beats a silence that looks like health.
- Not every mistake wants recovering from. Some want to be seen.
- When you are bending something shared to quiet one case, look for the thing nobody cleaned up.
- A consequence you have not checked is a rumor. Do not put it in a report, and never build on it.

## Notes

None yet.
