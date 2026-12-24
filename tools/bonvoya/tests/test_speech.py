"""Tests of what is said: the agent's replies, written as speech for the page, and a spoken turn of the navigator's."""
import os
import unittest

from harness import Ship, write


class SpeechTest(Ship):

    def setUp(self):
        super().setUp()
        # stands in for Kokoro, which takes seconds and a model
        write(self.path("tools/bonvoya/voiceSay.py"), "#!/usr/bin/env python3\nimport sys\nopen(sys.argv[2], 'w').write(sys.argv[1])\n")
        os.chmod(self.path("tools/bonvoya/voiceSay.py"), 0o755)

    def test_a_reply_is_of_the_level_on_deck(self):
        self.bonvoya("say", "Ahoy")
        self.bonvoya("focus", "bounty", "Foo fix")
        self.bonvoya("say", "Aye")
        lines = self.data("spoken")["lines"]
        self.assertEqual([(1, "Ahoy", None), (2, "Aye", self.stack()[-1]["id"])], [(it["seq"], it["text"], it["about"]) for it in lines])
        self.assertEqual("Aye", self.read("logs/bonvoya/voice/2.wav"))

    def test_only_the_last_lines_are_kept(self):
        self.python("from core import speech\nspeech.SPOKEN_KEPT = 2\nfor it in 'abc': speech.say_on_page(it)")
        self.assertEqual(["b", "c"], [it["text"] for it in self.data("spoken")["lines"]])
        self.assertEqual(["2.wav", "3.wav"], sorted(os.listdir(self.path("logs/bonvoya/voice"))))

    def test_a_spoken_greenlight_with_nothing_on_deck_is_words(self):
        self.python("from core import harbor\nharbor.take_turn('greenlight', True, '')")
        self.assertEqual("voice: greenlight\n", self.bonvoya("await"))
        self.bonvoya("focus", "bounty", "Foo fix")
        about = self.stack()[-1]["id"]
        self.python(f"from core import harbor\nharbor.take_turn('ship it', True, '{about}')")
        self.assertEqual(f"greenlight {about} (Foo fix): ship it\n", self.bonvoya("await"))


if __name__ == "__main__":
    unittest.main()
