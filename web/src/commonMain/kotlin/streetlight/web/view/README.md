# Package streetlight.web.view

## Introduction

Views: compositions tied to a model, which build the DOM through the `koala.dom` packages and bind it to the state of the view models in `streetlight.web.model`. A part of a view that takes a model holding UI state lives here beside it; any other part is a component or layout. The common half holds the `Style` objects and stylesheets of views, which the server renders.

## Documentation

| Document | Covers |
|---|---|
| [`mvvm-style.md`](../../../../../../../docs/mvvm-style.md) | A guide to defining viewmodels and their state. |

## Dependencies

| Package | Provides |
|---|---|
| `koala.dom` | `ViewScope` and the view runtime |
| `koala.dom.component`, `koala.dom.layout` | Components and layouts built in the browser |
| `koala.modifier` | `modify`, and the classes and styles it applies to elements |
| `streetlight.web.model` | The state each view binds to, and the calls that change it |
| `streetlight.web.dom.component`, `streetlight.web.dom.layout` | The app's components and layouts built in the browser |
| `streetlight.web.layout`, `streetlight.web.shell` | Server-renderable layouts and the shells views adopt |
| `streetlight.model` | DTOs and routes |

## Layers

The UI has two layers.

| Layer | Package | Holds |
|---|---|---|
| Declarative UI | `streetlight.web.view` | What is rendered from state |
| View model | `streetlight.web.model` | The concept of the UI, its state, and communication with the API |

A view model knows nothing of HTML elements or how they render.

A view is not required to have a view model. `ViewScope` carries the API, and a view whose state is simple declares it and makes its API calls itself. A view gains a view model when its state or its API traffic outgrows that.

## View Functions

A view function is an extension on `ViewScope`, named for what it renders, in a file of the same name.

```kotlin
fun ViewScope.viewFeedbackHub()
```

`ViewScope` carries the `AppContainer`, so a view reaches a service with `app.get<T>()` rather than receiving it through its signature. A new service becomes available to every view at once, and a view's parameters are only what that view is about.

A context parameter is reserved for a value that is the context the view runs in, not what it is about.

| Context | Provided by |
|---|---|
| The signed-in `Star` | `starGate` and `starRouteBlock` |
| A view model, for a view or part that declares UI from it | A `context(model) { }` block where the model is built or reached |

A model reached through another, such as `model.imageEditor`, is provided by its own `context` block around the call. The rule for choosing a context parameter is in `docs/kotlin-style.md`.

```kotlin
context(model: Inbox, star: Star)
private fun ViewScope.chatList()

context(model.designer.theme) {
    themeForm()
}
```

A view rendered directly by a route has a second function taking `RouteScope`, named with a `Route` suffix. The route function calls the plain view function, so the view itself stays reachable from anywhere.

Every route function builds its view inside `routeBlock`, which scrolls a route other than the initial one to its remembered position once the content is built. A route that fetches nothing takes `NullContent`. On a screen with a shell, which is not fetched on the initial load, such a route supplies it directly, as `routeBlock<FooRoute, NullContent>({ NullContent })`. A view that reads the route declares it as a context parameter, which `routeBlock` provides.

```kotlin
fun RouteScope.viewFrontDeskRoute() {
    routeBlock<FrontDeskRoute, NullContent> {
        frontDeskScreen()
    }
}
```

Functions prefixed `wire` attach behavior to an element the server already rendered, rather than building their own subtree. They live in `streetlight.web.interop`.

## Scopes

`ViewScope` is the receiver throughout the package. `View` is its implementation and holds the tree: a view registers disposers with `onDispose`, and disposing a view disposes its children in reverse order.

| Scope | Lives until |
|---|---|
| `scope` | The view is disposed |
| `contentScope` | The view's content is cleared or replaced |

Work that rebuilds with the content belongs in `contentScope`. Work that must survive a content rebuild belongs in `scope`. `launchEffect` uses the first and `launchViewEffect` the second.

A view model constructed inside a view is given `contentScope`, so its coroutines end when the content it serves is replaced.

## Action Layouts

An `actionSection` and an `actionCard` head their content with an `actionHeading`, a row of an icon, a heading and actions. Each takes the heading's `HeadingLevel`, a section `H3` and a card `H5` unless stated. The level sets the height of the row, near the height of its text, and what leads the row before the heading, its icon or its `leadIcon`, fills that height rather than stating a size of its own. The `icons` at the row's end keep the default size of an icon at every level.

A row and the `actionCard` it grows into each take `expand(cardExpandKey(key))` in their modifiers, the card as the expander, and its heading and icon travel inside it.

