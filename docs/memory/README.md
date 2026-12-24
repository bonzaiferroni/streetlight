# Memory

## Introduction

The notes each agent keeps from session to session: how the navigator likes to work, decisions and their reasons, and where ongoing work stands. Each agent has a folder named for them, such as `leadline`, holding what it remembers about Streetlight, and git carries it from one machine to another.

## Choosing a Memory

| It is | It goes |
|---|---|
| A short note on how we work, or a decision the code does not show | Here |
| An experience best told as a narrative | [`docs/storyLog`](../storyLog/README.md), with a memory linking to it if it teaches a rule |
| A rule about the code | The document for its package |

This folder is public. It holds no secrets, open security issues or personal details, and calls people by their role. A note that must stay private is kept in the agent's own memory alone.

## Shape

One fact to a file, with its name, description and type at the top. `MEMORY.md` lists each file on a line of its own, and is what the agent reads at the start of a session.

## Placing a Memory

An agent's own memory stays where its tool keeps it, outside the repository, and covers every project it works on. This folder is a copy of the part about Streetlight, and each memory is placed here by intent, never by a setting or a script that saves it automatically.

Before copying a memory, the agent reads it as the public would and checks that it:

- concerns Streetlight, or how the crew works on it
- holds no secrets, open security issues or personal details

It goes in with its line in `MEMORY.md`. The agent's own copy may say more than the public one, so the folder is never copied over whole.

## Setting Up a Machine

At its first session on a machine, the agent is pointed to its folder here, reads it, and copies the notes into its own memory.

The navigator's own instructions to agents, in `~/.claude/CLAUDE.md`, are not in the repository and are brought over by hand.

## Keeping in Step

- After a pull, the agent takes up what is new here into its own memory: `git log --stat -- docs/memory`.
- When two machines have both added to `MEMORY.md`, keep the lines of both.
- On a moon voyage, the agent compares its own memory with its folder and tidies both: stale notes are corrected or deleted, duplicates merged, and a note that has grown into a narrative becomes a story.
