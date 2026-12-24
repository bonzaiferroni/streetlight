# Bounty: a skill's media feed

The skill page shows the media linked to the skill, newest first, paged like a star's media.

## Shape
- model: `FeedContext.Skill(skillId)`, offering `FeedType.Media`; `SkillContent.feed`.
- server: `MediaTableDao.readNewestMedia` filters by skill through `skill_media`; `readMediaFeed` reads the skill
  from its context; the feed dispatch pages it; `readSkillContent` and the page render fill the feed.
- web: `skillShell` shows `feedSection(content.feed)` under the header.

## Steps
- [x] FeedContext.Skill
- [x] dao filter, readMediaFeed, feed dispatch
- [x] SkillContent.feed, readSkillContent, renderSkill
- [x] skillShell feedSection
- [x] compile
- [x] docs

## Done
- 🍻 Every step above; server, server tests, daemon, web and web tests compile.
- `SkillLinkTable.recordIdsOf(skillId)` is the subquery, shared by any skill link table.
- `readSkillContent` moved to ContentService as a DaoScope read returning null when missing, used by the API route
  (NotFound) and the page render, like readStarContent.
- streetlight.model.md lists `Skill` among the feed contexts.
- Not run live: the dev server on 8080 is running the code from before this bounty.

## Decisions
- The skill filter is a subquery on `skill_media` (`media.id in (select media_id ...)`), so the read keeps its order
  and cursor as they are for the star filter.