An action is a `MenuAction`, shown by its label, since a label is clearer than an icon. An `IconAction` is kept for the few icons as clear as a label, such as a cross that closes or an arrow that goes back. It carries an `ariaLabel` in place of a label, and is not a `MenuOption`, since each entry of a menu is labeled. An `actionSection`, `actionCard` and `actionRow` take them as `icons`, shown after the labeled actions. An action heading takes one more as its `leadIcon`, before the heading, and one as its `trailIcon`, at the row's end, each as tall as the row.

The two are kept for navigation, and the arrow and its place say which kind. An `actionSection` with `onBack` is the first item of a layout, and its left arrow, leading the row, goes back to where the viewer came from. An `actionCard` with `onBack` is the alternate focus of a layout, shown in place of its overview, and its up arrow, ending the row, releases the focus. The card's left stays free for an icon of its own, such as a track's. `trackFocus` and the mix's `sectionFocus` are the examples.

A section whose content opens with tabs is a `topSection`: a small heading centered between a back arrow over a guilloche field and one `IconAction`, with no rule beneath, since the tabs' own row divides it from its content. Its heading is kept slight so that what the tabs hold carries the hierarchy of headings.

## Wizards

A wizard walks the viewer through making something, one stage at a time, in a frame of its own: a head with the subject's title and a rail of the stages, the stage, and a foot holding Back and the primary action, which always names the next step. The action that opens a wizard is a button modified with `Gold`, with `SvgFile.Wand` as its flair.

A choice the viewer turns on or off is a check chip rather than a switch: a check when on, a cross when off, its width the same either way.

## Rendering State

`flowBlock` renders a value as HTML. It takes a `Tap` or a `Flow`, and its block is rebuilt as a child view whenever the value changes. The previous child view is disposed first.

A state parameter is a `Tap` for a read and a `MutableTap` for a read and write. A `Tap` is a lens onto another `Tap` or onto a `Store`, and a `Store` wraps a `StateFlow`. These types are declared in `kampfire.model`.

## Screens and Routes

`Screen` is an enum in `streetlight.model.ui`. Each entry holds a `RouteParse` that turns a URL into a `StreetlightRoute`, and an optional path root taken from the entry name when absent. A `StaticParse` or `SlugParse` block has the query's `Parameters` as its receiver, so a route reads a query value as `StaticParse { HomeRoute(readFeedType()) }`.

A route is an object while it has no parameters, and a data class once it has any. A route whose page holds a feed with more than one type is a `FeedRoute`: its `feed` names the type chosen, written to its path as the `feed` query parameter and left out for the default, so choosing a type navigates and the backstack holds each choice. Its content endpoint takes the type, and the server's render reads it from the query. The route dock treats a feed route as its `defaultFeedRoute`, so the dock's route stays marked whichever feed it shows.

Portal keeps a screen's view across a change to a route with the same `screenKey`, which is the route itself by default, and rebuilds it on any other change or a refresh. Going to the route already shown counts as a refresh. A feed route's key is its `defaultFeedRoute`, so its view stays, and the view follows the new feed with `followFeedRoute`, which reads the route's content again and rebuilds the section below its type menu. The menu stays, so its change of type can transition. Every Earth route shares `Screen.Earth` as its key, since the Earth view handles each of its routes itself. A view that keeps itself across routes so its content can transition, as the music studio does between its songs, collects `portal.routeFlowOf` into its model and renders the model's state in a `Transitioner` `flowBlock`.

A screen whose tabs are addressable declares a `FooTab` enum in `streetlight.model.ui`, each entry `Labeled` and holding its `svg`. The route carries `tab: FooTab?`, written as the `tab` query parameter with `ordinalParamOf` and left out for the default, and fixes its `screenKey` so a change of tab keeps the view. The view's tabs take `paramKey = FooRoute.tabParam.key` and build one tab per entry with a `when` over it. `StarConfigRoute` and `StarDashRoute` are the examples.

## Subroutes

A screen that holds many routes declares them as a sealed interface implementing `SubRoute` of itself. Each route names its `parent`, `null` for the index, and all share the screen as their `screenKey`. The screen parses them with a `PathParse` and its view hands them to `subrouter`, whose content is a `when` over the routes. A route that edits a record carries its id, `null` for a new one. `SandboxRoute` is the example.

```kotlin
sealed interface SandboxRoute: StreetlightRoute, SubRoute<SandboxRoute> {
    override val screen get() = Screen.Sandbox
    override val screenKey: Any get() = Screen.Sandbox
    override val parent: SandboxRoute? get() = SandboxIndexRoute
}
```

