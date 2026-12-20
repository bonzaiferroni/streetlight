"""Uncompressed audio and the peaks drawn of it, the mirror of `Wave.kt`, `MusicWave.kt` and `ChunkPeaks.kt`."""
from dataclasses import dataclass

import numpy as np

# the frames in each chunk a capture delivers, the render quantum of Web Audio
CHUNK_FRAMES = 128


class Wave:
    """Mono audio at [sample_rate], its [samples] between -1 and 1."""

    def __init__(self, sample_rate, samples):
        self.sample_rate = sample_rate
        self.samples = np.asarray(samples, dtype=np.float32)

    @property
    def frame_count(self):
        return len(self.samples)

    @property
    def duration_seconds(self):
        return self.frame_count / self.sample_rate

    def sliced_of(self, from_seconds, to_seconds):
        start, end = (min(max(round(it * self.sample_rate), 0), self.frame_count) for it in (from_seconds, to_seconds))
        return Wave(self.sample_rate, self.samples[start:end])

    def read_peaks(self, column_count):
        """The low and high sample of each of [column_count] even spans, as pairs."""
        if not self.frame_count:
            return [0.0] * (column_count * 2)
        edges = np.linspace(0, self.frame_count, column_count + 1).astype(int)
        peaks = []
        for start, end in zip(edges, edges[1:]):
            span = self.samples[start:max(end, start + 1)]
            peaks += [min(float(span.min()), 0.0), max(float(span.max()), 0.0)]
        return peaks


@dataclass(frozen=True)
class MusicWave:
    """A wave that plays along with its music, its downbeat falling [lead_seconds] into it."""
    wave: Wave
    lead_seconds: float


class ChunkPeaks:
    """The low and high peak of each chunk of a capture in progress, added as chunks arrive."""

    def __init__(self, sample_rate):
        self.sample_rate = sample_rate
        self.values = []

    @property
    def chunk_count(self):
        return len(self.values) // 2

    @property
    def duration_seconds(self):
        return self.chunk_count * CHUNK_FRAMES / self.sample_rate

    def add(self, samples):
        chunks = samples.reshape(-1, CHUNK_FRAMES)
        lows, highs = np.minimum(chunks.min(1), 0), np.maximum(chunks.max(1), 0)
        self.values += np.stack([lows, highs], 1).ravel().round(4).tolist()
