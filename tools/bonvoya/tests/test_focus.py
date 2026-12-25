"""Tests of the focus: the levels the agent sets, the wake an item leaves, and what the navigator sends back."""
import json
import unittest

from harness import Ship, write


class FocusTest(Ship):

    def test_a_level_replaces_those_as_deep_or_deeper(self):
        self.bonvoya("focus", "parlay", "What next?")
        self.bonvoya("focus", "bounty", "Foo fix", "--sweep", "One", "--sweep", "Two")
        self.bonvoya("focus", "item", "One")
        self.bonvoya("focus", "ask", "Which?", "--option", "This: the first", "--option", "That", "--recommend", "2")
        self.assertEqual(["parlay", "bounty", "item", "choice"], [it["kind"] for it in self.stack()])
        self.bonvoya("focus", "item", "Two")
        self.assertEqual(["What next?", "Foo fix", "Two"], [it["name"] for it in self.stack()])
        ids = [it["id"] for it in self.stack()]
        self.assertEqual(len(ids), len(set(ids)))
        self.bonvoya("focus", "parlay", "Again?")
        self.assertEqual(["Again?"], [it["name"] for it in self.stack()])

    def test_a_bounty_takes_after_the_item_of_its_name(self):
        self.bonvoya("focus", "bounty", "foo")
        level = self.stack()[-1]
        self.assertEqual(("Foo fix", "Foo is broken.", "docs/bounty/foo.md"), (level["name"], level["gist"], level["doc"]))
        self.assertEqual("underway", self.items("first")["Foo fix"]["status"])

    def test_a_question_holds_its_options(self):
        self.bonvoya("focus", "ask", "Which?", "--option", "This: the first", "--option", "That", "--recommend", "2")
        level = self.stack()[-1]
        self.assertEqual(([{"label": "This", "detail": "the first"}, {"label": "That", "detail": ""}], 1), (level["options"], level["recommended"]))
        self.refused("focus", "ask", "Which?", "--option", "This", "--recommend", "2")
        self.bonvoya("focus", "ask", "Which?", "--option", "This", "--recommend", "1")
        self.assertEqual(0, self.stack()[-1]["recommended"], "the first option is a recommendation as good as any")
        self.bonvoya("focus", "ask", "Which?")
        self.assertEqual([], self.stack()[-1]["options"])

    def test_an_item_swept_leaves_its_wake(self):
        self.bonvoya("focus", "bounty", "Foo fix", "--sweep", "One", "--sweep", "Two")
        self.bonvoya("focus", "item", "One", "--impact", "ui: It shows.", "--ask", "Which?")
        self.assertEqual("underway", self.stack()[0]["sweep"][0]["status"])
        self.bonvoya("focus", "pop", "--done", "--summary", "It is done.", "--demo", "The page", "/foo", "--commit", "did one", "--call", "A guess.")
        bounty = self.stack()[-1]
        self.assertEqual(["done", "open"], [it["status"] for it in bounty["sweep"]])
        self.assertEqual({"name": "One", "summary": "It is done.", "demos": [{"name": "The page", "path": "/foo"}], "commit": "did one", "calls": ["A guess."]}, bounty["wake"])
        self.bonvoya("focus", "wake", "--delta", "+4")
        self.assertEqual(("+4", "did one"), (self.stack()[-1]["wake"]["delta"], self.stack()[-1]["wake"]["commit"]))
        self.assertIn(("swept", "One"), self.logged())

    def test_a_review_opens_over_the_item_and_closes_back_to_it(self):
        self.bonvoya("focus", "bounty", "Foo fix", "--sweep", "One", "--sweep", "Two")
        self.bonvoya("focus", "item", "One")
        self.refused("focus", "review")
        self.bonvoya("focus", "pop", "--done", "--summary", "Done.")
        self.bonvoya("focus", "item", "Two")
        self.bonvoya("focus", "review")
        self.assertEqual(["bounty", "item", "review"], [it["kind"] for it in self.stack()])
        self.bonvoya("focus", "pop")
        self.assertEqual("Two", self.stack()[-1]["name"])

    def test_a_side_quest_is_cleared_from_over_the_focus(self):
        self.bonvoya("focus", "bounty", "Foo fix")
        self.bonvoya("porthole", "Look here", "A side quest.", "--link", "The page", "/foo", "--step", "Press it")
        self.assertTrue(self.stack()[-1]["side"])
        self.bonvoya("porthole", "--clear")
        self.assertEqual(["Foo fix"], [it["name"] for it in self.stack()])
        self.refused("porthole", "Look here", "A side quest.", "--link", "The page", "foo")

    def test_the_same_title_puts_up_the_next_version_of_a_roll(self):
        for text in ("First.", "Second."):
            with open(self.path("draft.md"), "w") as file:
                file.write(text)
            self.bonvoya("focus", "roll", "Terms", self.path("draft.md"), "--source", "terms.kt")
        level = self.stack()[-1]
        self.assertEqual((["First.", "Second."], [[]], "terms.kt"), (level["versions"], level["rounds"], level["source"]))

    def test_the_place_of_the_work_is_marked(self):
        self.bonvoya("focus", "item", "One", "--gist", "In `tools/bonvoya/realm.py` it lies.")
        self.assertEqual(["tools/bonvoya/realm.py"], self.stack()[-1]["where"])
        self.bonvoya("focus", "where", "tools/bonvoya/moon.py", "tools/bonvoya/realm.py")
        self.assertEqual(["tools/bonvoya/moon.py", "tools/bonvoya/realm.py"], self.stack()[-1]["where"])
        self.assertTrue(self.stack()[-1]["track"])
        self.assertIn("not on the map", self.refused("focus", "where", "nowhere.py"))

    def test_an_empty_focus_has_nothing_to_pop(self):
        self.assertIn("the focus is empty", self.refused("focus", "pop"))
        self.bonvoya("focus", "note", "On it")
        self.assertEqual("working: On it\n", self.bonvoya("focus"))
        self.bonvoya("focus", "clear")
        self.assertEqual("waiting\n", self.bonvoya("focus"))


