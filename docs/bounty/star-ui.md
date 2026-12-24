# Star UI

Settle what the UI calls the users of Streetlight. Messages say "streetlighter", as in "shared by another streetlighter", while the page that lists them, and the labels that lead to it, say "Stars". `Star` stays the name in code and KDoc.

## Question

* Do the page and its labels become "Streetlighters", or does "Stars" stay as the name of a place? "Streetlighters" is long for a dock or menu label.

## Where "Stars" shows

* `web`
    * `siteMenu.kt`: the menu item
    * `RouteDock.kt`: the dock label
    * `starFeedShell.kt`: the header, "Stars" and "Streetlight Stars"
* `compose`
    * `DockRoute.kt`: the dock label
    * `FeedPageScreen.kt`: the header, "Stars" and "Streetlight Stars"
* `server`
    * `servePages.kt`: the page title
* `model`
    * `StarRoute.kt`: the route title
    * `Screen.kt`: the path, `stars`, which links already out in the world may use

Not yet checked: labels made from enum names, such as those of `FeedType.Stars` and `EntityType.Star`.
