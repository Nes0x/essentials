"""Merge an eligible current PR after its last CI workflow completes."""
import json
import os
import re
import subprocess
import sys
import time
from collections import defaultdict
from urllib.parse import quote

CONFIG = {
    "Nes0x/essentials": (448637691, 453343179, 448663726, 452348810, "fork-release.yml"),
    "Nes0x/TaskerIslandIntegration": (451572055, 453343804, 451572054, 452348835, "android-release.yml"),
}
AUTHORS = {(66802265, "User"), (198982749, "Bot")}
LABEL = "auto-merge"
VETO_LABELS = {"no-auto-merge", "do-not-merge"}
ANDROID_JOBS = {"plan", "debug", "release", "emulator"}
SHA = re.compile(r"[0-9a-f]{40}").fullmatch

class NotReady(Exception):
    pass

def require(condition, reason):
    if not condition:
        raise NotReady(reason)

def run_gh(*args, payload=None):
    return subprocess.run(
        ["gh", *args], input=None if payload is None else json.dumps(payload),
        text=True, capture_output=True, check=True, timeout=90,
    ).stdout

def api(path, method="GET", payload=None, paginate=False):
    args = ["api", "-X", method, path]
    if payload is not None:
        args += ["--input", "-"]
    if paginate:
        # gh joins the results of --slurp into one outer array.
        args += ["--paginate", "--slurp"]
    out = run_gh(*args, payload=payload)
    return json.loads(out) if out.strip() else None

def eligible_pr(pr, repo, sha):
    user = pr.get("user") or {}
    labels = {row["name"].casefold() for row in pr.get("labels", [])}
    return (
        pr.get("state") == "open" and not pr.get("draft") and not pr.get("auto_merge")
        and (user.get("id"), user.get("type")) in AUTHORS
        and (pr.get("base") or {}).get("ref") == "main"
        and ((pr.get("head") or {}).get("repo") or {}).get("full_name") == repo
        and pr["head"].get("sha") == sha
        and not labels & VETO_LABELS
        and not pr.get("requested_reviewers") and not pr.get("requested_teams")
    )

def pr_ready(pr, repo, sha):
    return eligible_pr(pr, repo, sha) and pr.get("mergeable") is True

def classify_files(rows, count):
    require(0 < count == len(rows), "Incomplete PR file list")
    app_change = False
    for row in rows:
        names = [row["filename"]]
        if row.get("status") == "renamed":
            names.append(row["previous_filename"])
        for name in names:
            if name in {"README.md", "README.pl.md", "CHANGELOG.md"}:
                continue
            if name.startswith("docs/") and name.endswith(".md") and not any(
                word in name.casefold() for word in ("secur", "releas", "codex", "development", "automation")
            ):
                continue
            # Deliberately exclude manifests, permissions, signing, packaging and dependencies.
            parts = name.split("/")
            require(
                len(parts) >= 5 and parts[:2] == ["app", "src"]
                and parts[2] in {"main", "test", "androidTest"}
                and parts[3] in {"java", "kotlin", "res"}
                and not any(word in name.casefold() for word in ("permission", "signing", "keystore", "certificate", "security")),
                "A changed file requires manual review (repository policy, CI, SDK, dependencies, or another protected path)",
            )
            app_change = True
    return app_change

def latest_runs(runs, needed, repo, sha):
    latest = {}
    for run in runs:
        workflow = run.get("workflow_id")
        if (
            workflow not in needed or run.get("event") != "pull_request"
            or run.get("head_sha") != sha
            or (run.get("head_repository") or {}).get("full_name") != repo
        ):
            continue
        if workflow not in latest or run["id"] > latest[workflow]["id"]:
            latest[workflow] = run
    require(set(latest) == needed, "An applicable CI workflow has not run yet")
    require(all(run.get("status") == "completed" and run.get("conclusion") == "success"
                for run in latest.values()), "Applicable CI is not fully green")
    return latest

def check_workflows(prefix, repo, sha, number, app_change, *, include_documentation=True):
    docs, security, android, compat, _ = CONFIG[repo]
    needed = {security}
    if include_documentation:
        needed.add(docs)
    if app_change:
        needed.add(android)
        if repo.endswith("/TaskerIslandIntegration"):
            needed.add(compat)
    results = api(f"{prefix}/actions/runs?head_sha={sha}&event=pull_request&per_page=100", paginate=True)
    latest = latest_runs([run for page in results for run in page["workflow_runs"]], needed, repo, sha)
    for workflow, run in latest.items():
        prs = {p["number"] for p in (run.get("pull_requests") or [])}
        require(not prs or number in prs, "CI belongs to a different PR")
        if workflow == android:
            pages = api(f'{prefix}/actions/runs/{run["id"]}/jobs?filter=latest&per_page=100', paginate=True)
            passed = {j["name"] for page in pages for j in page["jobs"] if j.get("conclusion") == "success"}
            require(ANDROID_JOBS <= passed, "An Android build, test or emulator job did not pass")

