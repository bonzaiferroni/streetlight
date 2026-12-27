# Database Encryption

Encrypt the backups of the database, and find out whether the disks that hold it are encrypted. The navigator called for it on 2026-12-26. It comes before we have users.

## Backups

Nothing in `streetlight-deploy/README.md` encrypts a dump today. Each is a whole copy of the database, on the server or on the desktop, where the nightly job brings one. The desktop is also where the agent works, and `admin-agent-access.md` says no readable copy of live data may come there.

1. **A key pair of its own**, made with `age`, which already encrypts the production secrets. The key for the secrets will not do, since its private half is on the desktop. The private half of the new one is kept only in Bitwarden, and brought out for a restore.
2. **Encrypt on the server**, as the dump is made: `pg_dump … | age -r <public key>`. This covers the nightly, pre-deploy and manual dumps, and the README's command for pulling one down on demand.
3. **Restore**: the README's steps decrypt first, on the server. Try one from start to finish, since a backup that cannot be opened is no backup.
4. **The dumps from before**: delete them, or encrypt them, once an encrypted one has been restored. The navigator's to do, as they hold live data.

`backup-retention.md` changes the same jobs, so the two are best done together.

## Disks

- **Server**: `lsblk -f` on the server shows `crypto_LUKS` when the disk is encrypted by the system. What OVH does beneath that is a question for its documentation.
- **Desktop**: not encrypted by the system, checked 2026-12-26: the root partition is plain `ext4`, and only the swap is encrypted. The nightly dumps sit there, which is one more reason to encrypt them.

An encrypted disk guards against one that is stolen or discarded, and not against someone inside the running server. On a server of our own, the key is typed in at each reboot or kept on the same machine. Recommendation: learn where we stand, and leave the live disk as it is unless the check turns up a reason.

## The Privacy Policy

The policy does not mention either.
