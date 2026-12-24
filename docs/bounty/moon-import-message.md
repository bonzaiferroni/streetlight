# Import Message

Tell the streetlighter what happened when part of an imported song could not be read.

## Today

An import with losses opens the song with a toast: "Some of the song could not be read". It leaves out what was lost, as a toast is the wrong place for it (navigator, 2026-12-20). `SongMarkdownRead.isComplete` carries it, and the problems the parsers gather are still dropped in `SongMarkdown.read`.

## To settle, once the code is more mature

1. Where does it say what happened? Recommendation: on the music's page, beside each track with a problem, where it could be mended.

## Related

[song-text](moon-song-text.md): songs exported by the app itself that lose notation when imported. Those want mending at the source, not a message.
