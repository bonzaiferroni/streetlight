"""Runs whole sessions through the simulated room, as fast as it can. Run as `python -m unittest`."""
import asyncio
import unittest

import numpy as np

from audio_mic import AudioMic
from mix_session import ClipLibrary, MixSession
from music import Mix, MixNotation, demo_music
from music_player import MusicPlayer
from sound_card import SimulatedCard, SimulatedMusician
from studio_audio import StudioAudio
from tap import Messenger, Store


class Studio:
    """A session of a demo mix in a simulated room. Use it with `async with`, which runs the room's clock."""

    def __init__(self, items, is_captured=False, bleed=0.0, latency_seconds=0.05, latency_frames=800, noise=0.0):
        self.source = demo_music()
        self.card = SimulatedCard(bleed=bleed, latency_frames=latency_frames, noise=noise)
        self.audio = StudioAudio(self.card, latency_seconds)
        self.player = MusicPlayer(self.audio)
        self.card.musician = SimulatedMusician(self.player, self.source)
        self.card.musician.audio = self.audio
        self.messenger, self.library = Messenger(), ClipLibrary()
        self.session = MixSession(Mix("mix", "Mix", items, is_captured), self.source, self.player, Store(True), self.audio, self.library, self.messenger)

    async def __aenter__(self):
        self._run = asyncio.create_task(self.audio.run())
        return self

    async def __aexit__(self, *_):
        self._run.cancel()

    async def until(self, stage):
        while self.session.stage_label() != stage:
            await self.audio.next_block()

    async def seconds(self, count):
        end = self.audio.clock_seconds + count
        while self.audio.clock_seconds < end:
            await self.audio.next_block()


BASS, CHORDS = MixNotation("bass-a"), MixNotation("chords-a")


def likeness(a, b):
    count = min(len(a), len(b))
    return float(np.corrcoef(a[:count], b[:count])[0, 1])


class MixSessionTest(unittest.IsolatedAsyncioTestCase):

    async def test_each_capture_sounds_wherever_its_track_plays_it(self):
        async with Studio((BASS, CHORDS)) as studio:
            studio.session.mic.record()
            await studio.session.mic.join()
            wave, rate = studio.session.mic.wave_state.now, studio.audio.sample_rate
            self.assertEqual([], studio.messenger.messages)
            # the whole song as its tracks are written, the melody played live
            expected = np.zeros(round(studio.source.duration * studio.source.seconds_per_tick * rate), np.float32)
            for track in studio.source.tracks:
                for span in track.notations:
                    for note in track.notes[span.notation_id]:
                        voice = studio.player.synth.voice(note.midi, note.ticks * studio.source.seconds_per_tick) * 0.5
                        at = round((span.start + note.tick) * studio.source.seconds_per_tick * rate)
                        expected[at:at + len(voice)] += voice[:len(expected) - at]
            # a millisecond either way is the rounding of a tick
            best = max(likeness(expected[16:], wave.samples[16 + shift:]) for shift in range(-16, 17))
            self.assertGreater(best, 0.98)

    async def test_a_session_stopped_before_its_performance_keeps_nothing(self):
        async with Studio((BASS,)) as studio:
            studio.session.mic.record()
            await studio.until("Capture 1 · Walk")
            studio.session.mic.stop()
            await studio.session.mic.join()
            self.assertIsNone(studio.session.mic.wave_state.now)
            self.assertIsNone(studio.session.clip_id_state.now)
            self.assertEqual("Idle", studio.session.mic.phase_state.now)
            self.assertFalse(studio.player.is_playing_state.now)

    async def test_a_session_stopped_in_its_performance_keeps_what_was_played(self):
        async with Studio((BASS,)) as studio:
            studio.session.mic.record()
            await studio.until("Performance")
            await studio.seconds(4)
            studio.session.mic.stop()
            await studio.session.mic.join()
            self.assertAlmostEqual(4, studio.session.mic.wave_state.now.duration_seconds, delta=0.15)

    async def test_a_captured_mix_keeps_its_captures_before_the_performance(self):
        async with Studio((BASS,), is_captured=True) as studio:
            studio.session.mic.record()
            await studio.session.mic.join()
            clip = studio.library.read_clip(studio.session.clip_id_state.now)
            capture_seconds = 16 * 60 / studio.source.bpm
            self.assertAlmostEqual(capture_seconds, clip.lead_seconds, places=3)

    async def test_calibration_finds_the_round_trip(self):
        async with Studio((BASS,), bleed=0.3, latency_seconds=None) as studio:
            await studio.session.calibrate()
            self.assertEqual("Calibrated", studio.messenger.messages[-1]["text"])
            self.assertAlmostEqual(0.05, studio.audio.latency_seconds_state.now, delta=0.001)

    async def test_calibration_without_speakers_gives_the_problem(self):
        async with Studio((BASS,), latency_seconds=None) as studio:
            await studio.session.calibrate()
            self.assertEqual("problem", studio.messenger.messages[-1]["kind"])
            self.assertFalse(studio.audio.is_calibrated_state.now)