def check_ci(prefix, repo, sha, number, app_change):
    check_workflows(prefix, repo, sha, number, app_change)
    check_commit_checks(prefix, sha)

def check_commit_checks(prefix, sha, *, exclude_suite=None):
    statuses = api(f"{prefix}/commits/{sha}/status")
    require(not statuses["total_count"] or statuses["state"] == "success", "A commit status is not green")
    checks = api(f"{prefix}/commits/{sha}/check-runs?filter=latest&per_page=100", paginate=True)
    groups = defaultdict(list)
    for check in [row for page in checks for row in page["check_runs"]]:
        groups[((check.get("app") or {}).get("id"), check["name"])].append(check)
    for group in groups.values():
        latest_check = max(group, key=lambda x: x["id"])
        if exclude_suite is not None and (latest_check.get("check_suite") or {}).get("id") == exclude_suite:
            continue
        require(latest_check["status"] == "completed" and latest_check["conclusion"] in {"success", "skipped", "neutral"},
                "An additional check is not green")

def check_reviews(repo, number, sha):
    owner, name = repo.split("/")
    query = """query($owner:String!, $name:String!, $number:Int!) {
      repository(owner:$owner, name:$name) {
        pullRequest(number:$number) {
          headRefOid mergeStateStatus reviewDecision
          reviewThreads(first:100) {
            nodes { isResolved }
            pageInfo { hasNextPage }
          }
        }
      }
    }"""
    data = api("graphql", "POST", {"query": query, "variables": {"owner": owner, "name": name, "number": number}})
    review = data["data"]["repository"]["pullRequest"]
    threads = review["reviewThreads"]
    require(review["headRefOid"] == sha and review["mergeStateStatus"] == "CLEAN"
            and review["reviewDecision"] in {None, "APPROVED"}
            and not threads["pageInfo"]["hasNextPage"]
            and all(thread["isResolved"] for thread in threads["nodes"]),
            "Review or merge requirements are not clear")

def opt_out(prefix, number):
    pages = api(f"{prefix}/issues/{number}/timeline?per_page=100", paginate=True)
    changes = [row for page in pages for row in page if row.get("event") in {"labeled", "unlabeled"}
               and (row.get("label") or {}).get("name") == LABEL]
    return bool(changes and changes[-1].get("event") == "unlabeled")

def wait_for_peer_ci(event, repo):
    """Read-only join for the Documentation workflow; never merges or labels."""
    original = event["pull_request"]
    sha = original["head"]["sha"]
    prefix = f"repos/{repo}"
    number = int(original["number"])
    path = f"{prefix}/pulls/{number}"
    # A fork, draft, or unrelated author must not occupy a waiting runner.
    if not eligible_pr(original, repo, sha):
        return
    pr = api(path)
    if not eligible_pr(pr, repo, sha) or opt_out(prefix, number):
        return
    pages = api(f"{path}/files?per_page=100", paginate=True)
    try:
        app_change = classify_files([f for page in pages for f in page], pr["changed_files"])
    except NotReady:
        print("No merge signal needed for changes requiring manual review.")
        return
    run_id = int(os.environ["GITHUB_RUN_ID"])
    suite = api(f"{prefix}/actions/runs/{run_id}").get("check_suite_id")
    require(isinstance(suite, int) and suite > 0, "Could not identify the current check suite")
    deadline = time.monotonic() + 27 * 60
    while True:
        if not eligible_pr(api(path), repo, sha):
            raise NotReady("PR changed while waiting for CI")
        try:
            check_workflows(prefix, repo, sha, number, app_change, include_documentation=False)
            check_commit_checks(prefix, sha, exclude_suite=suite)
        except NotReady as exc:
            if time.monotonic() >= deadline:
                raise NotReady("Peer CI did not pass within 27 minutes; rerun Documentation & Validation after fixing CI") from exc
            print(f"Waiting for peer CI: {exc}", flush=True)
            time.sleep(20)
        else:
            print("All applicable peer workflows passed.")
            return

def summary(message):
    print(message, flush=True)
    path = os.environ.get("GITHUB_STEP_SUMMARY")
    if path:
        with open(path, "a", encoding="utf-8") as output:
            output.write(message + "\n")