`Portal` (`koala.model`) holds the current route as `PortalState`. It builds the route from the address bar on load and on browser navigation, and it intercepts clicks on local anchors. Code that holds a reference to `Portal` navigates with `Portal.go(route)`. With `appendToBackstack = false`, the route takes the place of the current one in the backstack and in the browser's history.

`viewPortal` is a `flowBlock` over `Portal.screenState`. It renders the selected `Screen` inside a `RouteScope` built from the current `PortalState`, branching on the screen's `AppSection` (`streetlight.web.model`) to the portal of that section. Each section portal maps its screens to their route functions in a single `when`. A screen with no branch falls to the catch-all rather than failing.

| Section | Holds | Portal |
|---|---|---|
| `Core` | Viewing content | `viewCorePortal`, in the main bundle |
| `Dash` | Sharing and configuring content | `viewDashPortal`, in its own chunk |
| `Studio` | Making music: editing songs and recording them | `viewStudioPortal`, in its own chunk |

To add a screen: declare the `Screen` entry and its route, write the screen function `fooScreen` and the route function `viewFooRoute` that builds it, add the screen to its section in `toAppSection`, then add the branch in that section's portal.

A route whose view reads content has a branch in `AppContentFetcher`. The content type implements `RouteContent`, which `AppContentFetcher` and `routeBlock` both require, whether it is a `FooContent` or a record such as `City`.

## Lazy Chunks

Code reached only through a `@Lazy` `LazyFunction` is delivered in its own chunk, loaded the first time it is called. `lazyRoute` builds a route view from one, once its chunk has loaded.

| Rule | Detail |
|---|---|
| One `@Lazy` val per file | The file is named `lazyFoo.kt` and holds nothing else. Each lazy val in a file loads the whole file's chunk |
| No direct reference | Code in the main bundle never references a declaration in a file the lazy val reaches, or that file joins the main bundle |
| Section portal in its own file | Each section portal, such as `viewDashPortal`, is reached only through its lazy val, such as `lazyDash` |

```kotlin
@Lazy
val lazyDash = LazyFunction<RouteScope.() -> Unit> {
    { viewDashPortal() }
}
```

A chunk is worth splitting when its own code is large beside what it uses from the main bundle. Each main bundle declaration a chunk uses costs the main bundle size in production.

## Shell Views

A screen that the server renders on the initial load has a shell in `streetlight.web.shell`. Its view is built from the shell.

```kotlin
fun ViewScope.fooScreen(content: FooContent) {
    shellBox {
        fooShell(content)
    }

    document.setTitle(FooRoute)
    applyTheme(null)
}

fun RouteScope.viewFooRoute() {
    routeBlock<FooRoute, FooContent>(FooShell.IslandId) { content ->
        fooScreen(content)
    }
}
```

`shellBox` adopts the server-rendered shell when it is present and builds the shell in the browser when it is not. The view builds no elements of its own.

A shell view is wired through these parts.

| Part | Location |
|---|---|
| `Api.Content.Foo` endpoint | `streetlight.model.Api` |
| `readFooContent` | `streetlight.server.model`, and bound in `serveContent` |
| `readFooContent` on `ContentClient` | `streetlight.web.io` |
| `is FooRoute` branch | `AppContentFetcher` |
| `Screen.Foo` with `hasShell = true` | `streetlight.model.ui.Screen` |
| `Screen.Foo` branch | `viewPortal` |

A shell view with a map uses `shellBoxWithMap` and sets the marker points from the content.

## Page Body

A routed view without a shell builds its page with `mainBody`, passing its file name, the same way a shell does in [`streetlight.web.shell`](../shell/README.md).

```kotlin
fun ViewScope.fooScreen() {
    mainBody("fooScreen.kt") {
        pageHeader("Foo", "a subtitle", SiteImage.Foo)
        // body
    }
}
```

A view that configures or creates a record, named `fooConfigScreen` or `fooScoutScreen`, builds its page with `mainBody` instead. Its two-tone `topBar` takes the place of the app header and links home, and the view shows no `topLogo` and no heading of its own that names the page.

```kotlin
configBody("Foo", "Config", "fooConfigScreen.kt") {
    configHeading(foo.name, foo.route)
    // body
}
```

The body opens with `configHeading`, naming the record the view configures and linking to its page. A scout names the galaxy it posts to. A view with no record, such as the site config, has no heading.

The two title parts render as one word, `titleFirst` in `AccentFg` and `titleSecond` in `PrimaryFg`.

`mainBody` and `mainBody` differ only in their header. Both are built on `pageBody`, which holds the shape they share. A new kind of body is built on `pageBody` too.

