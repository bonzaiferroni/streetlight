"""Tests of the page in a browser: each kind of level and each page is drawn, and what is pressed reaches the agent. They
need Chrome and the Playwright of tools/promo, and are skipped without them."""
import json
import os
import shutil
import subprocess
import unittest

from harness import BONVOYA, Ship, write

PROMO = os.path.join(BONVOYA, "../promo/")


@unittest.skipUnless(shutil.which("node") and shutil.which("google-chrome") and os.path.isdir(os.path.join(PROMO, "node_modules/playwright")), "no browser to look with")
class PageTest(Ship):

    def look(self, harbor, *looks):
        """The text of the page after each look, which must go without an error."""
        shown = subprocess.run(["node", os.path.join(BONVOYA, "tests/page.mjs"), harbor.home, json.dumps(looks)],
                               env={**os.environ, "PLAYWRIGHT_FROM": os.path.abspath(PROMO) + "/"}, capture_output=True, text=True, timeout=60)
        self.assertEqual(0, shown.returncode, shown.stderr)
        seen = json.loads(shown.stdout)
        self.assertEqual([], seen["errors"])
        return seen["texts"]

    def test_the_overview_and_a_voyage_are_drawn(self):
        with self.harbor() as harbor:
            overview, first, second = self.look(harbor, {}, {"hash": "#first"}, {"hash": "#second"})
        self.assertIn("Join the voyage", overview)
        self.assertIn("0 of 3 settled", first)
        self.assertIn("This voyage is not the one underway.", second)

    def test_each_level_is_drawn_and_its_greenlight_heard(self):
        write(self.path("draft.md"), "First.")
        with self.harbor() as harbor:
            for command, seen in ((["parlay", "What next?", "--bounty", "Bar fix"], "Set sail"),
                                  (["bounty", "Foo fix", "--sweep", "One"], "Set sail on the sweep"),
                                  (["ask", "Which?", "--option", "This: the first"], "the first"),
                                  (["roll", "Terms", self.path("draft.md")], "Send for a reroll"),
                                  (["item", "One", "--cargo", "`fun one()`", "--impact", "ui: It shows.", "--ask", "Which? **Recommendation:** this."], "LEADLINE RECOMMENDS")):
                self.bonvoya("focus", *command)
                self.assertIn(seen, self.look(harbor, {"hash": "#first"})[0])
            self.assertIn("Greenlit.", self.look(harbor, {"hash": "#first", "fill": "Fair winds", "press": "Greenlight"})[0])
            about = self.stack()[-1]["id"]
            self.assertEqual(f"greenlight {about} (One): 1. Aye, as recommended.\nFair winds\n", self.bonvoya("await"))
            self.bonvoya("focus", "pop", "--done", "--summary", "It is done.", "--call", "A guess.")
            self.bonvoya("focus", "review")
            self.assertIn("A guess.", self.look(harbor, {"hash": "#first"})[0])

    def test_a_selected_passage_is_removed_at_once(self):
        write(self.path("draft.md"), "Keep **this** line. Drop this line.\n\n* Drop this line.")
        self.bonvoya("focus", "roll", "Terms", self.path("draft.md"))
        with self.harbor() as harbor:
            shown = self.look(harbor, {"hash": "#first", "select": "Drop this line.", "press": "Remove from the text"}, {"hash": "#first"})[1]
        self.assertEqual("Keep **this** line. Drop this line.", self.stack()[-1]["versions"][-1])
        self.assertIn("Removed: Drop this line.", shown)
        self.assertIn("Awaiting yer word", shown)

    def test_a_moon_voyage_is_drawn_and_steered(self):
        write(self.path("docs/bounty/moon-foo.md"), "# Foo of the moon\n")
        self.moon("start", "Foo tests", "--tokens", "1000")
        id = self.data("fleet")["moons"][-1]
        self.moon("begin", "Foo walk", "The path of foo.", "--kind", "walk")
        self.moon("step", "Opens", "--turn", "it stuck")
        self.moon("bounty", "moon-foo", "It wants foo.")
        self.moon("ask", "Which?", "This.")
        with self.harbor() as harbor:
            feed, _, _, bounty, overview = self.look(harbor, {"hash": f"#{id}"}, {"hash": f"#{id}", "press": "Skip"}, {"hash": f"#{id}", "press": "Aye, as recommended"},
                                                     {"hash": f"#{id}/doc/moon-foo"}, {})
        self.assertIn("Waiting on ye: 1 question, 1 bounty to sort.", feed)
        self.assertIn("it stuck", feed)
        self.assertIn("Foo of the moon", bounty)
        self.assertIn("Working on Foo walk", overview)
        self.assertEqual("steer Foo walk: skip it, and move on\nanswer 1 (Which?): Aye, as recommended.\n", self.moon("replies", "--new"))


if __name__ == "__main__":
    unittest.main()
