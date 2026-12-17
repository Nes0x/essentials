"""Use real Git history and local GitHub responses. Never contact Releases."""
from contextlib import redirect_stdout
import io
import json
from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest.mock import patch

import release_notes as notes


def pull(number, sha, text):
    return dict(number=number, merge_commit_sha=sha, merged_at="today",
                title="fix: internal subject", body=f"## Change\nInternal\n## Release notes\n{text}\n## Verification\nTests")


class ReleaseNotesTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.enterContext(patch.object(notes, "ROOT", self.root))
        notes.git("init", "-q")
        notes.git("config", "user.name", "Test")
        notes.git("config", "user.email", "test@example.invalid")
        self.pulls, self.releases = [], []
        self.enterContext(patch.object(notes, "pages", side_effect=self.pages))

    def pages(self, repo, endpoint):
        return self.releases if endpoint == "releases" else self.pulls

    def change(self, text):
        notes.git("commit", "--allow-empty", "-qm", "chore: raw commit subject")
        self.pulls.append(pull(100 + len(self.pulls), notes.git("rev-parse", "HEAD"), text))

    def release(self, tag, beta=False, draft=False):
        notes.git("tag", tag)
        self.releases.append(dict(tag_name=tag, prerelease=beta, draft=draft,
                                  published_at=None if draft else str(len(self.releases))))

    def preview(self, mode, override=""):
        with redirect_stdout(io.StringIO()) as summary:
            result = notes.prepare(self.repo, mode, override)
        self.summary = summary.getvalue()
        self.assertNotIn("Internal", result)
        self.assertNotIn("subject", result)
        return result

    def sequence(self, repo, stable, beta1, beta2, final):
        self.repo = repo
        self.change("### Improvements\n- Improve the old menu.")
        self.release(stable)
        self.change("### New Features\n- Add a clock.")
        self.assertIn("clock", self.preview("prerelease"))
        self.release(beta1, beta=True)
        self.change("### Bug Fixes\n- Fix the timer.")
        self.release("v9.0-build.10" if stable.startswith("v") else "fork-v9-build.10", draft=True)
        for mode in ("build", "draft", "prerelease"):
            result = self.preview(mode)
            self.assertIn("timer", result)
            self.assertNotIn("clock", result)
            if mode == "build":
                self.assertIn("clock", self.summary)
        self.release(beta2, beta=True)
        self.assertEqual(self.preview("prerelease").strip(), notes.EMPTY)
        for same_commit in (True, False):
            if not same_commit:
                self.change("### Performance\n- Reduce the startup delay.")
            result = self.preview("stable")
            self.assertNotIn("old menu", result)
            self.assertIn("clock", result)
            self.assertIn("timer", result)
            self.assertEqual("startup" in result, not same_commit)
        self.release(final)
        self.change("### Improvements\n- Show a preview.")
        for mode in notes.MODES:
            self.assertEqual(self.preview(mode), "## Improvements\n\n- Show a preview.\n")

    def test_numeric_fork_prereleases(self):
        self.sequence("Nes0x/essentials", "fork-v1-build.1", "fork-v2-beta.1-build.2",
                      "fork-v2-build.3", "fork-v2-build.4")

    def test_tasker_betas(self):
        self.sequence("Nes0x/TaskerIslandIntegration", "v1.0", "v2.0-build.2", "v2.0-build.3", "v2.0")

    def test_first_release_and_manual_correction(self):
        self.repo = "Nes0x/essentials"
        self.change("### Improvements\n- Improve the menu.")
        self.assertIn("menu", self.preview("stable"))
        self.pulls[0]["body"] = "No notes"
        self.preview("build")
        self.assertIn("#100", self.summary)
        with self.assertRaises(ValueError):
            self.preview("draft")
        for mode in notes.MODES:
            result = self.preview(mode, r"## Bug Fixes\n- Restore the menu.")
            self.assertEqual(result, "## Bug Fixes\n\n- Restore the menu.\n")
            with self.assertRaises(ValueError):
                self.preview(mode, "fix: raw title")

    def test_side_history_unmerged_pr_and_direct_commit(self):
        self.repo = "Nes0x/TaskerIslandIntegration"
        self.change("### Improvements\n- Improve the menu.")
        notes.git("checkout", "-qb", "side")
        self.change("### Improvements\n- Add an unrelated button.")
        self.release("v3.0")
        notes.git("checkout", "-q", "-")
        notes.git("merge", "--no-ff", "-qm", "merge", "side")
        self.pulls.append(pull(102, notes.git("rev-parse", "HEAD"), "None"))
        self.assertEqual(self.preview("stable"), "## Improvements\n\n- Improve the menu.\n")
        self.pulls[-1]["merged_at"] = None
        with self.assertRaises(ValueError):
            self.preview("prerelease")

    def test_order_and_deduplication_across_prs(self):
        a = notes.pr_notes("## Release notes\r\n<!-- hint -->\n### Bug Fixes\n- Fix the clock.")
        b = notes.parse("## New Features\n- Add a timer.\n## Improvements\n- FIX   THE CLOCK!")
        self.assertEqual(notes.render([a, b]), "## New Features\n\n- Add a timer.\n\n## Bug Fixes\n\n- Fix the clock.")
        self.assertEqual(notes.pr_notes("## Release notes\nNone"), {})

    def test_stacked_prs_share_one_merge(self):
        first = pull(53, "merge", "### Improvements\n- Show a preview.")
        second = pull(55, "merge", "### Improvements\n- Show a preview.\n- Add a filter.")
        result, gaps = notes.collect(["merge"], [second, first], {})
        self.assertEqual(gaps, [])
        self.assertEqual(result, "## Improvements\n\n- Show a preview.\n- Add a filter.")

    def test_invalid_notes(self):
        for text in ("", "## Changes\n- Add a menu.", "## Improvements", "## Improvements\ntext",
                     "## Bug Fixes\n- Fix a bug.\n## Improvements\n- Add a clock.",
                     "## Bug Fixes\n- Fix a bug.\n## Bug Fixes\n- Fix the clock.",
                     "## Improvements\n- Add a menu.\n- ADD A MENU!"):
            with self.subTest(text=text), self.assertRaises(ValueError):
                notes.parse(text)
        for text in ("...", "TODO", "fix(ui): fix the menu", "Add tests in Gradle.", "Fix the menu (#34)",
                     "Naprawiono wyświetlanie menu.", "Poprawiono menu.", "Fix the menu in abc1234",
                     "See the https://example.com", "<script>show menu</script>"):
            with self.subTest(text=text), self.assertRaises(ValueError):
                notes.parse("## Improvements\n- " + text)


class MigrationTest(unittest.TestCase):
    def test_backfill_is_valid_and_new_pr_section_wins(self):
        path = notes.ROOT / "config/legacy-pr-notes.json"
        if path.exists():
            for value in json.loads(path.read_text()).values():
                notes.pr_notes("", value)
                self.assertEqual(notes.pr_notes("## Release notes\nNone", value), {})

    def test_paginated_api_and_failure(self):
        responses = [json.dumps(list(range(100))), "[100, 101]"]
        with patch.object(subprocess, "check_output", side_effect=responses) as call:
            self.assertEqual(notes.pages("owner/app", "releases"), list(range(102)))
            self.assertEqual(call.call_args.args[0][-1], "repos/owner/app/releases?per_page=100&page=2")
            call.side_effect = subprocess.CalledProcessError(1, ["gh"])
            with self.assertRaises(subprocess.CalledProcessError):
                notes.pages("owner/app", "pulls?state=closed&base=main")
            self.assertIn("&per_page=100&page=1", call.call_args.args[0][-1])


if __name__ == "__main__":
    unittest.main()