Screens outside the base layout, such as the sandbox, inbox and earth, use neither.

## Delivering UI Messages

Two messengers deliver text to the user. Both implement `Messenger`, so a view model takes either without knowing which it holds.

| Messenger | Holds | Appears |
|---|---|---|
| `MessageStore` | One `UIMessage?`, replaced on each delivery | Wherever the view places its `messageBox` |
| `Toaster` | A list of messages, each expiring on its own | The global toast area |

Prefer a `MessageStore` when the view has room beside the control the user is operating and the declarative UI is within reach. A message next to the button that caused it needs nothing to explain what it refers to.

Reach for the `Toaster` when there is no room beside the control, or when the message reports work the user did not just start.

### The Two Beats

An interaction that reaches the server delivers twice.

| Beat | Says | Delivered by |
|---|---|---|
| First | The interaction had an effect | `messenger.deliverSending()` |
| Second | This was the result | `toDataOr(messenger, defaultOkMessage)` |

`toDataOr` covers both sides of the second beat. On `Ok` it delivers the outcome's own message, or `defaultOkMessage` when the outcome carries none. On `Problem` it delivers the problem message. A flow that wants no success text still reports a failure, so an interaction is never silent about a problem.

Both beats go to the same messenger. A `MessageStore` holds one message, so the second replaces the first in place and the user reads a single slot from "Sending..." to its result.

An interaction whose effect is invisible needs the second beat most. Feedback submitted privately does not appear in the public feed, and without a message the user has no way to tell a successful send from a silent failure.

### Wiring

The view owns the `MessageStore`. It creates one, passes it to `formSubmit` so the box is rendered next to the button, and hands the same instance to the view model when the work happens there.

```kotlin
val messenger = MessageStore()
formSubmit("Send", { model.sendFeedback(messenger) }, messenger)
```

A view model receives the store as a `Messenger` parameter rather than holding one of its own. The view then decides where a message appears and the view model decides only what it says.

## Route Dock

The route dock is a menu that floats above content near the bottom of the viewport. It shows the `StableDock`, or the `FocusDock` of a route that has one, such as a galaxy's feed and map, on the primary glass. While a route has a focus, a tray at the left switches between the two; a new focus shows its own dock first. The stable route marked is the last one visited, as a tab bar marks its tab, and a focus route is marked while it is the route now.

## Entry Point and Structure

`main()` is invoked by webpack bundle and calls viewApp.

```kotlin
fun main() {
    console.log("loading streetlight")
    viewApp()
}
```

`viewApp()` invokes `viewPortal()` and connects functionality to dom elements.

| View | Role |
|---|---|
| [`viewApp`](../../../../../jsMain/kotlin/streetlight/web/view/viewApp.kt) | The root view: the portal, the overlay and the wired menus |
| [`viewPortal`](../../../../../jsMain/kotlin/streetlight/web/view/viewPortal.kt) | The view of the current screen |
| [`viewRouteDock, wireRouteDock`](../../../../../jsMain/kotlin/streetlight/web/view/viewRouteDock.kt) | The route dock |

### Stylesheets

| Stylesheet | Role |
|---|---|
| [`EarthStyle`](EarthStyle.kt) | The map screens |
| [`ConnectStyle`](ConnectStyle.kt) | The connect page's panels |
| [`InboxStyle`](InboxStyle.kt) | The inbox |
| [`LayoutBuilderStyle`](LayoutBuilderStyle.kt) | The layout builder |
| [`RouteDockStyle`](RouteDockCss.kt) | The route dock |
| [`CommentClass`](TalkLogCss.kt) | The talk log |

## Note Editors

A notation's notes are edited on a canvas by a variant of `NoteEditor`, each in its own file: `melodyEditor.kt`, `chordEditor.kt` and `polyEditor.kt`. The variant is chosen where the editor is called, so no shared function branches on it. What every variant shares takes a `NoteEditor` or a `NoteCanvas` and lives in `noteEditor.kt` and `noteCanvas.kt`. A `NoteCanvas` places notes in rows, and each variant's factory maps a note to its row: a melody's or passage's by key, a chord's by lane. A tool an editor's toolbar opens in a popover, such as the chord menu or the listener, keeps its state in a model built with the editor, so closing the popover loses nothing.

## Known Issues

The melody editor's canvas shows the octave up from the tonic and its notes, with one key to spare on each side, so a note placed with the AddNote tool reaches one key past them, and each placement widens the range by one. A placement further out takes several in a row.

The post forge offers `MediaType.Link`, but `mediaForm` shows a field of its own only for `Audio`, so a link post has nowhere to put its `url`.
