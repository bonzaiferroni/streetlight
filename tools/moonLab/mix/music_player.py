"""Plays and renders tones and waves on the studio's clock, the mirror of `MusicPlayer.kt` and `ToneLayer.kt`."""
import math
from dataclasses import dataclass

import numpy as np

from tap import Store
from waves import Wave

START_DELAY_SECONDS = 0.1
RENDER_TAIL_SECONDS = 1.0


@dataclass(frozen=True)
class NoteTone:
    start_tick: int
    ticks: int
    midi: int
    volume: float = 0.5


@dataclass(frozen=True)
class DrumTone:
    start_tick: int
    volume: float


@dataclass(frozen=True)
class MusicPlan:
    """Tones, and waves each with the tick its downbeat falls on."""
    tones: tuple
    wave_starts: tuple
    seconds_per_tick: float

    @property
    def first_tick(self):
        """The tick of the plan's first sound, a wave's lead included."""
        starts = [it.start_tick for it in self.tones]
        starts += [math.floor(tick - it.lead_seconds / self.seconds_per_tick + 1e-6) for tick, it in self.wave_starts]
        return min(starts, default=0)


class ToneSynth:
    def __init__(self, sample_rate):
        self.sample_rate = sample_rate

    def voice(self, midi, seconds):
        time = np.arange(round(seconds * self.sample_rate)) / self.sample_rate
        hertz = 440 * 2 ** ((midi - 69) / 12)
        partials = sum(np.sin(2 * math.pi * hertz * n * time) / n ** 1.5 for n in range(1, 5) if hertz * n < self.sample_rate / 2)
        ends = np.minimum(1, np.minimum(time / 0.005, (seconds - time) / 0.03))
        return (partials * np.exp(-1.5 * time) * ends * 0.5).astype(np.float32)

    def stick(self):
        time = np.arange(round(0.03 * self.sample_rate)) / self.sample_rate
        return (np.sin(2 * math.pi * 2400 * time) * np.exp(-180 * time)).astype(np.float32)


class MusicPlayer:
    def __init__(self, audio):
        self._audio = audio
        self.synth = ToneSynth(audio.sample_rate)
        self._buffer = None
        self._buffer_frame = 0
        self._start_clock = 0.0
        self._playing = Store(False)
        self.is_playing_state = self._playing
        audio.add_voice(self._read)

    def play(self, plan, from_seconds=None):
        """Plays [plan] from [from_seconds] after its first downbeat, or from its first sound when it is `None`."""
        self.stop()
        first_seconds = plan.first_tick * plan.seconds_per_tick
        from_seconds = first_seconds if from_seconds is None else from_seconds
        samples = self._mix(plan, 0)
        skipped = max(round((from_seconds - first_seconds) * self._audio.sample_rate), 0)
        self._start(samples[skipped:])
        self._start_clock = self._buffer_frame / self._audio.sample_rate - from_seconds

    def play_wave(self, wave):
        """Plays [wave] alone, and returns the clock time it starts at."""
        self.stop()
        self._start(wave.samples)
        return self._buffer_frame / self._audio.sample_rate

    def render(self, plan):
        """Renders [plan] from its first sound to the end of its last."""
        return Wave(self._audio.sample_rate, self._mix(plan, RENDER_TAIL_SECONDS))

    def read_seconds(self):
        """The seconds from the first downbeat the latest playback has reached, below 0 before it."""
        return self._audio.clock_seconds - self._start_clock

    def stop(self):
        self._buffer = None
        self._playing.set(False)

    def _start(self, samples):
        self._buffer = samples
        self._buffer_frame = self._audio.frame + round(START_DELAY_SECONDS * self._audio.sample_rate)
        self._playing.set(len(samples) > 0)

    def _mix(self, plan, tail_seconds):
        rate, first = self._audio.sample_rate, plan.first_tick
        placed = []
        for tone in plan.tones:
            sound = self.synth.stick() if isinstance(tone, DrumTone) else self.synth.voice(tone.midi, tone.ticks * plan.seconds_per_tick)
            placed.append((round((tone.start_tick - first) * plan.seconds_per_tick * rate), sound * tone.volume))
        for tick, it in plan.wave_starts:
            placed.append((max(round(((tick - first) * plan.seconds_per_tick - it.lead_seconds) * rate), 0), it.wave.samples))
        length = max((at + len(sound) for at, sound in placed), default=0) + round(tail_seconds * rate)
        samples = np.zeros(length, np.float32)
        for at, sound in placed:
            samples[at:at + len(sound)] += sound
        return samples

    def _read(self, frame, count):
        block = np.zeros(count, np.float32)
        if self._buffer is None:
            return block
        at = frame - self._buffer_frame
        start, end = max(at, 0), min(at + count, len(self._buffer))
        if end > start:
            block[start - at:end - at] = self._buffer[start:end]
        if at + count >= len(self._buffer):
            self.stop()
        return block


def guide_layer_of(meter, midi):
    """[midi] held for a measure, three measures before the downbeat, to give the pitch to start on."""
    return (NoteTone(-3 * meter.measure_ticks, meter.measure_ticks, midi),)


def drummer_layer_of(meter, ticks, is_click_on):
    """Sticks counting two measures before the downbeat, then clicking every pulse through the first [ticks] while on."""
    measure, pulse = meter.measure_ticks, meter.pulse_ticks
    pulses = measure // pulse
    first_measure = [0, measure // 2] if pulses > 2 and pulses % 2 == 0 else [0]
    count = [it - 2 * measure for it in first_measure + [measure + it * pulse for it in range(pulses)]]
    click = list(range(0, ticks, pulse)) if is_click_on else []
    return tuple(DrumTone(tick, 0.5 if tick % measure == 0 else 0.3) for tick in count + click)
