"""Tests of the sunrise voyage: moon stashes popped, committed or tossed, in a repository and the one nested in it."""
import re
import unittest

from harness import Ship, write


class SunriseTest(Ship):

    def setUp(self):
        super().setUp()
        self.stash("Foo fix")
        self.stash("Foo tests (with moon: Foo fix)", repo="server")
        self.stash("Bar fix", text="three\n")
        write(self.path("logs/moon/stashes/foo.md"), "# Foo fix\n\n## Problem\n\nFoo is broken.\n\n## Impact\n\n- guard: It holds.\n\n## Pairs\n\n- Foo tests\n\n## Closes\n\n`docs/bounty/first-voyage/foo.md`\n")
        write(self.path("logs/moon/stashes/bar.md"), "# Bar fix\n\n## Problem\n\nBar is broken.\n\n## Closes\n\n`docs/bounty/bar.md`\n")

    def sunrise(self):
        return re.match(r"(sunrise-[\d-]+): 2 stashes", self.bonvoya("sunrise", "Foo fix")).group(1)

    def test_the_stashes_are_charted_and_the_voyage_before_waits(self):
        name = self.sunrise()
        self.assertEqual(["Foo fix", "Bar fix"], list(self.items(name)), "the one named comes first, and a pair is no item of its own")
        self.assertEqual("docs/bounty/first-voyage/foo.md", self.items(name)["Foo fix"]["doc"])
        self.assertEqual(("planned", "first"), (self.data("first")["status"], self.data(name)["resumes"]))

    def test_a_stash_pops_with_its_pair(self):
        name = self.sunrise()
        self.bonvoya("focus", "stash", "Foo fix")
        self.assertEqual(("two\n", "two\n"), (self.read("notes.txt"), self.read("server/notes.txt")))
        level = self.stack()[-1]
        self.assertEqual((["guard: It holds."], {".", "server"}), (level["impact"], {it["repo"] for it in level["stashes"]}))
        self.assertEqual("underway", self.items(name)["Foo fix"]["status"])
        self.assertEqual(["moon: Bar fix"], re.findall(r"moon: .*", self.git("stash", "list")))

    def test_a_dirty_tree_pops_nothing(self):
        self.sunrise()
        write(self.path("server/notes.txt"), "mine\n")
        self.assertIn("nothing was popped", self.refused("focus", "stash", "Foo fix"))
        self.assertEqual(2, len(self.git("stash", "list").splitlines()))
        self.assertEqual("mine\n", self.read("server/notes.txt"))

    def test_a_stash_committed_files_its_bounty(self):
        name = self.sunrise()
        self.bonvoya("focus", "stash", "Foo fix")
        self.bonvoya("focus", "pop", "--done", "--summary", "Fixed.", "--commit", "fixed foo")
        self.assertEqual("done", self.items(name)["Foo fix"]["status"])
        self.assertFalse(self.exists("docs/bounty/first-voyage/foo.md"))
        self.assertEqual(["done", "open"], [it["status"] for it in self.stack()[-1]["sweep"]])

    def test_a_stash_tossed_leaves_its_bounty_open(self):
        name = self.sunrise()
        self.bonvoya("focus", "stash", "Bar fix")
        self.bonvoya("focus", "pop", "--toss")
        self.assertEqual("dropped", self.items(name)["Bar fix"]["status"])
        self.assertTrue(self.exists("docs/bounty/bar.md"))
        self.assertIn(("tossed", "Bar fix"), self.logged())

    def test_only_a_stash_is_tossed(self):
        self.sunrise()
        self.bonvoya("focus", "item", "Something else")
        self.refused("focus", "pop", "--toss")
        self.assertEqual("Something else", self.stack()[-1]["name"])

    def test_finishing_resumes_the_voyage_before(self):
        name = self.sunrise()
        self.assertIn("first is underway again", self.bonvoya("finish", name))
        self.assertEqual(("complete", "underway"), (self.data(name)["status"], self.data("first")["status"]))
        self.assertEqual([], self.stack())

    def test_a_stash_without_a_sheet_stops_the_sunrise(self):
        self.stash("Baz fix", text="four\n")
        self.assertIn("Baz fix", self.refused("sunrise"))
        self.assertEqual("underway", self.data("first")["status"])


if __name__ == "__main__":
    unittest.main()
