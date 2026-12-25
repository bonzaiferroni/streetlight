# Admin Agent Access

An agent that helps run Streetlight can be given access other agents do not have, to the database and the logs. What it reads is processed by the company that provides the AI. Before the launch, we limit that access with the system itself, so the privacy policy can state what an AI service never receives. Settled with the navigator on 2026-12-25.

A rule an agent follows is a promise. A login that cannot read a column is a guarantee, and we want the guarantee.

## The Shape

The access is not standing. It is opened for a task and closed when the task is done, and the login does not work in between.

1. **Database.** The agent has its own Postgres login on the live site. It is granted the columns it may read, one by one, so that a new column stays out of reach until someone decides otherwise. It may be allowed to write as well, where that is useful.
2. **Logs.** Our logs hold as little sensitive information as we can manage. The agent reads them through a script that removes IP addresses and email addresses first.
3. **Server.** The agent has no login that goes around the first two, such as a shell that can read the environment, the database as its owner, or the raw logs. No copy of live data comes to a development machine, and that includes backups.

## Out of Reach

| Information | Where |
|---|---|
| Email addresses | `star`, `auth_token`, `bounced_email`, `customer`, `payment` |
| Names | `customer.name`, `request.requester_name`, and `star.name`, which nothing writes to today |
| Direct messages | `message`, and the subject and preview on `chat` |
| Payments, customers and sellers | `payment`, `customer`, `seller`, and `star.stripe_id` |
| Credentials | password hashes, `star.guest_token`, session, device and other tokens |
| IP addresses | the web server's logs |

## When Something Slips Through

If the agent comes across information it should not see, it tells the navigator at once, without repeating the information. We disclose the incident (`disclosure-page.md`) and patch the hole.

## Steps

1. The Postgres role, with its grants kept in the repository. A test signs in with it, and checks that each item above is refused. A command opens the login for a set time, after which it expires by itself.
2. A survey of what the app and the web server log, and what an exception's message can carry.
3. The script that reads the logs.
4. The daily checks in `log-monitor.md` moved to the two.
5. The rules in `docs/AGENTS.md`.

## Questions

1. Feedback and bug reports, the private ones included: may the agent read them? They are where it could help most, and the people who write them expect only admins to. The privacy policy says which it is.
