"""The audio the studio shares, the mirror of `StudioAudio.kt`, `AudioRecorder.kt` and `MixPedal.kt`."""
import asyncio
import math
from dataclasses import dataclass, replace

import numpy as np

from tap import Store
from waves import CHUNK_FRAMES, ChunkPeaks, Wave


@dataclass(frozen=True)
class CapturedPcm:
    """What a capture recorded, beginning at [start_clock] on the clock of the `StudioAudio`."""
    pcm: Wave
    start_clock: float


class AudioRecorder:
    """Records from the microphone, one capture at a time."""

    def __init__(self, audio):
        self._audio = audio
        self._chunks = None
        self._peaks = None
        self._start_clock = None
        self._recording = Store(False)
        self.is_recording_state = self._recording

    @property
    def live_peaks(self):
        return self._peaks if self._recording.now else None

    async def start(self):
        if self._recording.now:
            return
        self._chunks, self._peaks, self._start_clock = [], ChunkPeaks(self._audio.sample_rate), None
        self._recording.set(True)
        # the mic is open once its first chunk arrives
        while self._recording.now and not self._chunks:
            await self._audio.next_block()

    def heard_so_far(self):
        """What the capture in progress holds, as it would be if it stopped now."""
        return CapturedPcm(Wave(self._audio.sample_rate, np.concatenate(self._chunks)), self._start_clock)

    async def stop(self):
        if not self._recording.now:
            return None
        self._recording.set(False)
        samples = np.concatenate(self._chunks) if self._chunks else np.zeros(0, np.float32)
        return CapturedPcm(Wave(self._audio.sample_rate, samples), self._start_clock or 0.0)

    def cancel(self):
        self._recording.set(False)
        self._chunks = None

    def hear(self, samples, clock):
        if not self._recording.now:
            return
        if self._start_clock is None:
            self._start_clock = clock
        self._chunks.append(samples.copy())
        self._peaks.add(samples)


@dataclass(frozen=True, eq=False)
class PedalSession:
    timeline: object
    start_frame: int
    latency_frames: int
    seconds_per_tick: float
    buffer: np.ndarray
    captures: tuple


class MixPedal:
    """Plays each capture of a mix again as it is recorded: what the mic hears is written to every place it plays again."""

    def __init__(self, sample_rate):
        self.sample_rate = sample_rate
        self.session = None

    def start(self, timeline, start_clock, seconds_per_tick, latency_seconds):
        frame_of = lambda tick: round(tick * seconds_per_tick * self.sample_rate)
        # each capture as its window's first frame and the frame after it, then each frame it plays again from
        captures = tuple((frame_of(it.window_tick), frame_of(it.start_tick + it.ticks),
                          tuple(frame_of(tick - it.pickup_ticks) for tick in it.play_ticks)) for it in timeline.captures)
        length = math.ceil(timeline.end_tick * seconds_per_tick * self.sample_rate)
        self.session = PedalSession(timeline, round(start_clock * self.sample_rate), round(latency_seconds * self.sample_rate),
                                    seconds_per_tick, np.zeros(length, np.float32), captures)

    def tune(self, latency_seconds):
        """Corrects the latency of the session under way, before its first capture."""
        self.session = replace(self.session, latency_frames=round(latency_seconds * self.sample_rate))

    def stop(self):
        self.session = None

    def process(self, mic, frame):
        session = self.session
        out = np.zeros(len(mic), np.float32)
        if session is None:
            return out
        at = frame - session.start_frame
        # what the mic hears now was made a latency ago
        heard = at - session.latency_frames
        for window_start, window_end, play_starts in session.captures:
            start, end = max(heard, window_start), min(heard + len(mic), window_end)
            if end <= start:
                continue
            for play_start in play_starts:
                to = play_start + start - window_start
                kept = min(end - start, len(session.buffer) - to)
                if kept > 0:
                    session.buffer[to:to + kept] += mic[start - heard:start - heard + kept]
        start, end = max(at, 0), min(at + len(mic), len(session.buffer))
        if end > start:
            out[start - at:end - at] = session.buffer[start:end]
        return out


