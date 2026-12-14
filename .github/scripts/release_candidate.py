"""Reuse only the successful, same-repository CI run for a merged PR."""
import json
import os
import re
import subprocess


def api(path):
    endpoint = f"repos/{os.environ['GITHUB_REPOSITORY']}/{path}"
    return json.loads(subprocess.check_output(["gh", "api", endpoint]))


def candidate(repo, parents, tree, code, request=api):
    if len(parents) != 2:
        return None
    tasker = repo == "Nes0x/TaskerIslandIntegration"
    workflow = "android-release.yml" if tasker else "fork-release.yml"
    head = parents[1]
    runs = request(f"actions/workflows/{workflow}/runs?event=pull_request&head_sha={head}")["workflow_runs"]
    if not runs:
        return None
    run = max(runs, key=lambda r: r["run_number"])
    if (run["event"] != "pull_request" or run["head_sha"] != head
            or (run.get("head_repository") or {}).get("full_name") != repo
            or run["conclusion"] != "success"):
        return None
    base = f"actions/runs/{run['id']}"
    jobs = request(base + "/jobs")["jobs"]
    passed = {job["name"] for job in jobs if job["conclusion"] == "success"}
    if not {"release" if tasker else "build", "debug", "emulator"} <= passed:
        return None
    name = f"verified-apk-{tree}-{code}"
    artifacts = request(base + "/artifacts")["artifacts"]
    matches = [a for a in artifacts if a["name"] == name and not a["expired"]]
    if len(matches) != 1:
        return None
    artifact = matches[0]
    digest = artifact.get("digest") or ""
    if not re.fullmatch(r"sha256:[a-f0-9]{64}", digest):
        return None
    if not tasker:
        # The updater compares fork build numbers across all version names.
        for release in request("releases?per_page=100"):
            match = re.fullmatch(r"fork-v.+-build[.](\d+)", release["tag_name"])
            if match and int(match[1]) >= run["run_number"]:
                return None
    return run["run_number"], artifact["id"], digest[7:]


def main():
    parents = subprocess.check_output(["git", "show", "-s", "--format=%P", "HEAD"], text=True).split()
    tree = subprocess.check_output(["git", "rev-parse", "HEAD^{tree}"], text=True).strip()
    result = candidate(os.environ["GITHUB_REPOSITORY"], parents, tree, os.environ["CODE"])
    if not result:
        print("No matching verified PR artifact. Build and test main.")
        return
    number, artifact, digest = result
    print(f"Using verified PR build {number}, artifact {artifact}, tree {tree}")
    with open(os.environ["GITHUB_OUTPUT"], "a") as out:
        print(f"number={number}\nartifact={artifact}\ndigest={digest}", file=out)


if __name__ == "__main__":
    main()
