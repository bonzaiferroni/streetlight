# Event Scout

Long bounty. `EventScoutScreen` and `EventScout`, after the web's `viewEventScout`, sharing the location search with `LocationScout` through a `LocationFinder` submodel.

## Shape

- `LocationFinder`: a submodel holding the query, city, found locations, the OpenStreetMap search, `queryMessage`, `mapMessage` and its `MarkerMap`. It hands what the star picks or starts to its owner's `onFind`. `LocationFinderForm` is its form.
- `LocationScout` holds a finder, `focus` its `onFind`.
- `EventScout` holds a finder, a `LocationEditor` and an `EventEditor`. Its focus runs location search, location edit, event search, event edit, review, as the web's stages. The header shows the web's heading stages: find a location, add an event, post.
- Posting follows the web's: save the event when new, post it to the galaxy, then go on by `EventPostMode`.

## Placeholders

- **Event edit form.** The web's `EventEditForm` (dates, times, cost, links, image, parsing from a url) wants its own bounty. `EventEditor` holds the edit, its title, validity and saving.
- **Event search results.** The web's event search never fills `queryEvents`, so it lists nothing. Compose shows the query and Create, with a placeholder for the results.
- **Lead form.** The admin's lead form, absent from the compose `LocationScout` too.

## Steps

1. `LocationFinder` model; `LocationScout` onto it.
2. `LocationFinderForm` in its own file.
3. `EventEditor` model.
4. `EventPostMode` in `AppSettings`.
5. `EventScout` model and Koin.
6. `EventScoutView` stages; `PostRow` for an event.
7. Docs, web gremlins.
8. Compile.

## Decisions

- The stage header shows the web's heading stages; the focus picks the form. `EventScoutFocus`: `LocationEdit`, `EventSearch`, `EventEdit`, `Review`, each past the location search carrying its `Location`.
- `Review` holds only a new event; a chosen event comes with the event search results.
- Location edit "Next" saves the location, as the web's `submitLocation`.
- Each stage has a way back, as the compose `LocationScout`'s do; the web's event scout has none.
- `EventPostMode` in `AppSettings`, defaulting to `Return`, as the web's.
- Compose gains `kotlinx-datetime` (already in the catalog, used by `:model`) for the device's time zone.
- On post, the scout swaps itself for the galaxy or home, as `LocationScout`.

## Progress

1. 🍻 `LocationFinder`; `LocationScout` onto it.
2. 🍻 `LocationFinderForm.kt`.
3. 🍻 `EventEditor`: edit, title, validity, saving.
4. 🍻 `EventPostMode`.
5. 🍻 `EventScout`, Koin.
6. 🍻 `EventScoutView`; `PostRow` for an event.
7. 🍻 Docs; web gremlin logged.
8. 🍻 Compiles (`:compose:compileKotlinJvm`).
