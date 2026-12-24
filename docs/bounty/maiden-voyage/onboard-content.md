# Onboard Content

The content that beckons each role on the connect page, and the onboarding it leads to. The pitches deserve their own focus, and the navigator and Leadline write them together.

The roles are Business, Bard, Tech and Host. Their intent is documented under Connect Roles in `web/src/commonMain/kotlin/streetlight/web/shell/README.md`. Read it first.

## Where It Stands

| Role | Web pitch | Compose pitch | Onboarding (`onboardScreen`) |
|---|---|---|---|
| Business | Full, `connectBusiness` | Full, `ConnectBusiness` | `locationOnboarder` |
| Bard | Short, `connectBard`, speaks only of music | Coming soon | Placeholder |
| Tech | Coming soon | Coming soon | Placeholder |
| Host | Coming soon | Coming soon | Placeholder |

## Direction

- The connect page makes each role clear, so the picker needs no line beneath its labels.
- **Bard**: widen the pitch from music to performance of every kind. The guitar stays on the picker, and `connectShell` is where the role expands beyond it.
- **Tech**: cast a wide net over people comfortable with technology, not only developers. Three paths to speak to: the technical side of event production, open source collaboration, and services for less technical members of the community getting up and running with Streetlight. The last answers the Business "get support" path, which promises a web developer from their area.
- **Business and Host**: a venue owner may pick either. Both lead to the right place, perhaps with a different sight or two along the way.
- A person can switch roles at any stage, so each stage needs a way to do it.
- The wide net comes first, and the more focused paths become clear as a person continues.

## Steps

1. Bard pitch.
2. Tech pitch.
3. Host pitch.
4. Business pitch, reviewed against the role.
5. Onboarding for Bard, Tech and Host.
6. Switching roles during onboarding.
7. The compose pitches, once the web's are settled.

The order is a suggestion. The navigator picks the heading.

## Later

- A better icon for Tech. `Code` says developer only. `Tools` was tried and set aside.
- `OfferingTag` still holds `Developer` and `Performer`, stored by name in the database. Offerings will want to absorb the ideas of the roles, considered in turn.
- The Business "get support" button leads to the home page, until it has a destination of its own.

## Related

- `connect-route.md`: the connect page. Its last step, content per audience, is taken up here.
- `onboard-route.md`: the onboarding route.
- `location-onboarder.md`, `parse-onboarder.md`: the Business onboarding.
