# Music Removal

Decide what removing a music from the device does to the copy shared on the server, and who may do it. Left open on purpose: who owns music on a device should be settled first.

## Today

* Music Studio works without an account. `Music` on the device does not name an owner.
* Removing a music deletes only the copy on the device. A shared copy stays public, and with the music gone, so is the Share tab that could stop sharing it.
* `Api.Musics` can read and share a music, not delete one. Only the star who shared a music may sync it or stop sharing it.

## The conflict

* Music made while signed out belongs to nobody but the device.
* Two accounts may use one device. Music that account A shared cannot be managed on the server by account B.
* The owner of the device should be able to remove anything stored on it, whoever made it.

## Ideas

* Music made while signed in takes the star's `starId`. It is `null` only for music made while signed out.
* This differs from the `Music.ownerId` planned in `music-bridge.md`, which is `null` for the star's own music and set only on a shelved copy. The two need one meaning.
* Removal by the star who shared it deletes the shared copy too, and the popover says so: "Remove Wagon Wheel? It will also be removed from Streetlight." `confirmPopover` takes a fixed text today, so it would need one that can change.

## Settled

* The user is never told that we could not check whether music is shared. A shape that needs such a message is the wrong shape.

## Open questions

* Does music made while signed out take an owner when the user signs in, when it is shared, or never?
* Does account B see the music of account A on a shared device?
* What does removal do when the star who shared the music is signed out, or the device is offline?
* Where can a star manage shared music that is no longer on the device? A list of what they share, on their profile or in Music Studio, would not depend on the device at all.
* The client's `Star` has a `username` and no `starId`. Which one names the owner on the device?
