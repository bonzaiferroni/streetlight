# Performance Share

Share a performance of a music: a saved clip, posted to the streetlighter's profile and tied to its music. Split from `music-bridge.md`, which brings the server `SongTable`, `MusicTable` and `TrackTable`. Until this is taken up, the Share tab of `musicFocus` says sharing performances is coming soon.

## Shape

* `MusicMediaTable` joins `MusicTable` and `MediaTable`. The media of a song is found through the `songId` of its musics.
* `MediaTable` holds the post on a profile. A post of a music and a post of a performance of it are told apart.
* The tempo and key of a music may change after a clip is recorded, so a shared performance keeps its own `recordedAt`, `bpm`, `meter` and key, along with the `clipId` it came from.
* Audio is uploaded through `Api.Users.UploadAudio`, as for any audio post, which gives the `Audio` the post holds.

## Flow

* Recording and sharing live in `mixFocus`, for a saved clip alone, as the latest one is overwritten in place. `ClipType.Listen` clips are reference recordings and are never shared.
* Music the server does not hold yet is added as `ShareStatus.Private`, which has its name, song and details, and no notation. Music it holds is left alone.
* The artist is asked for when the song has none, as when music is shared.
* The Share tab of `musicFocus` lists the performances shared of the music.
* A shared performance can be taken back. The API has no way to delete a media post yet.

## Open questions

* What is the `MediaType` of a shared performance called? `Recording` was turned down. `MediaTable` stores the type by ordinal, so a new one goes last, and `checkMediaAudio` clears the `meta` of every type but `Audio`.
* Do the details it was played with live in columns of `MusicMediaTable`, or in the `meta` of the post?
* Does a post of a music itself, without a performance, need a type of its own?
