# Web Parity

Ideas and presentation forged on the compose ship that the web wants to adopt.

- **Message icons.** A message shows the icon of its type beside its text: `Info`, `CircleCheck` for success, `AlertTriangle` for an error, and `Loader.animated` while working. Compose: `MessageCard`.
- **Top bar background.** The top bar's background fades away as the page scrolls down beneath it. Compose: `TopBarHost`, fed by each `TopBarMount`'s scroll.
- **MarkerMap as a submodel.** `GeoMap` no longer holds one marker map shared between routes; each route's model holds its own `MarkerMap`, so a route's markers are its own. Compose: `MarkerMap`, held by models such as `LocationScout`.
- **Action section in a form.** An action section in a form sits in an outlined card, its heading styled as a form section's. Web's `actionCard` uses a plain card and `heading5`. Compose: `ActionSectionCard`.
- **Pill text fields with icons.** A text field is a pill, its small icon a unit from its start naming what it holds, the text two units in. Compose: `TextField`, `SearchField`.
- **Theme save message.** Saving the default theme confirms with a message beside the save button; web's `viewSiteConfig` passes a `MessageStore` to `formSubmit` but never delivers to it. Compose: `AppConfigView`'s default theme tab.
