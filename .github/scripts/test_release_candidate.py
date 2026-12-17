import unittest
from unittest.mock import patch

from release_candidate import candidate, check_version, version_inputs


class ReleaseCandidateTest(unittest.TestCase):
    def setUp(self):
        self.repo = "Nes0x/essentials"
        self.parents = ["base", "head"]
        self.run = dict(id=45, run_number=12, head_sha="head", event="pull_request",
                        head_repository=dict(full_name=self.repo), conclusion="success")
        self.jobs = [dict(name=name, conclusion="success") for name in ("release", "debug", "emulator")]
        self.artifact = dict(id=67, name="verified-apk-tree-82", expired=False, digest="sha256:" + "a"*64)
        self.minimum = 11

    def request(self, path):
        if path.startswith("actions/workflows/"):
            return {"workflow_runs": [self.run]}
        return {"actions/runs/45/jobs": {"jobs": self.jobs},
                "actions/runs/45/artifacts": {"artifacts": [self.artifact]}}[path]

    def select(self, tree="tree", code=82):
        return candidate(self.repo, self.parents, tree, code, self.minimum, self.request)

    def test_exact_merge_and_original_number(self):
        self.assertEqual(self.select(), (12, 67, "a"*64))
        self.assertIsNone(self.select(tree="other"))
        self.parents.pop()
        self.assertIsNone(self.select())

    def test_tasker_version_input(self):
        self.repo = self.run["head_repository"]["full_name"] = "Nes0x/TaskerIslandIntegration"
        self.artifact["name"] = "verified-apk-tree-3"
        self.assertEqual(self.select(code=3), (12, 67, "a"*64))
        self.assertIsNone(self.select(code=4))

    def test_untrusted_or_failed_run(self):
        for key, value in (("head_repository", {"full_name": "outside/fork"}), ("head_sha", "old"),
                           ("event", "push"), ("conclusion", "failure")):
            old = self.run[key]
            self.run[key] = value
            self.assertIsNone(self.select())
            self.run[key] = old

    def test_required_jobs(self):
        for job in self.jobs:
            job["conclusion"] = "skipped"
            self.assertIsNone(self.select())
            job["conclusion"] = "success"

    def test_invalid_artifact(self):
        self.artifact["expired"] = True
        self.assertIsNone(self.select())
        self.artifact.update(expired=False, digest=None)
        self.assertIsNone(self.select())

    def test_no_downgrade(self):
        for number in [12, 13]:
            self.minimum = number
            self.assertIsNone(self.select())

    def test_numeric_version_rules(self):
        for mode in ("build", "prerelease", "draft"):
            check_version(False, mode, "23.0-beta.3", 82, [])
        with self.assertRaises(ValueError):
            check_version(False, "stable", "23.0-beta.3", 82, [])
        with patch("release_candidate.git", return_value="val releaseCode = 5"):
            for name in ("1.2.9", "1.3", "1.3.0"):
                with self.assertRaises(ValueError):
                    check_version(True, "stable", name, 6, ["v1.3.0"])
            with self.assertRaises(ValueError):
                check_version(True, "stable", "1.4", 5, ["v1.3.0"])
            check_version(True, "stable", "1.10", 6, ["v1.9", "v1.10-build.5"])
        with patch("release_candidate.git", return_value="versionCode = 82"):
            check_version(False, "stable", "23.0", 82, ["fork-v23.0-build.12"])
            with self.assertRaises(ValueError):
                check_version(False, "build", "23.0", 81, ["fork-v23.0-build.12"])

    def test_version_inputs_follow_gradle(self):
        tasker = 'versionName = "1.3.0"\nval releaseCode = 5'
        self.assertEqual(version_inputs(tasker, True, "2"), ("1.3.0", 5))
        self.assertEqual(version_inputs(tasker, True, "8"), ("1.3.0", 8))
        fork = 'versionName = "23.0-beta.3"\nversionCode = 82'
        self.assertEqual(version_inputs(fork, False, "99"), ("23.0-beta.3", 82))


if __name__ == "__main__":
    unittest.main()