class CountInTest(unittest.IsolatedAsyncioTestCase):

    async def latency_after_a_session(self, latency_seconds=None, **room):
        async with Studio((BASS,), latency_seconds=latency_seconds, **room) as studio:
            studio.session.mic.record()
            await studio.until("Capture 1 · Walk")
            await studio.seconds(0.2)
            latency = studio.audio.latency_seconds_state.now
            studio.session.mic.stop()
            await studio.session.mic.join()
            return latency

    async def test_the_count_in_gives_the_latency(self):
        for latency_frames in (800, 1777, 5200):
            for bleed, noise in ((0.3, 0.0), (0.05, 0.002), (0.02, 0.003)):
                with self.subTest(latency_frames=latency_frames, bleed=bleed, noise=noise):
                    latency = await self.latency_after_a_session(latency_frames=latency_frames, bleed=bleed, noise=noise)
                    self.assertIsNotNone(latency)
                    self.assertAlmostEqual(latency_frames / 16_000, latency, delta=0.001)

    async def test_a_latency_that_changed_since_the_last_session_is_corrected(self):
        # the sweep and the take of a real recording, 144 ms and then 285
        latency = await self.latency_after_a_session(latency_seconds=0.144, latency_frames=4560, bleed=0.05, noise=0.002)
        self.assertAlmostEqual(0.285, latency, delta=0.001)

    async def test_headphones_keep_the_latency_measured_before(self):
        self.assertEqual(0.144, await self.latency_after_a_session(latency_seconds=0.144, bleed=0.0, noise=0.003))

    async def test_headphones_leave_the_latency_unmeasured(self):
        self.assertIsNone(await self.latency_after_a_session(bleed=0.0, noise=0.003))
        self.assertIsNone(await self.latency_after_a_session(bleed=0.0, noise=0.0))


class AudioMicTest(unittest.IsolatedAsyncioTestCase):

    async def test_a_free_recording_is_kept_when_stopped(self):
        async with Studio((BASS,)) as studio:
            mic = AudioMic(studio.audio, studio.player, studio.messenger)
            mic.record()
            await studio.seconds(2)
            self.assertEqual("Recording", mic.phase_state.now)
            mic.stop()
            await mic.join()
            self.assertAlmostEqual(2, mic.wave_state.now.duration_seconds, delta=0.15)

    async def test_a_mic_in_use_is_not_taken(self):
        async with Studio((BASS,)) as studio:
            free = AudioMic(studio.audio, studio.player, studio.messenger)
            studio.session.mic.record()
            await studio.seconds(0.5)
            free.record()
            self.assertEqual("Idle", free.phase_state.now)
            free.stop()
            self.assertEqual("Recording", studio.session.mic.phase_state.now)

    async def test_playback_runs_to_the_end_of_the_recording(self):
        async with Studio((BASS,)) as studio:
            mic = AudioMic(studio.audio, studio.player, studio.messenger)
            mic.record()
            await studio.seconds(2)
            mic.stop()
            await mic.join()
            mic.play(1.0)
            self.assertEqual("Playing", mic.phase_state.now)
            before = studio.audio.clock_seconds
            await mic.join()
            self.assertEqual("Idle", mic.phase_state.now)
            self.assertAlmostEqual(1.1, studio.audio.clock_seconds - before, delta=0.2)


if __name__ == "__main__":
    unittest.main()
