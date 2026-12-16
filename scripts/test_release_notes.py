from contextlib import redirect_stdout
import io
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parent))
from release_notes import previous_release_tag, review, validate_notes


def git(repo, *args):
    return subprocess.check_output(["git", *args], cwd=repo, text=True).strip()


class ReleaseNotesTest(unittest.TestCase):
    def test_accepts_ordered_nonempty_sections_and_normalizes_newline(self):
        notes = (
            "## New Features\n\n- Add a searchable display rule preview.\n"
            "## Bug Fixes\n\n- Keep notification icons visible when switching apps."
        )
        self.assertEqual(validate_notes(notes), notes + "\n")

    def test_rejects_empty_notes_or_missing_sections(self):
        for notes in ("", "A better update", "## Improvements\n\n"):
            with self.subTest(notes=notes), self.assertRaises(ValueError):
                validate_notes(notes)

    def test_rejects_unsupported_or_repeated_headings(self):
        for notes in (
            "## What's New\n\n- Add a feature.",
            "## Improvements\n\n- Improve search.\n## Improvements\n\n- Improve settings.",
            "## New Features\n\n- Add a feature.\n## Overview\n\n- A summary.",
        ):
            with self.subTest(notes=notes), self.assertRaises(ValueError):
                validate_notes(notes)

    def test_rejects_out_of_order_sections_and_duplicate_bullets(self):
        for notes in (
            "## Bug Fixes\n\n- Fix a crash.\n## Improvements\n\n- Improve startup.",
            "## Improvements\n\n- Improve startup.\n## Bug Fixes\n\n- Improve startup.",
        ):
            with self.subTest(notes=notes), self.assertRaises(ValueError):
                validate_notes(notes)

    def test_rejects_non_bullet_content(self):
        with self.assertRaisesRegex(ValueError, "bullet points"):
            validate_notes("## Improvements\n\nImprove startup.")

    def test_rejects_template_placeholders(self):
        with self.assertRaisesRegex(ValueError, "placeholder"):
            validate_notes("## Improvements\n\n- ...")

    def test_previous_release_search_includes_stable_and_beta_tags(self):
        for previous in ("fork-v22.1-build.75", "fork-v22.2-beta.1-build.76"):
            with self.subTest(previous=previous), tempfile.TemporaryDirectory() as temp:
                repo = Path(temp)
                git(repo, "init", "-q")
                git(repo, "config", "user.name", "Release Notes Test")
                git(repo, "config", "user.email", "release-notes@example.invalid")
                (repo / "app.txt").write_text("before\n")
                git(repo, "add", "app.txt")
                git(repo, "commit", "-qm", "base")
                git(repo, "tag", previous)
                (repo / "app.txt").write_text("after\n")
                git(repo, "commit", "-qam", "release changes")
                with patch("release_notes.ROOT", repo):
                    self.assertEqual(previous_release_tag(), previous)
                    output = io.StringIO()
                    with redirect_stdout(output):
                        self.assertTrue(review(require_previous_release=True))
                    report = output.getvalue()
                    self.assertIn(f"Previous release (stable or beta): `{previous}`", report)
                    self.assertIn("M\tapp.txt", report)
                    self.assertNotIn("release changes", report)


if __name__ == "__main__":
    unittest.main()
