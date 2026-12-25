# Placeholders

Every stand-in word still reachable in the UI, surveyed on 2026-12-23 for the Placeholders bounty of the pre-deploy voyage. Each wants written content, a "coming soon" the navigator accepts, or to be hidden until it has some.

## Reachable on Launch Day

| Where | Today | Source | Recommendation |
|---|---|---|---|
| Front desk, Help tab: the tab that opens first | "yer help" | `frontDeskScreen.kt:21` | Write it, or open the desk on Feedback and hide Help |
| About, Roadmap tab | "yer roadmap" | `aboutShell.kt:40` | Write it, or hide the tab |
| An event page, Comments tab | "coming soon" | `eventBody.kt:58` | Hide the tab until event comments exist |
| Onboarding as Bard, Tech or Host (the Get Involved links on the home page) | "hello Onboarder!" | `onboardScreen.kt:31` | Hide the three links, or send them to the Connect pitch, which says "coming soon" for Tech and Host |
| Connect, Tech and Host | "Tech: content coming soon." | `connectShell.kt:53` | Acceptable as "coming soon" |
| The onboarding page's heading | "hello: Business" | `onboardScreen.kt:20`, `mainBody("hello: ", …)` | A real heading, such as "Host your venue" |
| The event scout's heading | "EventScout" | the event scout's `mainBody` | "Post an event" |
| The post forge's heading | "CreatePost" | the `mediaForge` view's `mainBody` | "Create a post" |
| The settings page's heading | "Config:walk_leaver" | `starConfigScreen.kt`, `mainBody("Config:", …)` | "Settings", or the username alone |

## Fallbacks and Hidden Pages

| Where | Today | Source |
|---|---|---|
| A portal screen with no view | "Coming soon: <screen>" | `viewPortal.kt:90`, `viewDashPortal.kt:43`, `viewStudioPortal.kt:14`, `viewLocationPortal.kt:49` |
| The event portal's bio and shows tabs | "yer bio", "yer shows" | `eventPortal.kt:45`, `:67`; no caller found, so likely unreachable |
| The sandbox route | "Yer Sandbox" | `editorSandbox.kt:25`; a dev route, worth hiding in production |
| The browser console, every page | "yer fps" | `wireFps.kt:8` |

The first table shows a fallback only through a bad link, and it reads as an honest "coming soon".

## Dev Data

The dev posts hold stand-ins too, such as "Yer title / Yer content" on The Federal Theatre in Denver Music Venues. The clean slate leaves them behind, unless the seeding carries them.

## Compose

`Placeholder.kt` ("<subject>, coming soon"), `renderLayout.kt:209` and `EventScreen.kt:59` are the app's own; the app is not in the launch.
