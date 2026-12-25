"""Tests of the bell: when it rings, and that it is a sound."""
import os
import time
import unittest
import wave

from harness import Ship, write


class ChimesTest(Ship):

    def setUp(self):
        super().setUp()
        write(self.path("player"), f"#!/bin/sh\nbasename \"$1\" .wav >> {self.path('rung')}\n")
        os.chmod(self.path("player"), 0o755)

    def rung(self, count):
        """What has rung, once [count] have, since the command does not wait for the player."""
        for _ in range(100):
            heard = self.read("rung").split() if self.exists("rung") else []
            if len(heard) >= count > 0:
                break
            time.sleep(0.02)
        return heard

    def test_it_rings_for_what_wants_the_navigator(self):
        self.chart("config", {"bell": True})
        self.moon("start", "Foo tests", "--tokens", "1000")
        self.moon("begin", "Foo walk", "The path of foo.")
        self.moon("done", "All held.")
        self.moon("ask", "Which?", "This.")
        self.assertEqual(["wanted"], self.rung(1), "an item begun or finished rings nothing")
        self.bonvoya("focus", "bounty", "Foo fix")
        self.rung(2)
        self.moon("end", "Over.")
        self.assertEqual(["wanted", "wanted", "watch"], self.rung(3))

    def test_it_is_silent_until_turned_on(self):
        self.bonvoya("focus", "bounty", "Foo fix")
        time.sleep(0.2)
        self.assertEqual([], self.rung(0))

    def test_a_ring_is_a_sound_that_does_not_clip(self):
        self.bonvoya("ring", "wanted")
        self.assertEqual(["wanted"], self.rung(1))
        with wave.open(self.path("logs/bonvoya/chimes/wanted.wav")) as file:
            samples = memoryview(file.readframes(file.getnframes())).cast("h")
            self.assertGreater(file.getnframes() / file.getframerate(), 2)
        self.assertTrue(3000 < max(samples) < 32767)


if __name__ == "__main__":
    unittest.main()
