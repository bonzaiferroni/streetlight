# Song Identity

Decide how a song on the device and a song on the server are one and the same. Left open on purpose: the shape around `Song` should evolve first, and may bring the answer.

## Today

* A `SongId` starts on the device. When music is first shared, `SongTableDao.findOrCreate` finds the song by its id, then by its `matchKey`, or creates it under the device's id.
* The device takes the id the server returns: `MusicShare.takeSong` and `MusicDao.moveMusics` move each music of the old song to it.
* Sharing pins the music to its song. A later sync leaves it as it is.

## Settled

* Artists are matched without regard to casing, which `songMatchKeyOf` does, for titles as well.

## Leaning

* Once a song is on the server, the song on the device has the same id, so `Music.songId` is accurate on both sides.

## Considered

Two songs linked by `matchKey` alone, the device's with an id that never leaves it, and the server's with an id of its own.

* For: nothing to move on the device, and correcting a title or artist and syncing again switches the song.
* Against: `Music.songId` differs on each side.

## To work out

* A song matched by id skips its title and artist, so a correction made on the device is ignored.
* A misspelled artist stays once shared, until a shared music can switch songs.
* The first star to share a song sets its wording for everyone. Who may correct it?
* Merging songs that turn out to be one, when devices hold the id of the one that goes.
* Nothing on the device edits a song yet. Where would that be?
