"""Tests of the charts: items marked, voyages sailed, the log, and the bounties that go with their items."""
import unittest

from harness import Ship


class VoyagesTest(Ship):

    def test_an_item_is_marked_by_part_of_its_name(self):
        self.bonvoya("partial", "bar", "Half of it.")
        self.assertEqual(("partial", "Half of it."), (self.items("first")["Bar fix"]["status"], self.items("first")["Bar fix"]["note"]))

    def test_a_name_that_fits_two_items_marks_neither(self):
        self.assertIn("several items match 'fix'", self.refused("done", "fix"))
        self.assertEqual({"open"}, {it["status"] for it in self.items("first").values()})

    def test_one_item_is_underway_at_a_time(self):
        self.bonvoya("underway", "Foo fix")
        self.bonvoya("underway", "Bar fix")
        self.assertEqual(("open", "underway"), (self.items("first")["Foo fix"]["status"], self.items("first")["Bar fix"]["status"]))

    def test_a_voyage_is_planned_and_filled(self):
        self.bonvoya("new", "third", "Third voyage", "The third.", "koala")
        self.bonvoya("leg", "Only leg", "koala", "-v", "third")
        self.bonvoya("add", "Only", "Baz", "Baz it is.", "--doc", "docs/bounty/bar.md", "-v", "third")
        self.bonvoya("link", "Baz", "The page", "/baz", "-v", "third")
        self.bonvoya("link", "Baz", "The page", "/baz/2", "-v", "third")
        self.assertEqual({"name": "Baz", "gist": "Baz it is.", "status": "open", "doc": "docs/bounty/bar.md", "links": [{"name": "The page", "path": "/baz/2"}]},
                         self.items("third")["Baz"])
        self.assertIn("third: Third voyage [planned] 0/1", self.bonvoya("show"))

    def test_a_voyage_takes_no_name_of_another_file_and_no_unknown_route(self):
        for name in ("first", "focus", "moon-x", "Third"):
            self.refused("new", name, "Name", "Gist.", "koala")
        self.assertIn("no trade route", self.refused("new", "third", "Name", "Gist.", "nowhere"))
        self.assertEqual(["first", "second"], self.data("fleet")["voyages"])

    def test_sailing_clears_the_deck_of_the_voyage_before(self):
        self.bonvoya("focus", "bounty", "Foo fix")
        self.bonvoya("sail", "second")
        self.assertEqual(("planned", "underway"), (self.data("first")["status"], self.data("second")["status"]))
        self.assertEqual(("second", []), (self.data("focus")["voyage"], self.stack()))

    def test_sailing_the_voyage_underway_keeps_its_deck(self):
        self.bonvoya("focus", "bounty", "Foo fix")
        self.bonvoya("sail", "first")
        self.assertEqual(["Foo fix"], [it["name"] for it in self.stack()])

    def test_a_missing_chart_is_refused(self):
        self.assertIn("no such chart", self.refused("sail", "nowhere"))
        self.assertEqual("underway", self.data("first")["status"], "a voyage that is not there should not stop the one underway")

    def test_many_writers_of_the_log_lose_no_line(self):
        started = [self.start("bonvoya", "log", "added", "foo") for _ in range(12)]
        for process in started:
            process.communicate(timeout=60)
        self.assertEqual([("added", "foo")] * 12, self.logged())

    def test_many_marks_at_once_are_all_kept(self):
        items = [{"name": f"Item {i:02}", "gist": "", "status": "open"} for i in range(10)]
        self.chart("first", {**self.data("first"), "legs": [{"name": "Only", "items": items}]})
        for process in [self.start("bonvoya", "partial", it["name"]) for it in items]:
            process.communicate(timeout=60)
        self.assertEqual({"partial"}, {it["status"] for it in self.items("first").values()})


class BountiesTest(Ship):

    def test_a_settled_item_deletes_its_bounty_and_a_reopened_one_brings_it_back(self):
        self.assertIn("deleted docs/bounty/first-voyage/foo.md", self.bonvoya("done", "Foo fix"))
        self.assertFalse(self.exists("docs/bounty/first-voyage/foo.md"))
        self.assertEqual("foo", self.data("log")[-1]["bounties"][0])
        self.commit("fixed foo")
        self.bonvoya("open", "Foo fix")
        self.assertIn(("reopened", "foo"), self.logged())
        self.assertEqual("# Foo\n", self.read("docs/bounty/first-voyage/foo.md"), "it goes back to the folder of its voyage")

    def test_a_bounty_reopened_before_its_deletion_is_committed_comes_back(self):
        self.bonvoya("done", "Foo fix")
        self.bonvoya("open", "Foo fix")
        self.assertEqual("# Foo\n", self.read("docs/bounty/first-voyage/foo.md"))

    def test_a_bounty_git_does_not_hold_as_it_is_stays(self):
        self.assertIn("is kept", self.bonvoya("done", "Hole"))
        self.assertTrue(self.exists("docs/bounty/whisper/hole.md"))
        with open(self.path("docs/bounty/first-voyage/foo.md"), "a") as file:
            file.write("More.\n")
        self.assertIn("is kept", self.bonvoya("dropped", "Foo fix"))
        self.assertTrue(self.exists("docs/bounty/first-voyage/foo.md"))

    def test_a_bounty_that_is_not_there_is_not_logged(self):
        self.assertIn("no bounty 'nothing'", self.refused("log", "added", "foo", "nothing"))
        self.assertFalse(self.exists("logs/bonvoya/log.js"))


if __name__ == "__main__":
    unittest.main()
