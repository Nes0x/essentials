"""Reconcile Android Build against the latest trusted main revision."""
import json
import os
import re
import subprocess
import time

from pr_ci_scope import ANDROID_PATHS, matches

WORKFLOWS = {
    "Nes0x/essentials": "fork-release.yml",
    "Nes0x/TaskerIslandIntegration": "android-release.yml",
}
SHA = re.compile(r"[0-9a-f]{40}").fullmatch
PENDING = {"requested", "waiting", "pending", "queued", "in_progress"}


def gh(path, **fields):
    cmd = ["gh", "api"]
    if fields:
        cmd += ["--method", "POST", "--input", "-"]
    out = subprocess.run(
        [*cmd, path], input=json.dumps(fields) if fields else None,
        capture_output=True, text=True, timeout=30, check=True,
    ).stdout
    return json.loads(out) if out.strip() else None


def git(*args):
    return subprocess.check_output(["git", *args], timeout=30).strip()


def recent_builds(runs, repo):
    return [run["head_sha"] for run in runs
            if run.get("event") == "workflow_dispatch"
            and run.get("head_branch") == "main"
            and (run.get("head_repository") or {}).get("full_name") == repo
            and (run.get("display_title") or "").startswith("Android · build · ")
            and (run.get("status") in PENDING or run.get("conclusion") == "success")
            and SHA(run.get("head_sha") or "")]


def latest_main():
    git("fetch", "--no-tags", "origin", "refs/heads/main")
    return git("rev-parse", "FETCH_HEAD").decode()


def ancestor(base, target):
    rc = subprocess.run(["git", "merge-base", "--is-ancestor", base, target],
                        capture_output=True, timeout=20).returncode
    if rc not in (0, 1):
        raise RuntimeError("Could not verify the build baseline")
    return rc == 0


def changed_android(base, target):
    files = git("diff", "--no-renames", "--name-only", "-z", base, target)
    return any(matches(p, ANDROID_PATHS) for p in files.decode(errors="surrogateescape").split("\0") if p)


def reconcile(repo, event):
    endpoint = f"repos/{repo}/actions/workflows/{WORKFLOWS[repo]}"
    for _ in range(3):
        target = latest_main()
        runs = gh(f"{endpoint}/runs?branch=main&event=workflow_dispatch&per_page=60")["workflow_runs"]
        seen = recent_builds(runs, repo)
        if target in seen:
            return f"Build already requested for {target[:12]}."
        base = next((sha for sha in seen if ancestor(sha, target)), None)
        before = event.get("before") or ""
        if base is None and SHA(before) and before != "0" * 40 and ancestor(before, target):
            base = before
        if base is None:
            raise RuntimeError("No previous main Build baseline; request one Build on main to initialize it.")
        if not changed_android(base, target):
            return "Android build inputs have not changed."
        if gh(f"repos/{repo}/git/ref/heads/main")["object"]["sha"] != target:
            continue
        # GitHub snapshots main when it accepts the request. If it advanced in
        # the meantime, build the newer trusted main rather than failing a stale pin.
        existing_ids = {run["id"] for run in runs}
        gh(f"{endpoint}/dispatches", ref="main", inputs={"release_mode": "build"})
        # Keep the serialization lock briefly until the dispatch is queryable.
        # A later reconciliation can safely coalesce onto a newer main revision.
        for _ in range(10):
            records = gh(f"{endpoint}/runs?branch=main&event=workflow_dispatch&per_page=20")["workflow_runs"]
            new_builds = recent_builds([run for run in records if run["id"] not in existing_ids], repo)
            if new_builds:
                return f"Requested Build for {new_builds[0][:12]}; no publication."
            time.sleep(2)
        return f"Dispatch accepted for {target[:12]}; GitHub has not listed the Build yet."
    raise RuntimeError("Main kept advancing; use the next main signal or re-run this check.")


if __name__ == "__main__":
    try:
        with open(os.environ["GITHUB_EVENT_PATH"], encoding="utf-8") as handle:
            message = reconcile(os.environ["GITHUB_REPOSITORY"], json.load(handle))
        print(message)
        with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as summary:
            print(message, file=summary)
    except subprocess.CalledProcessError:
        raise SystemExit("Could not reconcile main Build; check GitHub Actions and retry.") from None
