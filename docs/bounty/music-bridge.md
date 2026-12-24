# Music Bridge

Give the current music model a home on the server. Music originates on the device, in `StudioDb`, and a star publishes it. This is groundwork for StreetBeats, a portal for exploring and experiencing music, with Music Studio as the part where users create and study it. StreetBeats needs no work here, and the bundle stays `studio`.

## Shape

* `SongTable`: the identity and attribution of the original work. One song has many musics. `starId` is nullable, set when the song is an original by a Streetlighter. Its unique `matchKey` is the title and artist without case, punctuation or extra spaces, so musics of one song share a row. No star edits a row.
* `MusicTable`: one musical expression of a song, owned by the star that published it. Its `ShareStatus` tells whether its notation is shared. `Public` music can seed a `Music` on a local shelf. `Private` music is held by its name, song and details alone.
* `TrackTable`: the tracks of a `Public` music, one row each, holding the whole `Track` as json, as in the local database. The server never holds the tracks of `Private` music, nor its `sections`, `arrangement` and `trackOrder`, which outline them.
* `Clip`: a recording on the device. It has `recordedAt`, `musicId` and `mixId`, so a take keeps where it came from.

## Flow

* Share music: in the Share tab of `musicFocus`. `MusicShare` reads the remote `MusicSheet` and compares it with the local one, which may have drifted: none is there to share, a different one is there to sync, and an equal one is up to date. A star syncs when they choose.
* Unshare: from `Public` to `Private` deletes the tracks on the server. Copies on other shelves remain, and the star is told so.
* Record: in `mixFocus`. The latest take of a mix is kept and overwritten. A take worth keeping is saved as a copy under a `ClipId` of its own, a snapshot of how the music has evolved, for the star's own use.
* Share a performance: a bounty of its own, `performance-share.md`.
* Shelve: a user copies public music to their local shelf. The copy keeps its `MusicId` and is read-only, so it can take in changes to the original and share performances of it.
* Fork: made explicitly, when a user wants to edit a shelved copy. The fork gets a new `MusicId` and refers to the original by `originId`. It may be published as its own music and never replaces the original.

A `MusicId` is always created on the device, never on the server.

A `SongId` starts on the device and the server has the last word. When music is first shared, the server finds the song by its id, then by its `matchKey`, or creates it under the id from the device, and returns it. The device then takes that id for its song and the musics of it. Sharing pins the music to its song: a later sync leaves the song as it is, and renaming the music does not change it.

An artist may be given to new music in the popover, the wizard and an import, and is not required. Music without one is asked for it when it is first shared, since the server matches songs by it. "Traditional" stands in for an unknown one.

## Items

Worked through as an item sweep.

1. [x] `Clip` keeps where it came from: `recordedAt`, `musicId`, `mixId`
2. [x] `mixFocus` lists the saved takes of its mix, newest first, to play and remove
3. [x] `SongTable` takes the shape of `Song`, and `MusicTable` gets `ShareStatus`
4. [x] The server holds music: `initDb`, the `username` sync, row transforms and the DAO. The columns of a track that repeat its json are all written from the one `Track`
5. [x] `Api.Musics`, `MusicClient` as `api.music`, and `serveMusic`. A music whose meter is past `METER_BEATS` or `METER_BEAT_UNITS` is refused, since its column could not read it back
6. [x] New music may be given an artist, in the popover and the wizard
7. [x] `MusicShare` and the Share tab of `musicFocus`
8. [x] Remove `RenditionTable`, and the types, endpoints and DAO that serve it
9. [x] The plan for songs left without a music by account deletion is in `data-deletion.md`, which builds account deletion

Done:

* `MusicCells` takes the place of the overview layout `MusicTable`
* `MusicTable` and `TrackTable` are defined
* `SongTable.starId` is nullable and cleared with its star

Later: suggest songs the server knows as a title is typed, for fewer alternate spellings and to settle unknown artists. Switch the song a shared music is of, for one shared under the wrong song. Browse, shelve and fork. `Music.ownerId`, a `StarId?` set when music is shelved and `null` for the star's own, makes the editor read-only and offers a fork, which clears it. The Share tab offers no sync when the `username` of the remote music is another star's. A shelved copy is read-only, so any difference from the remote sheet is a change to the original.

## Open questions

* Who owns music on a device, and what removing it does to the shared copy, are worked out in `music-removal.md`. Until then, removal deletes only the copy on the device. The meaning of `Music.ownerId` depends on the answer.
* How a song on the device and on the server share an identity is revisited in `song-identity.md`.
* What becomes of `RequestTable` and `EventTable.currentRequestId`, which depend on the old `SongTable`?
