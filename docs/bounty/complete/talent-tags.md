# Talent Tags

Convert `Talent.talentType` to `tags: List<TalentTag>`, stored like the other tag enums.

## Shape

- `TalentTag` is `TalentSvg` renamed, in `streetlight.model.data` beside `EventTag`, `LocationTag` and `OfferingTag`. `TalentType` is retired; its categories survive as section comments in `TalentTag`.
- `Talent.tags: List<TalentTag>?` and `TalentEdit.tags: List<TalentTag> = emptyList()`, as `Offering` and `OfferingEdit` hold theirs.
- `TalentTable.tags`: `array<String>`, nullable, GIN index, stored by name.
- UI wanting a single enum is commented out; the talent UI is due an overhaul.

## Steps

1. 🍻 Rename `TalentSvg` to `TalentTag`.
2. 🍻 Replace `TalentType` with `tags` on `Talent` and `TalentEdit`.
3. 🍻 `TalentTable` and `TalentTableDao`.
4. 🍻 Dev DB: drop `talent_type`, add `tags text[]` with GIN index `talent_tags` (table empty).
5. 🍻 Compile.

## Decisions

- `talent.tags` is written as `null` when empty, as `OfferingTable` does.
