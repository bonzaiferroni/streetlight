"""The mirror of `MixSession.kt` and the parts of `ClipLibrary.kt` it uses."""
import datetime
import math
import uuid
from dataclasses import replace

from audio_mic import AudioMic
from mix_timeline import mix_timeline_of
from music import Clip
from music_player import DrumTone, MusicPlan, NoteTone, drummer_layer_of, guide_layer_of
from studio_audio import arrival_of
from tap import Store
from waves import MusicWave, Wave

LEAD_MEASURES = 3
TAIL_SECONDS = 0.1
MAX_LATENCY_SECONDS = 0.5


class ClipLibrary:
    """Holds each clip with its audio."""

    def __init__(self):
        self._clips = {}

    def save_clip(self, clip, wave):
        self._clips[clip.clip_id] = (clip, wave)

    def read_clip(self, clip_id):
        return self._clips.get(clip_id, (None, None))[0]

    def read_wave(self, clip_id):
        return self._clips.get(clip_id, (None, None))[1]

    def remove_clip(self, clip_id):
        self._clips.pop(clip_id, None)

    def clips_of(self, mix_id):
        return [clip for clip, _ in self._clips.values() if clip.mix_id == mix_id]


class MixSession:
    """
    A recording session of [mix] over [source], which [mic] records: a lead-in, each of its captures in turn, then the
    whole music performed over them, each capture playing again through the pedal as it is recorded.

    Ahead of Kotlin: a session stopped during its performance keeps what was played, and one stopped before it keeps
    nothing. The latency is measured in each session, from the count-in as the mic hears it, in time for the first
    capture. Where the mic does not hear it, as with headphones, the latest one measured stands.
    """

    def __init__(self, mix, source, player, is_click_on_state, audio, clip_library, messenger):
        self.mix = mix
        self.source = source
        self._player = player
        self._is_click_on_state = is_click_on_state
        self._audio = audio
        self._clip_library = clip_library
        self._messenger = messenger
        self.timeline = mix_timeline_of(source, mix, LEAD_MEASURES)
        self.mic = AudioMic(audio, player, messenger, self._record)
        self.playhead_state = Store(None)
        self.clip_id_state = Store(mix.clip_id)
        self.stage_state = self.playhead_state.tap_of(lambda it: None if it is None else self._stage_of(it))
        if mix.clip_id and clip_library.read_wave(mix.clip_id):
            self.mic.set_wave(clip_library.read_wave(mix.clip_id))

    @property
    def clips(self):
        """The clips saved of the mix, newest first, its latest take aside."""
        clips = [it for it in self._clip_library.clips_of(self.mix.mix_id) if it.clip_id != self.clip_id_state.now]
        return sorted(clips, key=lambda it: it.recorded_at, reverse=True)

    async def _record(self, ending):
        if not self.timeline.captures:
            return None
        try:
            return await self._capture_session(ending)
        finally:
            self._audio.pedal.stop()
            self._audio.recorder.cancel()
            self.playhead_state.set(None)

    async def _capture_session(self, ending):
        audio, timeline, seconds_per_tick = self._audio, self.timeline, self.source.seconds_per_tick
        await audio.recorder.start()
        # play once the mic is open, so the lead-in is captured in full
        tones = self._session_tones()
        self._player.play(MusicPlan(tones, (), seconds_per_tick), 0.0)
        start_clock = audio.clock_seconds - self._player.read_seconds()
        latency = audio.latency_seconds_state.now or 0.0
        audio.pedal.start(timeline, start_clock, seconds_per_tick, latency)
        is_listened = False
        # the last sounds arrive a round trip after the session ends
        end = start_clock + timeline.end_tick * seconds_per_tick + latency + TAIL_SECONDS
        while audio.clock_seconds < end and not ending.is_set():
            tick = (audio.clock_seconds - start_clock) / seconds_per_tick
            self.playhead_state.set(tick)
            if not is_listened and tick >= timeline.captures[0].window_tick:
                is_listened = True
                measured = self._latency_of_count(tones, start_clock)
                if measured is not None:
                    latency = measured
                    end = start_clock + timeline.end_tick * seconds_per_tick + latency + TAIL_SECONDS
                    audio.pedal.tune(latency)
                    audio.latency_seconds_state.set(latency)
            await audio.next_block()
        end_tick = min((audio.clock_seconds - latency - start_clock) / seconds_per_tick, timeline.end_tick)
        self._player.stop()
        captured = await audio.recorder.stop()
        if end_tick <= timeline.performance_tick:
            return None
        is_early = end_tick < timeline.end_tick
        wave = self.render_wave(MusicWave(captured.pcm, start_clock - captured.start_clock + latency), end_tick if is_early else None)
        bars = math.ceil((end_tick - timeline.performance_tick) / self.source.meter.measure_ticks)
        clip = Clip(self.clip_id_state.now or str(uuid.uuid4()), self.source.bpm, self.source.meter, self.source.sounding_key,
                    bars, wave.lead_seconds, datetime.datetime.now().isoformat(timespec="seconds"), self.mix.mix_id)
        self._clip_library.save_clip(clip, wave.wave)
        self.clip_id_state.set(clip.clip_id)
        return wave.wave

    def _latency_of_count(self, tones, start_clock):
        """The seconds after it sounds that the mic hears the count-in, or `None` when it does not, as with headphones."""
        rate = self._audio.sample_rate
        first = self.timeline.captures[0]
        counted = tuple(it for it in tones if isinstance(it, DrumTone) and it.start_tick < first.window_tick)
        sound = self._player.render(MusicPlan(counted, (), self.source.seconds_per_tick)).samples
        captured = self._audio.recorder.heard_so_far()
        count_clock = start_clock + counted[0].start_tick * self.source.seconds_per_tick
        heard = captured.pcm.samples[round((count_clock - captured.start_clock) * rate):]
        arrival = arrival_of(sound[:len(heard)], heard, round(MAX_LATENCY_SECONDS * rate))
        return None if arrival is None else arrival / rate

    def render_wave(self, wave, end_tick=None):
        """
        The mix of [wave], a session's whole recording with its tick 0 its lead into it, with each capture added wherever
        it plays again, cropped to where the mix begins and to [end_tick] when the session was stopped there.
        """
        timeline, seconds_per_tick = self.timeline, self.source.seconds_per_tick
        starts = []
        for capture in timeline.captures:
            from_seconds = wave.lead_seconds + capture.window_tick * seconds_per_tick
            to_seconds = wave.lead_seconds + (capture.start_tick + capture.ticks) * seconds_per_tick
            piece = MusicWave(wave.wave.sliced_of(from_seconds, to_seconds), capture.pickup_ticks * seconds_per_tick)
            starts += [(tick, piece) for tick in capture.play_ticks]
        plan = MusicPlan((), ((0, wave), *starts), seconds_per_tick)
        rendered = self._player.render(plan)
        crop_tick = timeline.captures[0].window_tick if self.mix.is_captured else timeline.performance_tick - self.source.pickup
        seconds_at = lambda tick: (tick - plan.first_tick) * seconds_per_tick
        end_seconds = rendered.duration_seconds if end_tick is None else seconds_at(end_tick)
        cropped = rendered.sliced_of(seconds_at(crop_tick), end_seconds)
        return MusicWave(cropped, (timeline.performance_tick - crop_tick) * seconds_per_tick)

    async def calibrate(self):
        if self._audio.recorder.is_recording_state.now:
            return
        self.mic.stop()
        problem = await self._audio.calibrate(self._player)
        if problem:
            self._messenger.deliver_problem(problem)
        elif self._audio.is_calibrated_state.now:
            self._messenger.deliver_success("Calibrated")

    def play_clip(self, clip_id):
        self.mic.stop()
        clip, wave = self._clip_library.read_clip(clip_id), self._clip_library.read_wave(clip_id)
        if clip:
            self._player.play(MusicPlan((), ((0, MusicWave(wave, clip.lead_seconds)),), self.source.seconds_per_tick))

    def remove_clip(self, clip_id):
        self._clip_library.remove_clip(clip_id)

    def save_wave(self):
        """Saves a copy of the mix's latest take to the clip library."""
        clip, wave = self._clip_library.read_clip(self.clip_id_state.now), self.mic.wave_state.now
        if clip and wave:
            self._clip_library.save_clip(replace(clip, clip_id=str(uuid.uuid4())), wave)
            self._messenger.deliver_success("Saved")

    def stage_label(self):
        stage = self.stage_state.now
        if stage is None:
            return "Ready"
        if isinstance(stage, int):
            capture = self.timeline.captures[stage]
            return f"Capture {stage + 1} · {self.source.track_of(capture.track_id).name_of(capture.notation_id)}"
        return stage

    def _stage_of(self, tick):
        """`Lead-in`, the index of a capture, or `Performance`."""
        if tick >= self.timeline.performance_tick - self.source.pickup:
            return "Performance"
        index = sum(tick >= it.window_tick for it in self.timeline.captures) - 1
        return "Lead-in" if index < 0 else index

    def _session_tones(self):
        first = self.timeline.captures[0]
        tones = [*drummer_layer_of(self.source.meter, self.timeline.click_end_tick - first.start_tick, self._is_click_on_state.now)]
        midi = self.source.first_tone_of(first.track_id)
        if midi is not None:
            tones += guide_layer_of(self.source.meter, midi)
        tones = [replace(it, start_tick=it.start_tick + first.start_tick) for it in tones]
        guided_ids = {it.notation_id for it in self.mix.items if it.is_guided}
        for capture in self.timeline.captures:
            if capture.notation_id in guided_ids:
                notes = self.source.track_of(capture.track_id).notes[capture.notation_id]
                tones += [NoteTone(capture.start_tick + it.tick, it.ticks, it.midi) for it in notes]
        return tuple(tones)
