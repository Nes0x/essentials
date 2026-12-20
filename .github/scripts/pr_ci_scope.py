"""Choose PR jobs using GitHub-style path filters and the actual merge diff."""
import json
import os
import re
import subprocess


ANDROID_PATHS = ["app/**", "gradle/**", "*.gradle.kts", "gradle.properties", "gradlew*", "scripts/ci_gradle.py", "scripts/test_emulator.sh", "scripts/summarize_tests.py", "scripts/release_notes.py", ".github/scripts/release_candidate.py", ".github/workflows/fork-release.yml", "island-sdk*/**", "stub/**"]
COMPATIBILITY_PATHS = [
    "app/src/main/java/com/sameerasw/essentials/island/remote/**",
    "app/build.gradle.kts",
    "island-sdk*/**", "gradle/**", "*.gradle.kts", "gradle.properties", "gradlew*", "scripts/ci_gradle.py", "scripts/test_ci_gradle.py", ".github/workflows/compatibility.yml",
]


def matches(path, patterns):
    included = False
    for pattern in patterns:
        glob = pattern.removeprefix("!")
        rx = re.escape(glob).replace(r"\*\*", ".*").replace(r"\*", "[^/]*")
        if re.fullmatch(rx, path):
            included = not pattern.startswith("!")
    return included


def main():
    # Only defer expensive jobs for an explicit draft. Ready events use the full merge diff.
    with open(os.environ["GITHUB_EVENT_PATH"], encoding="utf-8") as event:
        draft = json.load(event)["pull_request"].get("draft") is True
    changes = [] if draft else subprocess.check_output(
        ["git", "diff", "--no-renames", "--name-only", "-z", "HEAD^1", "HEAD"]
    ).decode(errors="surrogateescape").split("\0")
    with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as output:
        for name, patterns in (("android", ANDROID_PATHS), ("compatibility", COMPATIBILITY_PATHS)):
            result = any(matches(path, patterns) for path in changes if path)
            print(f"{name}={str(result).lower()}", file=output)


if __name__ == "__main__":
    main()
