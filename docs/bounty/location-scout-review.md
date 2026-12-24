# Location Scout: Review Stage

Long bounty. The review stage of the compose `LocationScout`, after the web's `viewLocationScout` Review branch.

## Web Shape

- Shows the chosen `Location` as a `feedRow`, or the new edit as a `postRow` preview (a `CustomEntity` with `locationDetailsOf` cells, posted by the star just now).
- Below it, right-aligned: a `dropMenu` of `LocationPostMode` (from `SiteConfig`), then `formSubmit` "Post" with back "Edit".
- `post()`: saves the edit when new, posts it to the galaxy when there is one, then either resets to the search ("Posted! Ready for the next one.") or returns to the galaxy/home.

## Steps

1. `LocationScout`: `post()`, post mode, posting state and message.
2. Post mode setting and its chooser.
3. Preview of a new location's row.
4. `LocationReviewStage` replaces `ReviewPlaceholder`.
5. Package docs.
6. Compile.

## Questions

1. **FeedRow details.** Compose `FeedRow` reads details from `entity.toDetails(feed)`; the preview needs `locationDetailsOf(...)`. Add `details: List<EntityDetail> = entity.toDetails(feed)` to `FeedRow`, the web's `cells`. *Recommend: yes.*
2. **Post mode chooser.** Compose has no `dropMenu`. Hold `LocationPostMode` in `AppSettings`, chosen with a new `DropMenu` on `Popover`, generic over an enum's labels. *Recommend: yes.*
3. **Return.** The web goes to the galaxy or home. Compose has a back stack. *Recommend: `portal.back()`.*
4. **Success message.** Compose has no toaster. *Recommend: a reset puts "Posted! Ready for the next one." in the query message, shown on the search; a return shows nothing, since we leave.*
5. **Picked image in the preview.** A picked image is uploaded only on save, and `CustomEntity.image` can't hold bytes. *Recommend: preview without the picked image for now.*

## Decisions

- Q1: `CustomEntity` as on the web, with `FeedRow` gaining `details` (the web's `cells`), since `CustomEntity.toDetails()` gives only its sublabel.
- Q2: `DropMenu` on `Popover`: a Zen button with the current label and a chevron, options as Zen buttons, the chosen one checked; an enum overload over `Labeled`.
- Q3: Goes on to the galaxy or home as the web does, by `portal.swap`, not `open`: the scout's view model outlives the web's, and would open the route again on return.
- Q4: No success message; next bounty.
- Q5: No picked-image preview yet; see below.
- `LocationPostMode` lives in `AppSettings`, defaulting to `Return` as the web's `SiteConfig`. It does not persist across launches.
- The review row follows the viewer's feed mode, as the web's does.

## Progress

1. 🍻 `LocationScout`: `post()`, `reset()`, post mode, post message, `isPosted`.
2. 🍻 `LocationPostMode` in `AppSettings`; `DropMenu`.
3. 🍻 `PostRow`; `FeedRow` `details`.
4. 🍻 `LocationReviewStage`.
5. 🍻 Docs.
6. 🍻 Compiles (`:compose:compileKotlinJvm`).

## Next Bounty

- Success message after a post (toaster or its compose cousin).
- Picked-image preview: Coil takes a `ByteArray` as a model, so the bytes are within reach, but `FeedRow`'s thumbnail reads `entity.image`, an `Image` by url. It wants a way to hand the row a model in place of the entity's image.