def dispatch_build(prefix, repo, commit):
    require(SHA(commit), "Invalid merge commit")
    main = api(f"{prefix}/git/ref/heads/main")["object"]["sha"]
    require(main == commit, "Main advanced beyond this merge; no Build requested for the wrong commit")
    api(f"{prefix}/actions/workflows/{CONFIG[repo][4]}/dispatches", "POST",
        {"ref": "main", "inputs": {"release_mode": "build", "expected_merge_sha": commit}})
    summary(f"Requested Build for `{commit[:12]}`; no publication.")


def git_remote(*args):
    # Use the workflow token only for GitHub via gh's credential helper; never persist it.
    return subprocess.run(
        ["git", "-c", "credential.helper=", "-c", "credential.helper=!gh auth git-credential", *args],
        text=True, capture_output=True, check=True, timeout=90,
    ).stdout


def delete_merged_head(prefix, repo, number, branch, sha, commit):
    settings = api(prefix)
    if settings.get("delete_branch_on_merge") is not True:
        summary("Branch cleanup skipped: automatic deletion is disabled in repository settings.")
        return
    if not branch or branch.casefold() in {"main", (settings.get("default_branch") or "main").casefold()}:
        summary("Branch cleanup skipped: default or missing branch.")
        return
    pr = api(f"{prefix}/pulls/{number}")
    head = pr.get("head") or {}
    require(pr.get("merged") is True and pr.get("merge_commit_sha") == commit
            and head.get("ref") == branch and head.get("sha") == sha
            and (head.get("repo") or {}).get("full_name") == repo
            and (pr.get("base") or {}).get("ref") == "main",
            "Branch cleanup skipped: GitHub did not confirm the exact merged head")
    require(SHA(sha) and SHA(commit), "Branch cleanup skipped: invalid commit")
    comparison = api(f"{prefix}/compare/{sha}...{commit}")
    require((comparison.get("merge_base_commit") or {}).get("sha") == sha,
            "Branch cleanup skipped: PR head is not included in the merge commit")
    pages = api(f"{prefix}/pulls?state=open&per_page=100", paginate=True)
    for page in pages:
        for other in page:
            for side in ("head", "base"):
                ref = other.get(side) or {}
                if ref.get("ref") == branch and (ref.get("repo") or {}).get("full_name") == repo:
                    summary("Branch cleanup skipped: an open PR still uses this branch.")
                    return
    full_ref = f"refs/heads/{branch}"
    git_remote("check-ref-format", full_ref)
    remote = f"https://github.com/{repo}.git"
    live = git_remote("ls-remote", "--refs", remote, full_ref).strip()
    if not live:
        summary("GitHub already deleted the merged head branch.")
        return
    if live != f"{sha}\t{full_ref}":
        summary("Branch cleanup skipped: the head branch changed after merging.")
        return
    # Compare-and-delete on the server. An intervening push must not lose new commits.
    try:
        git_remote("push", f"--force-with-lease={full_ref}:{sha}", remote, f":{full_ref}")
    except subprocess.CalledProcessError:
        remaining = git_remote("ls-remote", "--refs", remote, full_ref).strip()
        if not remaining:
            summary("GitHub already deleted the merged head branch.")
            return
        if remaining != live:
            summary("Branch cleanup skipped: the head branch changed during cleanup.")
            return
        raise
    summary("Deleted the verified merged head branch.")


BUILD_SCRIPTS = {
    "scripts/ci_gradle.py", "scripts/test_emulator.sh", "scripts/summarize_tests.py",
    "scripts/release_notes.py", ".github/scripts/release_candidate.py",
    "config/essentials-sdk.toml", "scripts/sdk_revision.py", "scripts/sync_essentials.py",
}


def changes_build(rows, count, workflow):
    require(0 < count == len(rows), "Incomplete PR file list")
    return any(
        name.startswith(("app/", "gradle/", "island-sdk/", "island-sdk-compose/", "stub/"))
        or name in BUILD_SCRIPTS or name in {"gradle.properties", f".github/workflows/{workflow}"}
        or ("/" not in name and (name.endswith(".gradle.kts") or name.startswith("gradlew")))
        for row in rows
        for name in (row["filename"], row.get("previous_filename") or "")
    )


