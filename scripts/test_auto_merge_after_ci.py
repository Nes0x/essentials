"""Offline tests for the CI completion gate; no GitHub writes."""
import unittest
from unittest.mock import patch
import auto_merge_after_ci as gate

REPO = "Nes0x/TaskerIslandIntegration"
PREFIX = f"repos/{REPO}"
HEAD = "a" * 40
MERGED = "b" * 40
BRANCH = "fix/eligible-change"
REF = f"refs/heads/{BRANCH}"
PR = 17
PATH = f"{PREFIX}/pulls/{PR}"

class AutoMergeAfterCITest(unittest.TestCase):
    def setUp(self):
        docs, security, android, compat, self.workflow = gate.CONFIG[REPO]
        self.event = {"workflow_run": {
            "event": "pull_request", "conclusion": "success", "head_sha": HEAD,
            "workflow_id": docs, "head_repository": {"full_name": REPO},
        }}
        self.pr = {
            "number": PR, "state": "open", "draft": False, "mergeable": True,
            "user": {"id": 198982749, "type": "Bot"}, "base": {"ref": "main"},
            "head": {"sha": HEAD, "repo": {"full_name": REPO}, "ref": BRANCH},
            "labels": [], "changed_files": 1,
        }
        self.filename = "app/src/main/java/example/Pill.kt"
        self.timeline = []
        self.merge_response = {"merged": True, "sha": "b" * 40}
        self.label_persists = True
        self.check_rows = []
        self.writes = []
        self.remote_ref = f"{HEAD}\t{REF}\n"
        self.deleted = []
        self.branch_users = []
        self.delete_enabled = True
        self.main_sha = MERGED
        self.runs = {
            w: {"id": w, "workflow_id": w, "head_sha": HEAD, "event": "pull_request",
                "head_repository": {"full_name": REPO}, "pull_requests": [{"number": PR}],
                "status": "completed", "conclusion": "success"}
            for w in (docs, security, android, compat)
        }

    def mock_api(self, path, method="GET", payload=None, paginate=False):
        if path == PREFIX:
            return {"allow_auto_merge": True, "delete_branch_on_merge": self.delete_enabled, "default_branch": "main"}
        if path == f"{PREFIX}/git/ref/heads/main":
            return {"object": {"sha": self.main_sha}}
        if path == f"{PREFIX}/compare/{HEAD}...{MERGED}":
            return {"merge_base_commit": {"sha": HEAD}}
        if path == f"{PREFIX}/commits/{MERGED}/pulls?per_page=100":
            return [[self.pr]]
        if path == f"{PREFIX}/pulls?state=open&per_page=100":
            return [self.branch_users]
        if path.startswith(f"{PREFIX}/pulls?"):
            return [[self.pr]]
        if path == PATH:
            return self.pr
        if path.endswith("/timeline?per_page=100"):
            return [self.timeline]
        if path == f"{PATH}/files?per_page=100":
            return [[{"filename": self.filename}]]
        if path == f"{PREFIX}/actions/runs/600":
            return {"check_suite_id": 123}
        if path.startswith(f"{PREFIX}/actions/runs?"):
            return [{"workflow_runs": list(self.runs.values())}]
        if path.endswith("/jobs?filter=latest&per_page=100"):
            return [{"jobs": [{"name": j, "conclusion": "success"} for j in gate.ANDROID_JOBS]}]
        if path.endswith("/status"):
            return {"total_count": 0}
        if "/check-runs?" in path:
            return [{"check_runs": self.check_rows}]
        if path == "graphql":
            return {"data": {"repository": {"pullRequest": {
                "headRefOid": HEAD, "mergeStateStatus": "CLEAN", "reviewDecision": None,
                "reviewThreads": {"nodes": [], "pageInfo": {"hasNextPage": False}},
            }}}}
        if path == f"{PREFIX}/compare/main...{HEAD}":
            return {"status": "ahead"}
        self.writes.append((path, method, payload))
        if path.endswith("/labels") and self.label_persists:
            self.pr["labels"] = [{"name": gate.LABEL}]
        if path.endswith("/merge"):
            if self.merge_response.get("merged"):
                self.pr.update(merged=True, merge_commit_sha=MERGED, state="closed")
            return self.merge_response
        if path.endswith("/dispatches"):
            return None

    def mock_git(self, *args):
        if args[0] == "ls-remote":
            return self.remote_ref
        if args[0] == "push":
            self.assertIn(f"--force-with-lease={REF}:{HEAD}", args)
            self.assertTrue(args[-1] == f":{REF}")
            self.deleted.append(args)
            self.remote_ref = ""
        return ""

    def execute(self):
        with patch.object(gate, "api", side_effect=self.mock_api), patch.object(
            gate, "git_remote", side_effect=self.mock_git
        ):
            gate.main(self.event, REPO)

    def manual_build(self):
        self.pr.update(merged=True, merge_commit_sha=MERGED, state="closed",
                       merged_by={"login": "Nes0x"})
        with patch.object(gate, "api", side_effect=self.mock_api):
            gate.build_manual_merge({"ref": "refs/heads/main", "after": MERGED}, REPO)

    def rejected(self):
        with self.assertRaises(gate.NotReady):
            self.execute()
        self.assertEqual(self.writes, [])

    def test_green_current_app_pr_labels_merges_and_dispatches_build_only(self):
        self.execute()
        self.assertEqual(self.writes, [
            (f"{PREFIX}/issues/{PR}/labels", "POST", {"labels": ["auto-merge"]}),
            (f"{PATH}/merge", "PUT", {"sha": HEAD, "merge_method": "merge"}),
            (f"{PREFIX}/actions/workflows/{self.workflow}/dispatches", "POST",
             {"ref": "main", "inputs": {"release_mode": "build", "expected_merge_sha": MERGED}}),
        ])
        self.assertEqual(len(self.deleted), 1)

    def test_docs_do_not_require_android_or_dispatch(self):
        self.filename = "README.pl.md"
        self.runs = {k: self.runs[k] for k in gate.CONFIG[REPO][:2]}
        self.execute()
        self.assertEqual(len(self.writes), 2)
        self.assertEqual(len(self.deleted), 1)

    def test_missing_compatibility_skipped_build_and_pending_external_check_block(self):
        compat = gate.CONFIG[REPO][3]
        record = self.runs.pop(compat)
        self.rejected()
        self.runs[compat] = record
        android = gate.CONFIG[REPO][2]
        self.runs[android]["conclusion"] = "skipped"
        self.rejected()
        self.runs[android]["conclusion"] = "success"
        self.check_rows = [{"name": "integration", "id": 5, "status": "in_progress"}]
        self.rejected()

    def test_older_green_run_does_not_override_current_failure(self):
        android = gate.CONFIG[REPO][2]
        self.runs[9999] = dict(self.runs[android], id=9999999999, conclusion="failure")
        self.rejected()

    def test_manual_veto_and_workflow_changes_block(self):
        self.timeline = [{"event": "unlabeled", "label": {"name": gate.LABEL}}]
        self.rejected()
        self.timeline = []
        self.filename = ".github/workflows/release.yml"
        self.rejected()

    def test_unverified_bot_and_foreign_branch_block(self):
        self.pr["user"]["id"] = 1
        self.rejected()
        self.pr["user"]["id"] = 198982749
        self.pr["head"]["repo"]["full_name"] = "someone/fork"
        self.rejected()

    def test_failed_merge_never_dispatches(self):
        self.merge_response = {"merged": False}
        with self.assertRaises(gate.NotReady):
            self.execute()
        self.assertEqual(len(self.writes), 2)

    def test_missing_label_never_merges(self):
        self.label_persists = False
        with self.assertRaises(gate.NotReady):
            self.execute()
        self.assertEqual(len(self.writes), 1)
    def test_terminal_trigger_only_accepts_documentation_gate(self):
        self.event["workflow_run"]["workflow_id"] = gate.CONFIG[REPO][1]
        self.rejected()

    def test_join_does_not_wait_on_its_own_documentation_run(self):
        docs = gate.CONFIG[REPO][0]
        self.runs[docs]["status"] = "in_progress"
        self.check_rows = [{"name": "wait-for-peer-ci", "id": 8, "status": "in_progress",
                            "check_suite": {"id": 123}}]
        with patch.object(gate, "api", side_effect=self.mock_api):
            self.run_join()
        self.assertEqual(self.writes, [])

    def test_join_waits_for_android_failure_to_be_retried(self):
        android = gate.CONFIG[REPO][2]
        self.runs[android]["conclusion"] = "failure"
        def recover(_):
            self.runs[android]["conclusion"] = "success"
        with patch.object(gate, "api", side_effect=self.mock_api), patch.object(
            gate.time, "sleep", side_effect=recover
        ) as sleep:
            self.run_join()
        sleep.assert_called_once_with(20)
        self.assertEqual(self.writes, [])

    def test_join_fails_closed_when_peer_ci_never_passes(self):
        self.runs.pop(gate.CONFIG[REPO][2])
        with patch.object(gate, "api", side_effect=self.mock_api), patch.object(
            gate.time, "monotonic", side_effect=[0, 1700]
        ), self.assertRaises(gate.NotReady):
            self.run_join()
        self.assertEqual(self.writes, [])

    def test_workflow_does_not_remove_a_branch_reused_by_another_pr(self):
        self.branch_users = [{"base": {"ref": BRANCH, "repo": {"full_name": REPO}}}]
        self.execute()
        self.assertEqual(self.deleted, [])
        self.assertTrue(self.writes[-1][0].endswith("/dispatches"))

    def test_workflow_does_not_remove_an_updated_branch(self):
        self.remote_ref = f"{'c' * 40}\t{REF}\n"
        self.execute()
        self.assertEqual(self.deleted, [])
        self.assertTrue(self.writes[-1][0].endswith("/dispatches"))

    def test_native_deletion_absent_ref_and_disabled_setting_are_respected(self):
        self.remote_ref = ""
        self.execute()
        self.assertEqual(self.deleted, [])
        self.setUp()
        self.delete_enabled = False
        self.execute()
        self.assertEqual(self.deleted, [])

    def test_default_branch_is_never_deleted(self):
        self.pr["head"]["ref"] = "main"
        self.execute()
        self.assertEqual(self.deleted, [])

    def test_advanced_main_does_not_build_wrong_commit_or_block_cleanup(self):
        self.main_sha = "c" * 40
        self.execute()
        self.assertEqual(len(self.deleted), 1)
        self.assertFalse(any(path.endswith("/dispatches") for path, _, _ in self.writes))

    def test_manual_android_merge_dispatches_only_build_without_label(self):
        self.filename = "config/essentials-sdk.toml"
        self.manual_build()
        self.assertEqual(self.writes, [
            (f"{PREFIX}/actions/workflows/{self.workflow}/dispatches", "POST",
             {"ref": "main", "inputs": {"release_mode": "build", "expected_merge_sha": MERGED}}),
        ])

    def test_manual_build_ignores_docs_and_excluded_author(self):
        self.filename = "README.md"
        with self.assertRaises(gate.NotReady):
            self.manual_build()
        self.filename = "app/build.gradle.kts"
        self.pr["user"] = {"id": 49699333, "type": "Bot"}
        with self.assertRaises(gate.NotReady):
            self.manual_build()
        self.assertEqual(self.writes, [])

    def test_branch_deleted_during_cleanup_is_not_reported_as_failure(self):
        def race(*args):
            if args[0] == "push":
                self.remote_ref = ""
                raise gate.subprocess.CalledProcessError(1, args)
            return self.mock_git(*args)
        with patch.object(gate, "api", side_effect=self.mock_api), patch.object(
            gate, "git_remote", side_effect=race
        ):
            gate.main(self.event, REPO)
        self.assertTrue(self.writes[-1][0].endswith("/dispatches"))

    def test_automation_suppresses_duplicate_bot_merge_build(self):
        self.pr.update(merged=True, merge_commit_sha=MERGED, state="closed",
                       merged_by={"login": "github-actions[bot]"})
        with patch.object(gate, "api", side_effect=self.mock_api), self.assertRaises(gate.NotReady):
            gate.build_manual_merge({"ref": "refs/heads/main", "after": MERGED}, REPO)
        self.assertEqual(self.writes, [])

    def run_join(self):
        with patch.dict(gate.os.environ, {"GITHUB_RUN_ID": "600"}):
            gate.wait_for_peer_ci({"pull_request": self.pr}, REPO)
