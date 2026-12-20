"""The mirror of `MixTimeline.kt`: where each capture of a mix falls in its session, and where it plays again."""
from dataclasses import dataclass, replace


@dataclass(frozen=True)
class MixCapture:
    notation_id: str
    track_id: str
    start_tick: int
    ticks: int
    pickup_ticks: int
    play_ticks: tuple

    @property
    def window_tick(self):
        """The tick the capture's audio starts at, its pickup included."""
        return self.start_tick - self.pickup_ticks


@dataclass(frozen=True)
class MixTimeline:
    lead_ticks: int
    captures: tuple
    performance_tick: int
    end_tick: int
    click_end_tick: int


def downbeat_after(tick, measure_ticks):
    """The first downbeat at or after [tick], on a grid of [measure_ticks] from the session's start."""
    return -(-tick // measure_ticks) * measure_ticks


def mix_timeline_of(source, mix, lead_measures):
    measure_ticks = source.meter.measure_ticks
    lead_ticks = lead_measures * measure_ticks
    clear_tick = lead_ticks
    captures = []
    for item in mix.items:
        track = next((it for it in source.tracks if any(span.notation_id == item.notation_id for span in it.notations)), None)
        if track is None:
            continue
        spans = [it for it in track.notations if it.notation_id == item.notation_id]
        span = spans[0]
        # the first capture's pickup falls in the lead-in, as a study's does
        start_tick = lead_ticks if clear_tick == lead_ticks else downbeat_after(clear_tick + span.pickup, measure_ticks)
        clear_tick = start_tick + span.ticks
        captures.append(MixCapture(item.notation_id, track.track_id, start_tick, span.ticks, span.pickup, tuple(it.start for it in spans)))
    performance_tick = downbeat_after(clear_tick + source.pickup, measure_ticks) if captures else lead_ticks
    timekeeper_ids = {it.notation_id for it in mix.items if it.keeps_time}
    loop_end_tick = performance_tick - source.pickup
    placed = []
    for capture in captures:
        loop_ticks = []
        if capture.notation_id in timekeeper_ids and capture.ticks > 0:
            tick = capture.start_tick + capture.ticks
            while tick + capture.ticks <= loop_end_tick:
                loop_ticks.append(tick)
                tick += capture.ticks
        placed.append(replace(capture, play_ticks=(*loop_ticks, *(performance_tick + it for it in capture.play_ticks))))
    end_tick = performance_tick + source.duration
    keeper = next((it for it in placed if it.notation_id in timekeeper_ids), None)
    return MixTimeline(lead_ticks, tuple(placed), performance_tick, end_tick, keeper.start_tick + keeper.ticks if keeper else end_tick)
