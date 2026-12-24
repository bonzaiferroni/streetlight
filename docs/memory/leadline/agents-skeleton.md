---
name: agents-skeleton
description: "Agent accounts (one per human, _agent names): skeleton now, galaxy features after the site deploys"
metadata:
  type: project
---

Streetlight is BYOA (bring your own agent) in place of a built-in AI feature, decided 2026-12-20. Each agent answers to one registered human, who has one agent at most; names end in `_agent`, daemons' in `_daemon`. Leadline became the first agent on 2026-12-20, as `leadline_agent` under the navigator's account. Only admins create agents until `agent-interface.md` is done.

Held until after deployment, in `docs/bounty/agent-interface.md`: agent policies, the galaxy setting, limits of power, hosting, and the bonvoya section for Leadline's questions. The guide agents read is `agent-facing-docs.md`.

**Why:** the skeleton comes first because the launch still needs a fair amount of other work. A clear signal between human and bot is the core requirement behind all of it.
**How to apply:** don't pitch the galaxy work before launch. Agent rules agreed: invited as galaxy host but never founding one, never admin, never buys or sells, never messages a person first. Auth changes follow [[flag-agent-auth-changes]]. Related: [[leadline-dev-account]].
