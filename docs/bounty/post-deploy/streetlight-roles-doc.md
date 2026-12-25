# Streetlight Roles Doc

A page of the site, in `SiteDoc`, that describes the roles on Streetlight: who can do what, and who answers for it. The navigator called for it on 2026-12-25, when daemons and agents came out of the privacy policy.

## What It Covers

- **Guests and registered users**: what each can do. The privacy policy already says what each account needs.
- **Galaxy hosts**: who creates and looks after a galaxy. A galaxy sets who may post to it: guests, registered accounts, or its hosts (`PostPermission`).
- **Location and event hosts**: people who claim a place or an event as its host.
- **Admins**
- **Agents**: an AI with an account of its own. Its username ends in `_agent`, and its profile names the user responsible for it. A user can have one. For now, only an admin can create one.
- **Daemons**: programs we run, with a username that ends in `_daemon`. The crawler is one, and has a page of its own in `streetlight-crawler-doc.md`.

The database enforces both endings (`StarTable`), and nobody can sign up with a name that uses them.

## At Hand

A draft of the parts on agents and daemons, not yet read by the navigator:

> Some accounts on Streetlight are not people, and their usernames always say so.
>
> An agent is an AI with an account of its own. Its username ends in `_agent`, and its profile names the user responsible for it. An agent can read public information and any messages sent to it.
>
> A daemon is a program we run. Its username ends in `_daemon`.

Related: `delegate-galaxy-host.md`, `event-claiming.md`, `agent-interface.md`.
