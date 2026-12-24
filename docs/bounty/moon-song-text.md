# Song Text

Certain gremlins: a song exported as markdown and imported again can lose notation, and nothing says so.

`SongMarkdown.read` keeps what it can read and drops its list of problems, so an import with losses looks like a clean one. Each case below is proved by `assets/moon-song-text/SongTextTest.kt`, which is ready to go in `model/src/commonTest/kotlin/streetlight/model/music/text`. Four of its five tests fail today.

## 1. A section that plays an unnamed notation and another loses the first

This is the usual way a section comes to play two. A track's first notation has no name, and the second is `Part 2`. Adding the second to a section the first plays makes an arrangement, which is written as:

```
| 1 - - - |

Part 2:
| 3 - - - |

Verse: ?, Part 2
-section: Verse
```

Nothing is named `?`, so the arrangement reads back holding `Part 2` alone.

**Fix:** when an arrangement holds the unnamed notation, write it under a heading with a free name, such as `Part 1:`. It comes back with that name, and everything it plays.

## 2. A section that plays a notation of its own name and another loses the arrangement

`withAddedNotation` names the arrangement for its section. A song made by the wizard names each notation for its section too, in `heardSheetOf`, so the text holds `Verse:` twice. The second is refused as "A second notation named Verse", and the section goes back to the first notation alone.

**Fix:** write an arrangement that belongs to a section under a free name, such as `Verse 2: Verse, Part 2`, and name it for its section when it is read. `-section:` already says which section that is.

## 3. A colon in a section's name loses the section

`addSection` and `editSection` refuse a comma and allow a colon. `Verse: quiet: 4` reads as a section `Verse` with unknown measures, so it is left out, and so is all it plays. A `|` in a name breaks a heading in the same way, from reading the code.

**Fix:** refuse `:` and `|` along with the comma, in one rule both functions share. Names already saved with one need writing safely: replace it with a space.

## 4. An artist with a colon in their name is lost

`Sixx:A.M.` is taken for a line of the music, as `Key: C` is.

**Fix:** the line straight under the title is the artist, unless its label is one `MusicParser` knows.

## Message

An import will say when it could not read everything: [import-message](moon-import-message.md).
