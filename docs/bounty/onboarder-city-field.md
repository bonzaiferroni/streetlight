# Onboarder City Field

Add a city field to the onboarder's location search (`locationSearch`), beside name and address, used by both the Streetlight match and the OpenStreetMap search.

## Shape

- `Api.Locations.Match` gains `city = stringOrNullParamOf("city")`.
- `LocationTableDao.matchLocations(name, address, city)` reads `LocationTable.city` (the synced city name).
- `LocationClient.matchLocations` and `TestLocationClient` take `city`.
- `LocationOnboarder.searchLocations(name, address, city)` and `searchOSM(name, address, city)`.
- `locationSearch`: a local `cityState`, a "city" text field after address, joined into the debounced search.

## Steps

1. 🍻 Model: `Match.city`.
2. 🍻 Server: route and DAO.
3. 🍻 Web: client, test client, `LocationOnboarder`, `locationSearch`.
4. 🍻 Compile: `:web:compileKotlinJs`, `:web:compileTestKotlinJs`, `:server:compileKotlin`.

## Decisions

- The city narrows the name-or-address match (AND), matched as contains, ignoring case.
- A city alone runs no search; it waits for a name or address.
- OpenStreetMap: the city joins the query after the address.
- `Tap.combine` takes two taps, so the city is chained in with a second `combine`.
