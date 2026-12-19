"""Prepare English release notes from reviewed PR descriptions on the main line."""
import argparse
from collections import defaultdict
import json
import os
from pathlib import Path
import re
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[1]
SECTIONS = ("New Features", "Improvements", "Bug Fixes", "Performance", "Breaking Changes")
MODES = ("build", "draft", "prerelease", "stable")
EMPTY = "No new user-facing changes."
# An editorial guardrail, not a translator. Never substitute PR titles or commits.
ENGLISH = re.compile(
    r"\b(the|a|an|you|your|now|when|while|with|without|to|for|from|and|in|on|is|are|"
    r"add(ed|s)?|choose|fix(ed|es)?|keep|improve[ds]?|prevent(ed|s)?|restore[ds]?|reduce[ds]?|avoid|use|show|support|allow)\b", re.I)
INTERNAL = re.compile(
    r"\b(commit|merge pull request|gradle|workflow|refactor|unit tests?|CI/CD|TODO|TBD)\b"
    r"|\b[0-9a-f]{7,40}\b|#\d+|https?://|[`<>@]|\b\w+_\w+\b"
    r"|^(feat|fix|perf|docs|test|ci|build|chore|style|revert)(\(.+?\))?!?:", re.I)


def git(*args):
    return subprocess.check_output(["git", *args], cwd=ROOT, text=True).strip()


def pages(repo, endpoint):
    # Older gh versions do not support --slurp. Decode each page independently.
    items = []
    page = 1
    separator = "&" if "?" in endpoint else "?"
    while True:
        path = f"repos/{repo}/{endpoint}{separator}per_page=100&page={page}"
        rows = json.loads(subprocess.check_output(["gh", "api", path]))
        if not isinstance(rows, list):
            raise ValueError("Unexpected GitHub response for " + endpoint)
        items.extend(rows)
        if len(rows) < 100:
            return items
        page += 1


def parse(text, level="##"):
    sections = {}
    seen = set()
    previous = -1
    for line in text.strip().splitlines():
        line = line.strip()
        if not line:
            continue
        if line.startswith(level + " "):
            name = line[len(level) + 1:]
            if name not in SECTIONS or SECTIONS.index(name) <= previous:
                raise ValueError("Use each supported heading once, in the documented order.")
            previous = SECTIONS.index(name)
            sections[name] = []
            continue
        if not sections or not line.startswith("- "):
            raise ValueError("Use section headings followed by one bullet per line.")
        bullet = " ".join(line[2:].split())
        key = re.sub(r"[^a-z0-9]+", " ", bullet.casefold()).strip()
        if (len(bullet) > 240 or len(key.split()) < 2 or not ENGLISH.search(bullet)
                or INTERNAL.search(bullet) or re.search(r"[^ -~’‘“”–—…]", bullet)):
            raise ValueError("Use concise English sentences without placeholders, code or commit details.")
        if key in seen:
            raise ValueError("Duplicate release note.")
        seen.add(key)
        sections[name].append((key, bullet))
    if not sections or not all(sections.values()):
        raise ValueError("Include at least one note under every heading.")
    return sections


def pr_notes(body, fallback=None):
    body = re.sub(r"<!--.*?-->", "", body or "", flags=re.S).replace("\r", "")
    blocks = re.split(r"^## Release notes[ \t]*$", body, flags=re.M | re.I)
    if len(blocks) == 1 and fallback is not None:
        text = fallback
    elif len(blocks) == 2:
        text = re.split(r"^#{1,2} ", blocks[1], maxsplit=1, flags=re.M)[0].strip()
    else:
        raise ValueError("Add one ## Release notes section to the PR.")
    return {} if text == "None" else parse(text, "###")


def render(entries):
    grouped = {name: [] for name in SECTIONS}
    seen = set()
    for entry in entries:
        for name, bullets in entry.items():
            for key, bullet in bullets:
                if key not in seen:
                    grouped[name].append("- " + bullet)
                    seen.add(key)
    return "\n\n".join(f"## {name}\n\n" + "\n".join(lines)
                        for name, lines in grouped.items() if lines) or EMPTY


