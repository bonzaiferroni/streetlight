# Dashboard

Work for the star's dashboard (`StarDashRoute`), gathered from the onboarder bounties.

## Upcoming

- The gather status and parse config for the host's locations: what the crawler gathers (`Api.Locations.ReadGatherStatus`) and the events url and `ParseMode` (`Api.Locations.UpdateParseConfig`), as `parseOnboarder` shows them during onboarding.
- Releasing a host: the host box only lives in the onboarder, which requires it, and `updateLocation` writes `hostId` only when given, so nothing can release a location. It wants its own handling.
