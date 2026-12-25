# Backup Retention

Delete every backup of the database after 30 days. The privacy policy promises it, under "Deleting your account" in `privacyPolicyShell.kt`, so this comes before the deployment.

Decided 2026-12-21: 30 days, the same period as an idle guest. We adapt to the standard.

## At Hand

Backups are kept by count, not by age, as `streetlight-deploy/README.md` describes under Backups:

| Backup | Where | Kept today |
|---|---|---|
| Nightly dumps, `streetlight-*.dump` | Desktop, `~/backups`, by `~/bin/streetlight-backup` from cron at 3:30 | The last 14 |
| Pre-deploy dumps, `pre-deploy-*.dump` | Server, `~/backups`, by `deploy.sh` | The last 5, however old |
| Manual dumps, `manual-*.dump` | Server, `~/backups` | Forever |

The nightly job runs only while the desktop is awake, and a failure is silent.

## Steps

1. **Server**: a daily job deletes every dump in `~/backups` older than 30 days, manual ones included.
2. **Desktop**: the same, daily and at startup, since the desktop may sleep through the night. It runs apart from the dump, so a failed dump does not stop it.
3. **Nightly dumps**: whether to keep 30 in place of 14.
4. **Restores**: a restored dump brings back the accounts deleted since it was taken. Keep the ids of deleted accounts outside the database for 30 days, and run `deleteAccount` for them after a restore.
5. **`streetlight-deploy/README.md`**: the Backups section states the period and the restore step.

## Reefs

- Deleting by age alone could remove every backup if the nightly dump has been failing for a month. The job should warn, and keep the newest dump until a newer one exists. That bends the promise, so the warning matters more.
- Copies made by hand, such as a dump pulled down on demand, are outside both folders.
- OVH may take snapshots of the server, or keep versions of files in its object storage. Neither has been checked.

## Questions

1. Should the newest dump be spared when it is older than 30 days? Recommendation: yes, with a loud warning, as losing every backup is worse for everyone.
2. Where does the list of deleted ids live? Recommendation: a file beside the dumps on the server, pulled down with the nightly dump.
