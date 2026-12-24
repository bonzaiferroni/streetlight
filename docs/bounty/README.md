# Bounties

Work we mean to take up later, one document to a bounty. Each says what is wanted, what is already at hand in the code, and the questions still open, so that a human or an agent can pick it up cold.

| Place | Holds |
|---|---|
| `docs/bounty` | Bounties that belong to no voyage |
| `docs/bounty/<voyage>` | The bounties of one voyage, such as `maiden-voyage`, our road to launch |
| `docs/bounty/assets/<bounty>` | The pictures and parked tests a bounty refers to |
| `docs/bounty/whisper` | Bounties that are safer unpublished, such as an open security issue. Git ignores it |

- A bounty may move between folders. The charts of [`bonvoya`](../../tools/bonvoya/README.md) find it by its name, so no two share one.
- A bounty found by the agent on a moon voyage begins with `moon-`.
- A completed bounty is deleted in the commit that completes it. To read one again:

```sh
git log --diff-filter=D --name-only --format='%h %s' -- docs/bounty
git show <commit>^:docs/bounty/<name>.md
```

How bounties are written and followed is in [`AGENTS.md`](../AGENTS.md), under Bounty Mode.
