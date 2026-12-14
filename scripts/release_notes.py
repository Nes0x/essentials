"""Generate bounded first-parent release notes from project configuration."""
from pathlib import Path
import re
from subprocess import check_output
import tomllib

ROOT = Path(__file__).resolve().parents[1]
CONFIG = tomllib.loads((ROOT / "config/release-notes.toml").read_text())


def git(*args):
    return check_output(["git", *args], cwd=ROOT, text=True).strip()


def notes():
    head = git("rev-parse", "HEAD")
    overview = CONFIG.get("overview")
    if overview:
        print("## Overview\n")
        print(overview + "\n")
    previous = ""
    if len(git("rev-list", "--parents", "-1", "HEAD").split()) > 1:
        previous = git("describe", "--tags", "--first-parent", "--match",
                       CONFIG["tag_pattern"], "--abbrev=0", "--always", "HEAD^")
    if re.fullmatch(CONFIG["tag_regex"], previous):
        span = f"{previous}..{head}"
        print(f"## Changes since {previous}\n")
        print(f"[Full comparison](https://github.com/{CONFIG['repository']}/compare/{previous}...{head})\n")
    else:
        span = head
        print("## Recent changes\n")
    for line in git("log", "--first-parent", "-12", "--format=%h %s", span).splitlines():
        sha = line.split(" ", 1)[0]
        replacement = CONFIG.get("translations", {}).get(sha)
        if replacement:
            line = f"{sha} {replacement}"
        print("- `" + line[:180].replace("`", "'") + "`")


if __name__ == "__main__":
    notes()