def baselines(repo, history, releases):
    """Use publication flags even when a test build has a numeric app version."""
    pattern = (r"fork-v[0-9][0-9A-Za-z.-]*-build\.\d+" if repo == "Nes0x/essentials"
               else r"v\d+(?:\.\d+)*(?:-build\.\d+)?")
    positions = {sha: i for i, sha in enumerate(history)}
    result = {}
    for release in sorted(releases, key=lambda row: row["published_at"] or "", reverse=True):
        tag = release["tag_name"]
        if release["draft"] or not release["published_at"] or not re.fullmatch(pattern, tag):
            continue
        sha = git("rev-parse", "--verify", f"refs/tags/{tag}^{{commit}}")
        if sha not in positions:
            continue
        for scope in (["prerelease"] if release["prerelease"] else ["prerelease", "stable"]):
            if scope not in result or positions[sha] < result[scope][0]:
                result[scope] = positions[sha], tag
    return result


def collect(commits, pulls, legacy):
    entries, gaps = [], []
    # GitHub can attribute one merge to several stacked PRs.
    merged = defaultdict(list)
    for pr in pulls:
        if pr["merged_at"]:
            merged[pr["merge_commit_sha"]].append(pr)
    for sha in reversed(commits):
        if sha not in merged:
            gaps.append(sha[:10])
        for pr in sorted(merged[sha], key=lambda item: item["number"]):
            number = str(pr["number"])
            bot = (pr.get("user") or {}).get("login") == "dependabot[bot]"
            try:
                entries.append(pr_notes(pr["body"], "None" if bot else legacy.get(number)))
            except ValueError:
                gaps.append("#" + number)
    return render(entries), gaps


def prepare(repo, mode, override):
    if git("rev-parse", "--is-shallow-repository") != "false":
        raise ValueError("Fetch the full history and tags before preparing release notes.")
    history = git("rev-list", "--first-parent", "HEAD").splitlines()
    bases = baselines(repo, history, pages(repo, "releases"))
    manual = render([parse(override.replace(r"\n", "\n"))]) if override.strip() else None
    pulls = [] if manual else pages(repo, "pulls?state=closed&base=main")
    legacy_file = ROOT / "config/legacy-pr-notes.json"
    legacy = json.loads(legacy_file.read_text()) if legacy_file.exists() else {}
    scope = "stable" if mode == "stable" else "prerelease"
    scopes = [scope]
    if mode == "build" and not manual and bases.get("stable") != bases.get(scope):
        scopes.append("stable")
    for target in scopes:
        end, tag = bases.get(target, (len(history), None))
        notes, gaps = (manual, []) if manual else collect(history[:end], pulls, legacy)
        if target == scope:
            selected = notes
        print(f"# {target.title()} notes" + (" (manual)" if manual else "") + "\n")
        if tag:
            print(f"[Review changes since {tag}](https://github.com/{repo}/compare/{tag}...{history[0]})\n")
        else:
            print("No previous release in this channel. Reviewing the full history.\n")
        if gaps:
            print("Missing or invalid PR notes for " + ", ".join(gaps) + ".\n")
            if mode != "build":
                raise ValueError("Complete the PR sections or supply reviewed release_notes.")
        print(notes + "\n")
    return selected + "\n"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--mode", choices=MODES, default="build")
    parser.add_argument("--output", type=Path)
    parser.add_argument("--check-pr", action="store_true")
    parser.add_argument("--body-stdin", action="store_true")
    args = parser.parse_args()
    if args.check_pr:
        if args.body_stdin:
            body = sys.stdin.read()
        else:
            body = json.loads(Path(os.environ["GITHUB_EVENT_PATH"]).read_text())["pull_request"]["body"]
        print(render([pr_notes(body)]))
        return
    default = "TaskerIslandIntegration" if (ROOT / "config/essentials-sdk.toml").exists() else "essentials"
    repo = os.environ.get("GITHUB_REPOSITORY", f"Nes0x/{default}")
    notes = prepare(repo, args.mode, os.environ.get("RELEASE_NOTES", ""))
    if args.output:
        args.output.write_text(notes, encoding="utf-8")


if __name__ == "__main__":
    try:
        main()
    except ValueError as exc:
        raise SystemExit(str(exc))
