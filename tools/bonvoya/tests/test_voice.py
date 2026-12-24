"""Tests of the ear's turns: what it hears is text here, as Whisper would write it. They need numpy, which the venv of the
ear has: `data/voice/venv/bin/python -m unittest discover tools/bonvoya/tests`."""
import os
import sys
import time
import unittest

try:
    import numpy as np
except ImportError:
    raise unittest.SkipTest("numpy is not here; run on the venv of the ear")

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
import voice


class EarTest(unittest.TestCase):

    def setUp(self):
        self.ear = voice.Ear()

    def test_speech_without_the_wake_word_is_not_sent(self):
        self.assertIsNone(self.ear.take("This is just me talking to the cat. Over."))
        self.assertEqual("wake", self.ear.mode())

    def test_a_turn_opened_by_the_wake_word_is_sent_on_over_without_either(self):
        self.assertIsNone(self.ear.take("Leadline, take a look at the claims list."))
        self.assertEqual("turn", self.ear.mode())
        self.assertEqual("take a look at the claims list. Hmm, the reports too", self.ear.take("Hmm, the reports too. Over."))

    def test_the_wake_word_is_heard_as_two_words(self):
        self.assertEqual("check the log", self.ear.take("Hey, lead line, check the log. Over.").strip())

    def test_over_inside_a_sentence_does_not_end_the_turn(self):
        self.ear.take("Leadline, the job is over budget")
        self.assertEqual("turn", self.ear.mode(), "only an utterance that ends in over should send")

    def test_a_follow_up_needs_no_wake_word(self):
        self.ear.take("Leadline, first thing. Over.")
        self.assertEqual("follow", self.ear.mode())
        self.assertEqual("And what about events", self.ear.take("And what about events? Over."))

    def test_a_follow_up_window_closes(self):
        self.ear.take("Leadline, first thing. Over.")
        self.ear.follow_until = time.time() - 1
        self.assertIsNone(self.ear.take("And what about events? Over."), "after the window, the wake word is needed again")

    def test_greenlight_alone_sends_a_bare_greenlight(self):
        self.assertEqual("greenlight", self.ear.take("Greenlight."))
        self.assertEqual("greenlight", self.ear.sent_kind)

    def test_greenlight_ends_a_turn_with_its_words(self):
        self.ear.take("Leadline, looks good to me.")
        self.assertEqual("looks good to me. Ship it", self.ear.take("Ship it, green light."))
        self.assertEqual("greenlight", self.ear.sent_kind)

    def test_over_after_a_greenlight_sends_words_again(self):
        self.ear.take("Greenlight.")
        self.ear.take("Leadline, one more thing. Over.")
        self.assertEqual("voice", self.ear.sent_kind, "a turn ended by over should not be a greenlight")

    def test_a_dropped_turn_is_not_sent_by_a_later_over(self):
        self.ear.take("Leadline, typed this out instead.")
        self.ear.drop()
        self.assertEqual("follow", self.ear.mode())
        self.assertEqual("Something new", self.ear.take("Something new. Over."), "the dropped words should not come along")

    def test_opening_a_turn_needs_no_wake_word(self):
        self.ear.open()
        self.assertEqual("Opened by the mic", self.ear.take("Opened by the mic. Over."))


class LoudnessTest(unittest.TestCase):

    def test_room_tone_is_below_the_gate_and_speech_above_it(self):
        rng = np.random.default_rng(1)
        room = (rng.standard_normal(16000) * 0.005).astype(np.float32)
        speech = room.copy()
        speech[4000:8000] += (np.sin(np.arange(4000) / 8) * 0.2).astype(np.float32)
        self.assertLess(voice.loudness_peak(room), voice.QUIET_PEAK)
        self.assertGreater(voice.loudness_peak(speech), voice.QUIET_PEAK)


if __name__ == "__main__":
    unittest.main()