def build_manual_merge(event, repo):
    """Only real main pushes can use this route; workflow-token merges dispatch in main()."""
    commit = event.get("after") or ""
    require(repo in CONFIG and event.get("ref") == "refs/heads/main" and SHA(commit),
            "Not a main update")
    prefix = f"repos/{repo}"
    pages = api(f"{prefix}/commits/{commit}/pulls?per_page=100", paginate=True)
    candidates = [p for page in pages for p in page if p.get("merge_commit_sha") == commit]
    require(len(candidates) == 1, "No unique PR merged at this main update")
    pr = api(f"{prefix}/pulls/{int(candidates[0]['number'])}")
    number = int(pr["number"])
    labels = {row["name"].casefold() for row in pr.get("labels", [])}
    author = pr.get("user") or {}
    head = pr.get("head") or {}
    require(pr.get("merged") is True and pr.get("merge_commit_sha") == commit
            and (pr.get("base") or {}).get("ref") == "main"
            and (head.get("repo") or {}).get("full_name") == repo
            and (author.get("id"), author.get("type")) in AUTHORS
            and (pr.get("merged_by") or {}).get("login") != "github-actions[bot]"
            and not labels & VETO_LABELS,
            "Not an in-scope manual merge")
    pages = api(f"{prefix}/pulls/{number}/files?per_page=100", paginate=True)
    require(changes_build([row for page in pages for row in page], pr["changed_files"], CONFIG[repo][4]),
            "No Android Build inputs changed")
    dispatch_build(prefix, repo, commit)


def main(event, repo):
    require(repo in CONFIG, "Repository is not opted in")
    prefix = f"repos/{repo}"
    trigger = event["workflow_run"]
    sha = trigger.get("head_sha") or ""
    require(trigger.get("event") == "pull_request" and SHA(sha)
            and trigger.get("conclusion") == "success"
            and trigger.get("workflow_id") == CONFIG[repo][0]
            and (trigger.get("head_repository") or {}).get("full_name") == repo,
            "Not a successful CI event for an internal PR")
    require(api(prefix).get("allow_auto_merge") is True, "Repository auto-merge is off")
    prs = api(f"{prefix}/pulls?state=open&base=main&per_page=100", paginate=True)
    candidates = [p for page in prs for p in page if p["head"].get("sha") == sha]
    require(len(candidates) == 1, "No unique open PR for this exact CI head")
    number = int(candidates[0]["number"])
    path = f"{prefix}/pulls/{number}"
    pr = api(path)
    require(pr_ready(pr, repo, sha), "PR is not eligible")
    require(not opt_out(prefix, number), "Owner removed the opt-in label")
    pages = api(f"{path}/files?per_page=100", paginate=True)
    app_change = classify_files([f for page in pages for f in page], pr["changed_files"])
    check_ci(prefix, repo, sha, number, app_change)
    check_reviews(repo, number, sha)
    # Do not approve a stale PR tested against a prior main.
    require(api(f"{prefix}/compare/main...{sha}")["status"] == "ahead", "Update the PR from main first")
    require(pr_ready(api(path), repo, sha) and not opt_out(prefix, number), "PR changed before labeling")
    if LABEL not in {label["name"] for label in pr.get("labels", [])}:
        api(f"{prefix}/issues/{number}/labels", "POST", {"labels": [LABEL]})
    current = api(path)
    require(pr_ready(current, repo, sha) and LABEL in {x["name"] for x in current["labels"]},
            "Label or head could not be verified")
    check_ci(prefix, repo, sha, number, app_change)
    check_reviews(repo, number, sha)
    require(pr_ready(api(path), repo, sha) and not opt_out(prefix, number), "PR changed before merge")
    result = api(f"{path}/merge", "PUT", {"sha": sha, "merge_method": "merge"})
    require(result.get("merged") is True and SHA(result.get("sha") or ""), "GitHub did not confirm the PR merge")
    commit = result["sha"]
    summary(f"Merged PR #{number} at `{commit[:12]}`.")
    # GITHUB_TOKEN merges do not generate the ordinary post-merge push workflow.
    # Attempt cleanup even if Build dispatch failed, and never let cleanup delay Build.
    try:
        if app_change:
            dispatch_build(prefix, repo, commit)
        else:
            summary("Documentation-only merge; no Android Build.")
    except NotReady as exc:
        summary(f"Build not requested: {exc}")
    finally:
        try:
            delete_merged_head(prefix, repo, number, current["head"].get("ref"), sha, commit)
        except NotReady as exc:
            summary(str(exc))

if __name__ == "__main__":
    try:
        with open(os.environ["GITHUB_EVENT_PATH"], encoding="utf-8") as source:
            handler = {
                "--wait-for-peer-ci": wait_for_peer_ci,
                "--build-manual-merge": build_manual_merge,
            }.get(sys.argv[1] if len(sys.argv) > 1 else "", main)
            handler(json.load(source), os.environ["GITHUB_REPOSITORY"])
    except NotReady as exc:
        if "--wait-for-peer-ci" in sys.argv:
            raise SystemExit(str(exc)) from None
        summary(f"**Skipped without changes:** {exc}")
    except subprocess.CalledProcessError:
        # Do not leak credentials, request headers, or echo untrusted GitHub text.
        raise SystemExit("GitHub API request failed; check the current merge/build state before retrying.") from None
