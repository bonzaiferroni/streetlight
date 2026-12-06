# Wizard Lab

The music wizard: a song's name, a take of it heard through the mic, and a review of what was heard, built into music. `spec.md` states the rigging it proposes for koala and the music studio, and `notes.md` records what the lab found.

| File | Holds |
|---|---|
| `wizard.js` | The flow, from the studio's song list to the built music |
| `wizard.css` | Its look and its view transitions |
| `mock.js` | The analysis of the capture "At The Bottom Of Everything listen 4" and its loudness, which stand in for the mic and the worker |
| `scenario.mjs` | The walk from the studio to the built music and back |

The mic is simulated from the capture's loudness, eight times as fast unless the lab panel says otherwise, and the hearing reports its findings on a timer. When the capture's audio is on disk, playback plays it; without it, the playhead runs on the clock.

The lab panel sets the speed of motion, reduced motion or none, a blocked mic, a failed hearing, and jumps to any point of the flow.
