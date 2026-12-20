"""The mirror of `AudioMic.kt`, running ahead of it in how a recording ends."""
import asyncio
from dataclasses import dataclass, replace

from music_player import MusicPlan
from tap import Store, Tap, combine
from waves import MusicWave

# the tick of a plan that plays a wave alone, which has no tempo: a millisecond
SECONDS_PER_TICK = 0.001


@dataclass(frozen=True)
class AudioMicState:
    wave: object = None
    is_capturing: bool = False
    is_playing: bool = False


def phase_of(state, is_recording):
    if state.is_capturing:
        return "Recording" if is_recording else "Busy"
    return "Playing" if state.is_playing else "Idle"


class AudioMic:
    """
    Records from the microphone and plays back the latest recording, the model of an `audioMic`.

    Ahead of Kotlin: a recording ends in one of two ways, and the owner's [capture] decides what each keeps. It may end
    by itself, as a session does, or be asked to by [stop], which sets the `ending` handed to it. Without a [capture]
    the mic records until it is stopped and keeps it all.
    """

    def __init__(self, audio, player, messenger, capture=None):
        self._audio = audio
        self._player = player
        self._messenger = messenger
        self._capture = capture or self._record_until_stopped
        self._state = Store(AudioMicState())
        self._job = None
        self._ending = None
        self.wave_state = self._state.tap_of(lambda it: it.wave)
        self.phase_state = combine(self._state, audio.recorder.is_recording_state, phase_of)

    def set_wave(self, wave):
        self._set(wave=wave)

    def record(self):
        """Makes a recording, unless the microphone is in use."""
        if self._state.now.is_capturing or self._audio.recorder.is_recording_state.now or self._audio.is_calibrating_state.now:
            return
        self.stop()
        self._ending = asyncio.Event()
        self._set(is_capturing=True)
        self._job = asyncio.create_task(self._run(self._ending))

    async def _run(self, ending):
        try:
            wave = await self._capture(ending)
            if wave is not None:
                self._set(wave=wave)
        except Exception as error:
            self._messenger.deliver_problem(str(error))
        finally:
            self._set(is_capturing=False)

    async def _record_until_stopped(self, ending):
        try:
            await self._audio.recorder.start()
            await ending.wait()
            captured = await self._audio.recorder.stop()
            return captured.pcm if captured else None
        finally:
            self._audio.recorder.cancel()

    def play(self, from_seconds=0.0):
        """Plays the latest recording from [from_seconds] into it."""
        wave = self._state.now.wave
        if wave is None or self._state.now.is_capturing:
            return
        self.stop()
        self._player.play(MusicPlan((), ((0, MusicWave(wave, 0.0)),), SECONDS_PER_TICK), from_seconds)
        self._set(is_playing=True)
        self._job = asyncio.create_task(self._await_silence())

    async def _await_silence(self):
        while self._player.is_playing_state.now:
            await self._audio.next_block()
        self._set(is_playing=False)

    def stop(self):
        """Stops playback, or asks the recording under way to end."""
        if self._state.now.is_capturing:
            self._ending.set()
            return
        if self._job:
            self._job.cancel()
        if self._state.now.is_playing:
            self._player.stop()
        self._set(is_playing=False)

    async def join(self):
        """Waits until the recording or playback under way is over."""
        if self._job:
            await asyncio.wait([self._job])

    def live_peaks(self):
        return self._audio.recorder.live_peaks if self._state.now.is_capturing else None

    def playhead_seconds(self):
        return max(self._player.read_seconds(), 0.0) if self._state.now.is_playing else None

    def _set(self, **change):
        self._state.set(replace(self._state.now, **change))
