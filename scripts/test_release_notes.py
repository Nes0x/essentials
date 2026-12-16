import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from release_notes import validate_notes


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


if __name__ == "__main__":
    unittest.main()
