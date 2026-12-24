# Bounty: rename Talent to Skill

Rename only: types, properties, files, routes, endpoints and UI copy say skill instead of talent. Behavior stays intact.

## Shape
- model: Talent → Skill, TalentId, TalentEdit, TalentLevel (talentLevel), TalentTag, TalentCategory, TalentInterview.kt,
  ImageTarget.Talent, Screen.TalentProfile / TalentProfileRoute, StarDashTab.Talents, Api.Users.Talents / EditTalent.
- server: TalentTable ("talent", talent_level, talent_tags), TalentTableDao, dao.talent, TalentService / editTalent.
- web: UserClient (readTalents, editTalent), TalentConfig, TalentEditor, talentDash, talentEditForm (talentTagMenu),
  viewTalent, AppSection, aboutAppShell copy, TestUserClient.
- docs: streetlight.web.view.md (Staged Edits, view table).
- dev DB: table, column and index renamed with psql.

## Steps
- [x] model 🍻
- [x] server 🍻
- [x] web 🍻
- [x] compile 🍻
- [x] dev DB 🍻
- [x] docs, svg preview order 🍻

## Decisions
- The SQL names follow the rename (table skill, skill_level, skill_tags); dev DB patched with psql, production's migration
  is left to the navigator.
- V1__initial_schema.sql, completed bounty logs and the svg notes are history and keep "talent".
- ImageTarget isn't persisted (it only picks sizes), so renaming it moves no stored images.

## Done
- Every Kotlin source in model, server and web: Talent → Skill, talent → skill, identifiers, KDoc and UI copy
  ("Skills" tab, "New Skill", "Do you have a skill to share with passersby?"). Eleven files renamed to match.
- Endpoints and the profile screen follow their names (Api.Users.Skills / EditSkill, Screen.SkillProfile), so their
  paths change; client and server change together.
- StarDashTab.Skills keeps its ordinal, so tab links still resolve.
- Dev DB: talent → skill, talent_level → skill_level, talent_tags → skill_tags, talent_pkey and fk_talent_star_id__id
  renamed.
- server, web and web tests compile.
- Left as "talent": V1__initial_schema.sql, docs/bounty-scratch.md, logs, generated kdoc.
