"""The parts of the music models a mix reads, the mirror of `streetlight.model.music` and its `MusicSource`."""
import datetime
from dataclasses import dataclass

TICKS_PER_BEAT = 960


@dataclass(frozen=True)
class Meter:
    beats: int = 4
    beat_unit: int = 4

    @property
    def pulse_ticks(self):
        # a compound meter is felt in threes
        is_compound = self.beats > 3 and self.beats % 3 == 0
        return TICKS_PER_BEAT * (12 if is_compound else 4) // self.beat_unit

    @property
    def measure_ticks(self):
        return self.beats * 4 * TICKS_PER_BEAT // self.beat_unit

    def __str__(self):
        return f"{self.beats}/{self.beat_unit}"


@dataclass(frozen=True)
class NotationSpan:
    """A time a track plays [notation_id], for [ticks] from its first downbeat at [start], with [pickup] ticks before it."""
    notation_id: str
    label: str
    start: int
    ticks: int
    pickup: int = 0


@dataclass(frozen=True)
class NoteEvent:
    midi: int
    tick: int
    ticks: int


@dataclass(frozen=True)
class TrackSource:
    """A track, with the notes of each notation from the notation's own first downbeat."""
    track_id: str
    name: str
    track_type: str
    notations: tuple
    notes: dict

    def name_of(self, notation_id):
        return next(it.label for it in self.notations if it.notation_id == notation_id)


@dataclass(frozen=True)
class MusicSource:
    name: str
    bpm: int
    meter: Meter
    measure_count: int
    tracks: tuple
    sounding_key: str = "C Major"
    pickup: int = 0

    @property
    def duration(self):
        return self.measure_count * self.meter.measure_ticks

    @property
    def seconds_per_tick(self):
        return 60 / self.bpm / self.meter.pulse_ticks

    def track_of(self, track_id):
        return next(it for it in self.tracks if it.track_id == track_id)

    def first_tone_of(self, track_id):
        """The first pitch the track plays, or `None` when it has none to sing."""
        track = self.track_of(track_id)
        notes = track.notes.get(track.notations[0].notation_id, ())
        return min(notes, key=lambda it: it.tick).midi if notes else None


@dataclass(frozen=True)
class MixNotation:
    notation_id: str
    is_guided: bool = False
    keeps_time: bool = False


@dataclass(frozen=True)
class Mix:
    mix_id: str
    name: str
    items: tuple = ()
    is_captured: bool = False
    clip_id: str = None


@dataclass(frozen=True)
class Clip:
    clip_id: str
    bpm: int
    meter: Meter
    sounding_key: str
    bars: int
    lead_seconds: float
    recorded_at: str
    mix_id: str = None
    label: str = None

    @property
    def label_text(self):
        if self.label:
            return self.label
        at = datetime.datetime.fromisoformat(self.recorded_at)
        return f"{at:%b} {at.day}, {at.year} at {at.hour % 12 or 12}:{at:%M %p}"


def notes_of(midis, ticks):
    """[midis] one after another, each [ticks] long, `None` a rest."""
    return tuple(NoteEvent(midi, index * ticks, ticks) for index, midi in enumerate(midis) if midi is not None)


def demo_music():
    """Eight measures over a walking bass, for the lab page."""
    beat, measure = TICKS_PER_BEAT, 4 * TICKS_PER_BEAT
    bass = notes_of([36, 40, 43, 40, 41, 45, 48, 45, 43, 47, 50, 47, 36, 40, 43, 40], beat)
    strum = tuple(NoteEvent(midi, bar * measure + half * 2 * beat, 2 * beat)
                  for bar, chord in enumerate([(60, 64, 67), (60, 65, 69), (59, 62, 67), (60, 64, 67)])
                  for half in (0, 1) for midi in chord)
    melody = notes_of([72, 74, 76, 79, 77, 76, 77, 81, 79, 77, 74, 71, 72, None, None, None] * 2, beat)
    twice = lambda notation_id, label: tuple(NotationSpan(notation_id, label, start * measure, 4 * measure) for start in (0, 4))
    return MusicSource("Lab Walk", 110, Meter(), 8, (
        TrackSource("bass", "Bass", "Melody", twice("bass-a", "Walk"), {"bass-a": bass}),
        TrackSource("chords", "Chords", "Chords", twice("chords-a", "Strum"), {"chords-a": strum}),
        TrackSource("melody", "Melody", "Melody", (NotationSpan("melody-a", "Tune", 0, 8 * measure),), {"melody-a": melody}),
    ))
