"""Tests of the Moon Log: a voyage from its start to its end, and the replies given on its page."""
import unittest

from harness import Ship, write


class MoonTest(Ship):

    def setUp(self):
        super().setUp()
        self.moon("start", "Foo tests", "--tokens", "1000", "--item", "Foo walk")
        self.id = self.data("fleet")["moons"][-1]

    def test_a_quest_is_taken_from_start_to_stash(self):
        self.moon("begin", "Foo walk", "The path of foo.", "--kind", "walk")
        self.moon("step", "Opens")
        self.moon("step", "Closes", "--turn", "it stuck")
        self.assertIn("held by an item", self.refused("done", "All held.", "--stash", ".", script="moon"))
        self.stash("Foo fix")
        self.moon("done", "All held.", "--stash", ".")
        item = self.data(self.id)["items"][0]
        self.assertEqual(("done", "partial", "walk"), (item["status"], item["outcome"], item["kind"]))
        with self.harbor() as harbor:
            status, text = harbor.get(f"/work/{item['stashes'][0]['hash']}")
            self.assertEqual(200, status)
            self.assertIn("+two", text)
            self.assertEqual(404, harbor.get("/work/" + self.git("rev-parse", "--short", "HEAD").strip())[0], "only work a voyage names is shown")

    def test_a_stash_belongs_to_one_quest(self):
        self.stash("Foo fix")
        for name in ("Foo walk", "Bar walk"):
            self.moon("begin", name, "The path of foo.")
            if name == "Foo walk":
                self.moon("done", "All held.", "--stash", ".")
        self.assertIn("held by an item", self.refused("done", "All held.", "--stash", ".", script="moon"))

    def test_a_shot_outside_the_served_folders_is_refused(self):
        self.moon("begin", "Foo walk", "The path of foo.")
        self.refused("step", "Opens", "--shot", "/etc/passwd", script="moon")
        self.assertNotIn("steps", self.data(self.id)["items"][0])

    def test_replies_are_told_once(self):
        write(self.path("docs/bounty/moon-foo.md"), "# Foo\n")
        self.moon("bounty", "moon-foo", "It wants foo.")
        self.moon("ask", "Which?", "This.")
        self.moon("begin", "Foo walk", "The path of foo.")
        with self.harbor() as harbor:
            for kind, about, text in (("verdict", "moon-foo", "keep"), ("answer", "1", "That."), ("steer", "Foo walk", "skip"), ("message", "", "Fair winds")):
                self.assertEqual(204, harbor.post("/replies", {"moon": self.id, "kind": kind, "about": about, "text": text}), kind)
            self.assertEqual(400, harbor.post("/replies", {"moon": self.id, "kind": "verdict", "about": "moon-bar", "text": "keep"}))
            self.assertEqual(400, harbor.post("/replies", {"moon": "first", "kind": "message", "about": "", "text": "x"}))
        told = self.moon("replies", "--new")
        for line in ("steer Foo walk: skip it, and move on", "verdict moon-foo: keep", "answer 1 (Which?): That.", "word: Fair winds"):
            self.assertIn(line, told)
        self.assertEqual("", self.moon("replies", "--new"))
        self.assertIn("keep     moon-foo", self.moon("replies"))

    def test_a_reply_taken_back_is_told(self):
        self.moon("ask", "Which?", "This.")
        with self.harbor() as harbor:
            harbor.post("/replies", {"moon": self.id, "kind": "answer", "about": "1", "text": "That."})
            self.moon("replies", "--new")
            harbor.post("/replies", {"moon": self.id, "kind": "answer", "about": "1", "text": ""})
        self.assertEqual("answer 1 (Which?): taken back\n", self.moon("replies", "--new"))

    def test_a_voyage_ends_once_nothing_is_underway(self):
        self.moon("begin", "Foo walk", "The path of foo.")
        self.refused("end", "Over.", script="moon")
        self.moon("done", "Held.")
        self.moon("end", "Over.", "--first", "Foo")
        self.assertEqual("Over.", self.data(self.id)["summary"])
        self.assertIn("no moon voyage is underway", self.refused("note", "More", script="moon"))

    def test_a_second_voyage_of_the_day_takes_a_number(self):
        self.moon("end", "Over.")
        self.moon("start", "Bar tests", "--tokens", "1000")
        self.assertEqual([self.id, f"{self.id}-2"], self.data("fleet")["moons"])


if __name__ == "__main__":
    unittest.main()
