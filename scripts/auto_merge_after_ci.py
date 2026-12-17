"""Merge an eligible current PR after its last CI workflow completes."""
import json
import os
import re
import subprocess
from collections import defaultdict

CONFIG = {
    "Nes0x/essentials": (448637691, 453343179, 448663726, 452348810, "fork-release.yml"),
    "Nes0x/TaskerIslandIntegration": (451572055, 453343804, 451572054, 452348835, "android-release.yml"),
}
AUTHORS = {(66802265, "User"), (198982749, "Bot")}
LABEL = "auto-merge"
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

def pr_ready(pr, repo, sha):
    user = pr.get("user") or {}
    labels = {row["name"].casefold() for row in pr.get("labels", [])}
    return (
        pr.get("state") == "open" and not pr.get("draft") and not pr.get("auto_merge")
        and (user.get("id"), user.get("type")) in AUTHORS
        and (pr.get("base") or {}).get("ref") == "main"
        and ((pr.get("head") or {}).get("repo") or {}).get("full_name") == repo
        and pr["head"].get("sha") == sha and pr.get("mergeable") is True
        and not labels & {"no-auto-merge", "do-not-merge"}
        and not pr.get("requested_reviewers") and not pr.get("requested_teams")
    )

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
                "A changed file requires manual review",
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

def check_ci(prefix, repo, sha, number, app_change):
    docs, security, android, compat, _ = CONFIG[repo]
    needed = {docs, security}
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
    statuses = api(f"{prefix}/commits/{sha}/status")
    require(not statuses["total_count"] or statuses["state"] == "success", "A commit status is not green")
    checks = api(f"{prefix}/commits/{sha}/check-runs?filter=latest&per_page=100", paginate=True)
    groups = defaultdict(list)
    for check in [row for page in checks for row in page["check_runs"]]:
        groups[((check.get("app") or {}).get("id"), check["name"])].append(check)
    for group in groups.values():
        latest_check = max(group, key=lambda x: x["id"])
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

def main(event, repo):
    require(repo in CONFIG, "Repository is not opted in")
    prefix = f"repos/{repo}"
    trigger = event["workflow_run"]
    sha = trigger.get("head_sha") or ""
    require(trigger.get("event") == "pull_request" and SHA(sha)
            and trigger.get("conclusion") == "success"
            and trigger.get("workflow_id") in CONFIG[repo][:4]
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
    require(result.get("merged") is True, "GitHub did not merge the PR")
    print(f"Merged PR #{number} at {result['sha']}.")
    if app_change:
        # GITHUB_TOKEN merges do not fire another pull-request workflow. Dispatch Build explicitly.
        workflow = CONFIG[repo][4]
        api(f"{prefix}/actions/workflows/{workflow}/dispatches", "POST",
            {"ref": "main", "inputs": {"release_mode": "build"}})
        print("Requested Build on main; no publication.")
    else:
        print("Documentation-only merge; no Android build.")

if __name__ == "__main__":
    try:
        with open(os.environ["GITHUB_EVENT_PATH"], encoding="utf-8") as source:
            main(json.load(source), os.environ["GITHUB_REPOSITORY"])
    except NotReady as exc:
        print(f"No change: {exc}")
    except subprocess.CalledProcessError:
        # Do not leak credentials, request headers, or echo untrusted GitHub text.
        raise SystemExit("GitHub API request failed; check the current merge/build state before retrying.") from None
