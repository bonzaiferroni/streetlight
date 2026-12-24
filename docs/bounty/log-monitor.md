# Log Monitor

A daily checkup of the live site, done together: is she healthy, and are the shenanigans under control. Commands run on the production server; see `streetlight-deploy/README.md` for access.

## Daily checks

1. **Running:** `systemctl status streetlight` is active, and the site loads.
2. **Errors:** `sudo journalctl -u streetlight --since '1 day ago' --no-pager | grep -E 'Exception|Caused by|Error' | head -n 30`
3. **Refused floods:** count of 429s from nginx, and the addresses behind them:
   `sudo awk '$9 == 429 {print $1}' /var/log/nginx/access.log | sort | uniq -c | sort -rn | head`
4. **Too large:** `sudo grep -c 'too large body' /var/log/nginx/error.log`
5. **New rows from anyone:** feedback, bug reports and song requests of the last day, by count. A jump means the `Submissions` limit is being leaned on.
6. **Disk:** `df -h /` and the size of the blob store.

## Follow-up

Items seen in the logs that want a closer look. Each is removed once settled.

- (none yet)
