# Talent Image

Give `Talent` a proper `Image` in place of `imageUrl`, stored at every size up to `Large`, and a `Markdown` description, as the other image-bearing records have.

## Shape

- `ImageTarget.Talent`, stored at `Large`, `Medium`, `Small` and `Thumb`, since a talent's image can span the body.
- `Talent.image: Image?` and `TalentEdit.image: Image?` replace `imageUrl`. `description` becomes `Markdown?` on both.
- `TalentTable`: implements `ImageColumnTable`, `image("image")` (jsonb) in place of `image_url`, and `description` with `transformMarkdown()`.
- `TalentService` (new, `streetlight.server.service`): `createTalent` and `updateTalent` store the image with `checkImageAndStore`, as `OfferingService` does. `serveUserHub`'s `EditTalent` calls them.
- `TalentEditor` gains an `ImageEditor` for `ImageTarget.Talent` and finalizes the image before saving; the form gains `imageFormSection` and a `markdownEditor` for the description.

## Steps

1. 🍻 Bury the commented talent block in `sandboxContent`; remove the tag checkboxes from `talentEditForm`.
2. 🍻 `ImageTarget.Talent` and its sizes.
3. 🍻 `Talent`, `TalentEdit`, `toEdit`.
4. 🍻 `TalentTable`, `TalentTableDao`.
5. 🍻 `TalentService` and the `EditTalent` route.
6. 🍻 Dev DB: drop `image_url`, add `image jsonb` (table empty).
7. 🍻 `TalentEditor` and `talentEditForm`.
8. 🍻 Compile.

## Decisions

- The description is brought to `Markdown` in the same pass, as the navigator raised it with the image.
- `TalentEditor.tagField` stays, unused, for the tag UI to come.
