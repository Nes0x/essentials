"""Read-only simulations for the main Build reconciler."""
import importlib.util
from pathlib import Path
import sys
import unittest
from unittest.mock import patch

SCRIPTS = Path(__file__).resolve().parents[1] / ".github/scripts"
with patch.object(sys, "path", [str(SCRIPTS), *sys.path]):
    SPEC = importlib.util.spec_from_file_location("main_build", SCRIPTS / "main_build.py")
    build = importlib.util.module_from_spec(SPEC)
    SPEC.loader.exec_module(build)

REPO = "Nes0x/essentials"
OLD = "a" * 40
NEW = "b" * 40
NEWER = "c" * 40


def record(sha, *, job_id=1, mode="build", status="completed", conclusion="success"):
    return {"id": job_id, "head_sha": sha, "event": "workflow_dispatch", "head_branch": "main",
            "head_repository": {"full_name": REPO}, "display_title": f"Android · {mode} · run 5 · main",
            "status": status, "conclusion": conclusion}


class MainBuildTest(unittest.TestCase):
    def setUp(self):
        self.target = self.enterContext(patch.object(build, "latest_main", return_value=NEW))
        self.gh = self.enterContext(patch.object(build, "gh"))
        self.diff = self.enterContext(patch.object(build, "changed_android"))
        self.ancestor = self.enterContext(patch.object(build, "ancestor", return_value=True))

    def test_existing_pending_build_suppresses_duplicate(self):
        self.gh.return_value = {"workflow_runs": [record(NEW, status="queued", conclusion=None)]}
        self.assertIn("already requested", build.reconcile(REPO, {}))
        self.diff.assert_not_called()

    def test_docs_only_and_publication_are_not_compiled(self):
        self.gh.return_value = {"workflow_runs": [record(NEW, mode="stable"), record(OLD)]}
        self.diff.return_value = False
        self.assertIn("have not changed", build.reconcile(REPO, {"before": OLD}))
        self.diff.assert_called_once_with(OLD, NEW)

    def test_auto_or_manual_changes_dispatch_build_only_once(self):
        self.gh.side_effect = [
            {"workflow_runs": [record(OLD)]},
            {"object": {"sha": NEW}},
            None,
            {"workflow_runs": [record(NEWER, job_id=2, status="queued", conclusion=None)]},
        ]
        self.assertIn(NEWER[:12], build.reconcile(REPO, {}))
        self.assertEqual(self.gh.call_args_list[2].kwargs,
                         {"ref": "main", "inputs": {"release_mode": "build"}})

    def test_failed_or_cancelled_build_is_not_used_as_a_baseline(self):
        rows = [record(NEW, conclusion="cancelled"), record(NEWER, conclusion="failure"), record(OLD)]
        self.assertEqual(build.recent_builds(rows, REPO), [OLD])
