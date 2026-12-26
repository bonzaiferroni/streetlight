# Data Export

A way for an account to download everything it has given us. To come after the launch. The navigator confirmed on 2026-12-26 that we intend to support it.

## The promise

- `doc-promises.md` records it from the privacy policy: "a way for you to download all of your data or remove it entirely". Those words left the policy in `47e3bd3c5`, so it no longer promises a download. The policy says nothing of it until it is in place. The section "Your choices" was left out of the policy on 2026-12-26, and could return with this.
- The policy still says "We provide functionality to help you keep track of what information you share", in its introduction.

## At hand

- Nothing exports an account's data today. The studio's exports are of music, from the browser.
- Most of it hangs from `star_id` or `host_id` in `server/.../db/tables`:

| Kind | Tables |
|---|---|
| Account | `Star` (profile, email, payment handles, design), `Device`, `Session` |
| Shared | `Post`, `Comment`, `Media`, `Event` and `Location` (as host, or as scout), `Galaxy`, `GalaxyHost`, `Image`, `Audio`, `Song`, `Rendition`, `Skill`, `Performer`, `Offering` |
| Private | `Message`, `ChatStar`, `Feedback`, `Bug`, `Lead`, `Task` |
| Activity | the lights of `EntityStarTable.kt`, `PostMark`, `Flag`, `EditLog` |
| Trade | `Seller`, `Customer`, `Payment` |

- Images and audio are files in S3, by the urls in their rows.
- The studio keeps its music in the browser (`StudioDb`), so the server cannot export it.
- Secrets stay out: password hashes, `guestToken`, sessions' token hashes and `AuthToken`.

## Questions

1. Which format? Recommendation: a zip with one JSON file per kind, and the images and audio beside them.
2. Does it hold messages others sent to the account? Recommendation: yes, with the sender's username.
3. Made on request, or prepared and announced? Recommendation: on request, rate limited, until size proves otherwise.
4. May a guest export? Recommendation: yes.
