"""Regression tests for routing PR checks by paths."""
import importlib.util
import json
import os
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch

SPEC = importlib.util.spec_from_file_location(
    "pr_ci_scope", Path(__file__).resolve().parents[1] / ".github/scripts/pr_ci_scope.py"
)
scope = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(scope)


class ScopeTest(unittest.TestCase):
    def test_draft_defers_android_and_compatibility_until_ready(self):
        with TemporaryDirectory() as folder:
            event = Path(folder) / "event.json"
            output = Path(folder) / "output"
            for action, draft, expected in (
                ("opened", True, "false"),
                ("synchronize", True, "false"),
                ("ready_for_review", False, "true"),
                ("opened", False, "true"),
                ("synchronize", False, "true"),
            ):
                with self.subTest(action=action, draft=draft):
                    event.write_text(json.dumps({"action": action, "pull_request": {"draft": draft}}))
                    output.write_text("")
                    with patch.dict(os.environ, GITHUB_EVENT_PATH=str(event), GITHUB_OUTPUT=str(output)), \
                            patch.object(scope.subprocess, "check_output", return_value=b"app/build.gradle.kts\0"):
                        scope.main()
                    self.assertEqual(output.read_text().splitlines(),
                                     [f"android={expected}", f"compatibility={expected}"])

    def test_root_glob_does_not_match_nested_project(self):
        self.assertTrue(scope.matches("build.gradle.kts", ["*.gradle.kts"]))
        self.assertFalse(scope.matches("unrelated/build.gradle.kts", ["*.gradle.kts"]))

    def test_nested_android_file(self):
        self.assertTrue(scope.matches("app/src/main/java/Pill.kt", ["app/**"]))
        self.assertTrue(scope.matches("island-sdk-model/src/Model.kt", ["island-sdk*/**"]))
        self.assertFalse(scope.matches("docs/usage.md", ["app/**", "island-sdk*/**"]))

    def test_provider_host_and_app_build_changes_run_compatibility(self):
        for path in (
            "app/src/main/java/com/sameerasw/essentials/island/remote/RemoteBriefCards.kt",
            "app/build.gradle.kts",
        ):
            self.assertTrue(scope.matches(path, scope.COMPATIBILITY_PATHS))
        self.assertFalse(scope.matches("app/src/main/res/values-pl/strings.xml", scope.COMPATIBILITY_PATHS))

    def test_later_negative_pattern(self):
        self.assertFalse(scope.matches("app/src/main/assets/licenses/info.txt",
                                      ["app/**", "!app/src/main/assets/licenses/**"]))
        self.assertTrue(scope.matches("app/src/main/assets/images/example.png",
                                     ["app/**", "!app/src/main/assets/licenses/**"]))