class ExchangeTest(Ship):

    def test_what_the_navigator_sends_is_heard_once(self):
        self.bonvoya("focus", "bounty", "Foo fix")
        about = self.stack()[-1]["id"]
        with self.harbor() as harbor:
            self.assertEqual(204, harbor.post("/events", {"kind": "greenlight", "about": about, "text": "1. Aye."}))
        self.assertEqual(f"greenlight {about} (Foo fix): 1. Aye.\n", self.bonvoya("await"))
        self.assertEqual(("working", 1), (self.data("focus")["state"], self.data("heard")["count"]))
        self.assertIn(("navigator", "greenlit Foo fix"), self.logged())

    def test_an_event_about_nothing_on_the_focus_is_refused(self):
        self.bonvoya("focus", "bounty", "Foo fix")
        about = self.stack()[-1]["id"]
        with self.harbor() as harbor:
            for body in ({"kind": "greenlight", "about": "item-99"}, {"kind": "mutiny", "about": about}, {"kind": "answer", "about": about, "text": "x" * 5000},
                         {"kind": "flags", "about": about, "flags": [{"text": "this"}]}):
                self.assertEqual(400, harbor.post("/events", body), body)
        self.assertFalse(self.exists("logs/bonvoya/events.js"))

    def test_flags_reach_the_agent_and_the_next_version(self):
        with open(self.path("draft.md"), "w") as file:
            file.write("First.")
        self.bonvoya("focus", "roll", "Terms", self.path("draft.md"))
        about = self.stack()[-1]["id"]
        with self.harbor() as harbor:
            self.assertEqual(204, harbor.post("/events", {"kind": "flags", "about": about, "flags": [{"text": "First", "reason": "Dull"}]}))
        self.assertEqual(f"flags {about} (Terms) on v1\n  1. \"First\" — Dull\n", self.bonvoya("await"))
        self.bonvoya("focus", "roll", "Terms", self.path("draft.md"))
        self.assertEqual([[{"text": "First", "reason": "Dull"}]], self.stack()[-1]["rounds"])

    def test_a_cut_makes_the_next_version_and_reaches_the_draft(self):
        with open(self.path("draft.md"), "w") as file:
            file.write("One **two** two.\n\n* Three\n* Four")
        self.bonvoya("focus", "roll", "Terms", self.path("draft.md"))
        about = self.stack()[-1]["id"]
        cut = {"kind": "cut", "about": about, "text": "two", "start": 6, "version": 1}
        with self.harbor() as harbor:
            self.assertEqual(400, harbor.post("/events", {**cut, "start": 5}))
            self.assertEqual(204, harbor.post("/events", cut))
            self.assertEqual(400, harbor.post("/events", cut))
            self.assertEqual(204, harbor.post("/events", {**cut, "text": "Three", "start": 7, "version": 2}))
            self.assertEqual("One **two**.\n\n* Four\n", self.read("draft.md"))
            self.assertEqual({"2": "two", "3": "Three"}, self.stack()[-1]["cuts"])
            harbor.post("/events", {"kind": "flags", "about": about, "flags": [{"text": "Four"}]})
            self.assertEqual(400, harbor.post("/events", {**cut, "text": "Four", "start": 7, "version": 3}))
        self.assertIn("cut", self.bonvoya("await"))
        write(self.path("draft.md"), "Rerolled.")
        self.bonvoya("focus", "roll", "Terms", self.path("draft.md"))
        self.assertEqual([[], [], [{"text": "Four", "reason": ""}]], self.stack()[-1]["rounds"])

    def test_rulings_for_training_are_kept_with_the_text_they_were_about(self):
        for text in ("First.", "Second.", "Third."):
            with open(self.path("draft.md"), "w") as file:
                file.write(text)
            self.bonvoya("focus", "roll", "Terms", self.path("draft.md"))
            about = self.stack()[-1]["id"]
            sent = {"First.": {"kind": "flags", "flags": [{"text": "First", "reason": "Dull"}], "training": True},
                    "Second.": {"kind": "flags", "flags": [{"text": "Second", "reason": "Only here"}]}, "Third.": {"kind": "settle"}}[text]
            with self.harbor() as harbor:
                self.assertEqual(204, harbor.post("/events", {"about": about, **sent}))
        self.bonvoya("ruling", "Terms", "Name the thing", "--passage", "What we do")
        flagged, settled, said = [json.loads(line) for line in self.read("logs/bonvoya/rulings.jsonl").splitlines()]
        self.assertEqual(("First.", "Second.", "Dull"), (flagged["before"], flagged["after"], flagged["flags"][0]["reason"]))
        self.assertEqual("Third.", settled["text"])
        self.assertEqual(("What we do", "Name the thing"), (said["passage"], said["guidance"]))


if __name__ == "__main__":
    unittest.main()
