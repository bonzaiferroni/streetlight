"""What a `StudioAudio` hears and sounds through: a simulated room, or this computer's own mic and speakers."""
import asyncio
import math

import numpy as np

BLOCK_FRAMES = 512


class SimulatedCard:
    """
    A room with no sound in it. What is played arrives back at the mic [latency_frames] later, [bleed] as loud, along
    with the playing of [musician], who plays in time with what they hear, and with [noise], the level of a hiss. It runs at [speed] times the pace of a real
    card, or as fast as it can when that is `None`.
    """

    def __init__(self, sample_rate=16_000, latency_frames=800, bleed=0.0, musician=None, speed=None, noise=0.0):
        if latency_frames < BLOCK_FRAMES:
            raise ValueError("a block must leave before it can arrive")
        self.sample_rate = sample_rate
        self.latency_frames = latency_frames
        self.bleed = bleed
        self.musician = musician
        self.speed = speed
        self.noise = noise
        self._random = np.random.default_rng(7)
        self._air = np.zeros(latency_frames, dtype=np.float32)

    async def run(self, process):
        """Hands [process] each block of the mic, and sounds what it returns."""
        loop = asyncio.get_running_loop()
        start, frame = loop.time(), 0
        while True:
            heard = self._air[:BLOCK_FRAMES].copy()
            if self.musician:
                heard = heard + self.musician(frame - self.latency_frames, BLOCK_FRAMES)
            if self.noise:
                heard = heard + self._random.normal(0, self.noise, BLOCK_FRAMES)
            played = process(heard.astype(np.float32))
            self._air = np.concatenate([self._air, played * self.bleed])[BLOCK_FRAMES:]
            frame += BLOCK_FRAMES
            ahead = start + frame / self.sample_rate / self.speed - loop.time() if self.speed else 0
            await asyncio.sleep(max(ahead, 0))


class PipeWireCard:
    """This computer's default mic and speakers, through PipeWire. The mic's blocks drive the clock."""

    def __init__(self, sample_rate=48_000):
        self.sample_rate = sample_rate

    async def run(self, process):
        options = ["--rate", str(self.sample_rate), "--channels", "1", "--format", "f32", "--latency", str(BLOCK_FRAMES), "-"]
        pipes = {"stdin": asyncio.subprocess.PIPE, "stdout": asyncio.subprocess.PIPE}
        speaker = await asyncio.create_subprocess_exec("pw-play", *options, stdin=pipes["stdin"])
        mic = await asyncio.create_subprocess_exec("pw-record", *options, stdout=pipes["stdout"])
        try:
            while True:
                data = await mic.stdout.readexactly(BLOCK_FRAMES * 4)
                speaker.stdin.write(process(np.frombuffer(data, dtype="<f4")).astype("<f4").tobytes())
                await speaker.stdin.drain()
        finally:
            for it in (mic, speaker):
                if it.returncode is None:
                    it.terminate()


class SimulatedMusician:
    """
    Plays each capture of the session on [audio] as it is written, then the part the mix leaves out over the
    performance. What it plays is rendered by [player], as a session starts.
    """

    def __init__(self, player, source):
        self.player = player
        self.source = source
        self.audio = None
        self._session = None
        self._start_frame = 0
        self._part = None

    def __call__(self, frame, count):
        session = self.audio.pedal.session if self.audio else None
        if session is not self._session:
            self._session = session
            self._part = self._part_of(session) if session else None
        if self._part is None:
            return np.zeros(count, np.float32)
        at = frame - session.start_frame
        block = np.zeros(count, np.float32)
        start, end = max(at, 0), min(at + count, len(self._part))
        if end > start:
            block[start - at:end - at] = self._part[start:end]
        return block

    def _part_of(self, session):
        timeline, rate = session.timeline, self.audio.sample_rate
        part = np.zeros(math.ceil(timeline.end_tick * session.seconds_per_tick * rate), np.float32)
        captured = {it.notation_id for it in timeline.captures}
        performed = [(timeline.performance_tick + span.start, track, span) for track in self.source.tracks
                     for span in track.notations if span.notation_id not in captured]
        captures = [(it.start_tick, self.source.track_of(it.track_id), it) for it in timeline.captures]
        for start_tick, track, span in captures + performed:
            for note in track.notes[span.notation_id]:
                voice = self.player.synth.voice(note.midi, note.ticks * session.seconds_per_tick) * 0.5
                at = round((start_tick + note.tick) * session.seconds_per_tick * rate)
                end = min(at + len(voice), len(part))
                if end > at >= 0:
                    part[at:end] += voice[:end - at]
        return part