def arrival_of(sound, heard, max_frames):
    """
    How many frames after it was made [sound] arrives in [heard], at most [max_frames], or `None` when it is not heard
    clearly. Both begin at the same moment.
    """
    size = 2 ** math.ceil(math.log2(len(sound) + len(heard)))
    # each frequency counts alike, so a click stands out from a room that hums
    cross = np.fft.rfft(heard, size) * np.conj(np.fft.rfft(sound, size))
    spectrum = np.abs(np.fft.rfft(sound, size))
    cross[spectrum < 0.05 * spectrum.max()] = 0
    match = np.abs(np.fft.irfft(cross / (np.abs(cross) + 1e-12), size)[:max_frames])
    arrival = int(match.argmax())
    return arrival if match[arrival] > CLEAR_ARRIVAL * np.sqrt(np.mean(match ** 2)) else None


# how far a peak stands over the rest. Noise alone never reached it in 600 simulated rooms, and a real count-in reached 50
CLEAR_ARRIVAL = 7


class StudioAudio:
    """The clock recording and playback share, with the recorder, player and pedal on it, heard through [card]."""

    def __init__(self, card, latency_seconds=None):
        self.card = card
        self.sample_rate = card.sample_rate
        self.recorder = AudioRecorder(self)
        self.pedal = MixPedal(self.sample_rate)
        self.latency_seconds_state = Store(latency_seconds)
        self.is_calibrated_state = self.latency_seconds_state.tap_of(lambda it: it is not None)
        self.is_calibrating_state = Store(False)
        self.frame = 0
        self._voices = []
        self._block = asyncio.Event()

    @property
    def clock_seconds(self):
        return self.frame / self.sample_rate

    def add_voice(self, voice):
        """Sounds [voice], a function from a frame and a count to samples."""
        self._voices.append(voice)

    async def run(self):
        await self.card.run(self._process)

    async def next_block(self):
        await self._block.wait()

    def _process(self, mic):
        self.recorder.hear(mic, self.clock_seconds)
        out = self.pedal.process(mic, self.frame)
        for voice in self._voices:
            out = out + voice(self.frame, len(mic))
        self.frame += len(mic)
        self._block.set()
        self._block = asyncio.Event()
        return out

    async def calibrate(self, player):
        """Measures the round trip from a sweep played through the speakers. Returns a problem's message, or `None`."""
        if self.is_calibrating_state.now or self.recorder.is_recording_state.now:
            return None
        self.is_calibrating_state.set(True)
        try:
            await self.recorder.start()
            time = np.arange(self.sample_rate) / self.sample_rate
            rate = math.log(self.sample_rate / 2 / 20)
            sweep = (0.25 * np.sin(2 * math.pi * 20 / rate * (np.exp(time * rate) - 1))).astype(np.float32)
            start_clock = player.play_wave(Wave(self.sample_rate, sweep))
            while self.clock_seconds < start_clock + 2:
                await self.next_block()
            captured = await self.recorder.stop()
            samples = captured.pcm.samples
            size = 2 ** math.ceil(math.log2(len(samples) + len(sweep)))
            match = np.abs(np.fft.irfft(np.fft.rfft(samples, size) * np.conj(np.fft.rfft(sweep, size)), size)[:len(samples)])
            arrival = int(match.argmax())
            if match[arrival] < 10 * (np.median(match) + 1e-9) or match[arrival] < 1e-3:
                return "The mic was unable to detect the calibration sweep."
            self.latency_seconds_state.set(captured.start_clock + arrival / self.sample_rate - start_clock)
            return None
        finally:
            self.recorder.cancel()
            player.stop()
            self.is_calibrating_state.set(False)


assert CHUNK_FRAMES <= 512
