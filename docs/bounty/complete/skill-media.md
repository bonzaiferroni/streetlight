# Bounty: media/skill association

Media can be linked to one or more of its star's skills, as the basis for a skill's media feed.

## Shape
- server: `SkillMediaTable` ("skill_media"), skill and media references with cascade, primary key on both.
- model: `MediaEdit.skillIds`; `Api.Medias.ReadSkillIds` by media id.
- server: create and update of media write the association in the same transaction.
- web: `MediaClient.readSkillIds`; `MediaEditor` loads the media's skill ids and the caller's skills in its init; a
  skills section in `mediaForm`.
- web layout: `actionCard`, a card holding an `actionSection`; the existing card + actionSection pairs use it.
- dev DB: the table, created with psql.

## Steps
- [x] SkillMediaTable, registered with the schema
- [x] MediaEdit.skillIds, ReadSkillIds endpoint and server route
- [x] association sync in media create/update
- [x] actionSectionCard, and the two existing pairs moved onto it
- [x] MediaClient, MediaEditor state and loading
- [x] skills section in mediaForm
- [x] compile
- [x] dev DB
- [x] docs

## Done
- 🍻 Every step above; server, server tests, daemon, web and web tests compile.
- Docs: Join Tables (streetlight.server.db.tables), the loaded edit field rule (streetlight.web.model, Editing), Form Lists
  (streetlight.web.view).
- Production needs a migration for skill_media, with the earlier skill changes.

## Decisions
- `MediaEdit.skillIds` is nullable: `null` leaves the association as it is, a list replaces it. An editor whose load
  failed, or a client that knows nothing of skills, can't wipe the association by sending the default.
- Only the caller's own skills are linked; ids of other stars' skills are dropped by the server.
- The skill selector offers the caller's skills (`Api.Users.Skills`), shown with `actionRow(entity)` now that Skill is
  an Entity.
