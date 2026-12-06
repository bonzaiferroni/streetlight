# Wizard Lab Notes

## 2026-12-05

- **Root crossfade vs in place:** the lab first crossfaded the root, which hid stretched snapshots. With koala's rule ported (old root hidden, new root still), every flaw in a named group shows, which is the honest test.
- **Stretched frames:** a frame whose height changes, with its images filling the group, drew the rail twice. `Presto.Card`'s natural-size images fixed it.
- **Expand over translucent fills:** findings as `Presto.Expand` showed the old row through the new card for the whole morph. Unfold, with the fill on the group and a staged crossfade, replaced it.
- **Popover into frame:** the popover's buttons stretched across the growing frame. The launcher keeps its size at the center, and its old image leaves in 90ms.
- **Close:** the add button, filling the shrinking frame, drew a giant plus. Kept at its size, the frame folds onto it.
- **Picks:** a pick inside a view transition flickered every card the unfold touched. Picks now change in place.
- **Text that changes size:** the title from the review's head to the music's head double-imaged at two sizes; `Presto.Travel` scales it instead. From the name field it keeps the crossfade, since the field's box is far wider than the title.
- **Capturing frames:** Playwright's screenshot `style` and `mask` inject a style, and hiding a named element mid-transition changes the page; either left only the end state in every frame. The lab panel is hidden before a transition starts.
- **Firefox 151** supports transition types and `view-transition-class`, not nested groups, which the lab does not use.
