"""Choose PR jobs using GitHub-style path filters and the actual merge diff."""
import json
import os
import re
import subprocess


def matches(path, patterns):
    included = False
    for pattern in patterns:
        glob = pattern.removeprefix("!")
        rx = re.escape(glob).replace(r"\*\*", ".*").replace(r"\*", "[^/]*")
        if re.fullmatch(rx, path):
            included = not pattern.startswith("!")
    return included


def main():
    changes = subprocess.check_output(
        ["git", "diff", "--no-renames", "--name-only", "-z", "HEAD^1", "HEAD"]
    ).decode(errors="surrogateescape").split("\0")
    with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as output:
        for name in ("android", "compatibility"):
            patterns = json.loads(os.environ[name.upper() + "_PATHS"])
            result = any(matches(path, patterns) for path in changes if path)
            print(f"{name}={str(result).lower()}", file=output)


if __name__ == "__main__":
    main()
