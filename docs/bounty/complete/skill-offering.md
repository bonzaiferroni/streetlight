# Bounty: offering/skill association

Offerings link to their star's skills the way media do, through shared utilities.

## Shape
- server: `SkillLinkTable`, the shape of a skill join table (`skillId`, `recordId`, `createdAt`), with
  `readSkillIds(recordId)` and `linkSkills(recordId, skillIds, callerId)` written once for any such table.
  `SkillMediaTable` moves onto it; `SkillOfferingTable` ("skill_offering") joins it.
- model: `OfferingEdit.skillIds`; `Api.Offerings.ReadSkillIds`.
- server: offering create and update link skills in their write; route for the read.
- web: `SkillLinkEditor`, a submodel holding the caller's skills and the edit's linked ids, loading both;
  `skillLinksSection()` its view. `MediaEditor` moves onto it; `OfferingEditor` gains it (and a scope and toaster).
- dev DB: skill_offering.

## Steps
- [x] SkillLinkTable and its utilities; SkillMediaTable onto it
- [x] SkillOfferingTable, registered
- [x] OfferingEdit.skillIds, endpoint, route, dao writes
- [x] SkillLinkEditor and skillLinksSection; MediaEditor and mediaForm onto them
- [x] OfferingEditor and offeringEditForm
- [x] compile
- [x] dev DB
- [x] docs

## Done
- 🍻 Every step above; server, server tests, daemon, web and web tests compile.
- SkillMediaTable's media column is now the property `recordId` (column `media_id` unchanged).
- MediaEditor's skill state moved into SkillLinkEditor; mediaForm and offeringEditForm both call skillLinksSection.
- OfferingEditor takes a scope and toaster; sellerDash passes contentScope and toaster.
- TestOfferingClient.readSkillIds answers an empty list.
- Production needs a migration for skill_offering.

## Decisions
- Same semantics as media: `skillIds` `null` leaves links alone; only the caller's skills link.
- The shared section is generic in its copy ("Link this to the skills it shows.") so either form can use it.
