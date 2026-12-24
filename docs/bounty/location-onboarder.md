# Location Onboarder

Onboard a location's owner from `OnboardRoute`: find their location in Streetlight or OpenStreetMap, edit its details, claim it as host, design its page, and set how the crawler reads its events. The parse stage is mapped in `docs/bounty/parse-onboarder.md`.

## Done

- `LocationOnboarder` (`web.model`) holds `results: List<LocationEdit>`, `isOSM` and `focus: Any?` in its state. It takes the star's `username`. The match hosts are a private property, since nothing renders them.
- The focus runs the flow: `null` (looking for hosted locations), `HostedLocations`, `NullLocation` (the search), `LocationEdit` (the form), `LocationConfigContent` (the design), `ParseModeFocus`, `FinishedStage(location)`.
- `init` only reads the hosted configs (`Api.Locations.ReadHostedConfigs`): none sets `NullLocation`, any sets `HostedLocations`. Picking one calls `resumeHosted`, which opens the first unfinished stage: the design while `design` is null, the parse stage while `parseMode` is null, otherwise `FinishedStage`.
- The search stage opens with text saying it is for owners or those with their permission. Its name, address and city are local state in `locationSearch`, debounced 500 ms, calling `searchLocations(name, address, city)` through `Api.Locations.Match` (name or address contains, ignoring case; the address goes through `expandAddress` first, as saves do, so "Main St" finds "Main Street"; a city narrows the match, see `onboarder-city-field.md`). Matches become `LocationEdit`s so they share the list with OpenStreetMap places. "Not listed? Search OpenStreetMap" (Zen) calls `searchOSM(name, address, city)`. One search job runs at a time.
- `selectLocation` refuses a match another star hosts ("… already has a host on Streetlight."), otherwise loads the edit into the `LocationEditor` and focuses it.
- `selectorBlock` (koala) gained an overload taking `onSelect: (Item) -> Unit`, holding its own selection and calling it only on a select; the base still takes a `MutableTap`.
- `searchItem` in `LocationScoutForm.kt` is shared by the scout and the onboarder.
- The form stage is `locationEditFormBody`, `locationHostForm` and "Next" in `BodyStyle.MainColumn`. `submitLocation` refuses to continue unless `isHost` is checked, then saves and focuses the config content.
- `designOnboarder` holds a local `DesignEditor` with theme and layout tabs. `submitDesign` saves the design, an empty `PageDesign` when nothing changed so a resume moves past the designer, and moves to the parse stage. The other editors keep a null design, for their lighter DTOs.
- `LocationEdit.isHost`, bound by `LocationEditor.isHostField`. The DAO passes `callerId` as `hostId` to `createLocation` and `updateLocation` when it is true.
- Host guards: `ReadConfigContent`, `UpdateConfig`, `ReadGatherStatus` and `UpdateParseConfig` match `hostId` unless the caller is an admin (`Identity.hostIdOrNull`), and no row is `HttpProblem.NotAuthorized`. `UpdateLocation` lets an admin through on any location. `CheckSubdomain` and `UpdateSubdomain` let the host through (`LocationTableDao.isHost`); subdomains are otherwise uncharted.
- `FinishedStage` says the location is ready, with "view location" (its page) and "go to dashboard".
- The website reader (`Api.Locations.ParseLocation`, `LocationEditor.readWebsite`, the Website card) is removed; the crawler took over its work.

## Upcoming

Dashboard work (releasing a host, the gather status and parse config) moved to `docs/bounty/dashboard.md`.

Reefs:
- The address match misses an omitted direction: "100 Main St" won't find "100 East Main Street", since the expanded input must appear whole in the stored address. Only the name match catches it.
- Claiming an unhosted location works on the honor system: any member can, by checking the box. Accepted until it causes trouble.

Barnacles:
- The focus pattern is not in the view doc, held while it is an experiment.
- Tests for `Match`, `ReadHostedConfigs`, `ReadGatherStatus`, `UpdateParseConfig` and the host guards.
- A final pass on this document and `parse-onboarder.md`, and their move to `docs/bounty/`.
