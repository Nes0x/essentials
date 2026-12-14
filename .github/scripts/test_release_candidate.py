import unittest

from release_candidate import candidate


class ReleaseCandidateTest(unittest.TestCase):
    def setUp(self):
        self.repo = "Nes0x/essentials"
        self.parents = ["base", "head"]
        self.run = dict(id=45, run_number=12, head_sha="head", event="pull_request",
                        head_repository=dict(full_name=self.repo), conclusion="success")
        self.jobs = [dict(name=name, conclusion="success") for name in ("build", "debug", "emulator")]
        self.artifact = dict(id=67, name="verified-apk-tree-default", expired=False, digest="sha256:" + "a"*64)
        self.releases = [{"tag_name": "fork-v22.1-build.11"}]

    def request(self, path):
        if path.startswith("actions/workflows/"):
            return {"workflow_runs": [self.run]}
        return {"actions/runs/45/jobs": {"jobs": self.jobs},
                "actions/runs/45/artifacts": {"artifacts": [self.artifact]},
                "releases?per_page=100": self.releases}[path]

    def select(self, tree="tree", code="default"):
        return candidate(self.repo, self.parents, tree, code, self.request)

    def test_exact_merge_and_original_number(self):
        self.assertEqual(self.select(), (12, 67, "a"*64))
        self.assertIsNone(self.select(tree="other"))
        self.parents.pop()
        self.assertIsNone(self.select())

    def test_tasker_version_input(self):
        self.repo = self.run["head_repository"]["full_name"] = "Nes0x/TaskerIslandIntegration"
        self.jobs[0]["name"] = "release"
        self.artifact["name"] = "verified-apk-tree-3"
        self.assertEqual(self.select(code="3"), (12, 67, "a"*64))
        self.assertIsNone(self.select(code="4"))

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
            self.releases = [{"tag_name": f"fork-v22.1-build.{number}"}]
            self.assertIsNone(self.select())


if __name__ == "__main__":
    unittest.main()
