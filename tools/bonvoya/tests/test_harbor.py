"""Tests of the server: what it shows, whom it takes a word from, and that it keeps up with its own code."""
import json
import time
import unittest
import urllib.request

from harness import Ship, write


class HarborTest(Ship):

    def test_it_shows_its_folders_and_nothing_hidden(self):
        write(self.path("data/.env"), "SECRET=1")
        write(self.path(".env"), "SECRET=1")
        with self.harbor() as harbor:
            self.assertIn("<title>bonvoya", harbor.get("/")[1])
            self.assertEqual(200, harbor.get("/logs/bonvoya/fleet.js")[0])
            for path in ("/.env", "/data/.env", "/notes.txt", "/server/notes.txt", "/tools/../.env", "/docs/bounty/../../notes.txt", "/docs/bounty/%2e%2e/%2e%2e/.env", "/labs/none"):
                self.assertEqual(404, harbor.get(path)[0], path)

    def test_a_bounty_is_found_by_name_and_read_from_git_once_deleted(self):
        with self.harbor() as harbor:
            self.assertEqual((200, "# Foo\n"), harbor.get("/docs/bounty/foo.md"))
            self.bonvoya("done", "Foo fix")
            self.commit("fixed foo")
            self.assertEqual((200, "# Foo\n"), harbor.get("/docs/bounty/foo.md"))
            self.assertEqual(404, harbor.get("/docs/bounty/none.md")[0])

    def test_a_word_is_taken_from_its_own_page_alone(self):
        self.bonvoya("focus", "bounty", "Foo fix")
        body = {"kind": "greenlight", "about": self.stack()[-1]["id"]}
        with self.harbor() as harbor:
            self.assertEqual(403, harbor.post("/events", body, origin="http://elsewhere.example"))
            self.assertEqual(404, harbor.post("/elsewhere", body))
            self.assertEqual(400, harbor.post("/events", ["greenlight"]))
            self.assertFalse(self.exists("logs/bonvoya/events.js"))
            self.assertEqual(204, harbor.post("/events", body))

    def test_it_serves_by_its_latest_code_that_runs(self):
        code = self.path("tools/bonvoya/core/harbor.py")
        whole = self.read("tools/bonvoya/core/harbor.py")
        with self.harbor() as harbor:
            self.assertEqual(404, harbor.get("/notes.txt")[0])
            write(code, "a broken plank\n")
            time.sleep(5)
            self.assertEqual(200, harbor.get("/logs/bonvoya/fleet.js")[0], "code that does not run should not sink the server")
            write(code, whole.replace('SERVED = ("tools",', 'SERVED = ("notes.txt", "tools",'))
            for _ in range(20):
                time.sleep(0.5)
                if harbor.get("/notes.txt")[0] == 200:
                    return
            self.fail("the new code was not taken up")

    def test_it_names_each_chart_that_changes(self):
        with self.harbor() as harbor, urllib.request.urlopen(harbor.home + "/changes", timeout=10) as changes:
            def named():
                line = changes.readline().decode()
                changes.readline()
                return json.loads(line.removeprefix("data: "))
            self.assertIn("fleet", named())
            self.bonvoya("say", "ahoy")
            self.assertNotIn("fleet", named())

    def test_the_settings_are_kept(self):
        with self.harbor() as harbor:
            self.assertEqual(400, harbor.post("/config", {"voice": "loud"}))
            self.assertEqual(400, harbor.post("/config", {"horn": True}))
            self.assertEqual(204, harbor.post("/config", {"voice": False}))
            self.assertEqual(204, harbor.post("/config", {"bell": True}))
        self.assertEqual({"voice": False, "bell": True}, self.data("config"))


if __name__ == "__main__":
    unittest.main()
