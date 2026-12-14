"""Validate common toolchain settings and optionally compare a sibling checkout."""
import argparse
from pathlib import Path
import re
import tomllib

ROOT = Path(__file__).resolve().parents[1]
SHARED = (".editorconfig", ".github/dependabot.yml", "docs/ECOSYSTEM_STANDARDS.md",
          "scripts/release_notes.py", "scripts/check_release_hygiene.py",
          "scripts/check_ecosystem.py", ".agents/skills/android-development/SKILL.md",
          ".agents/skills/release-management/SKILL.md", ".agents/skills/island-sdk/SKILL.md")
KEYS = ("agp", "kotlin", "composeBom", "activityCompose", "junit")


def read(root):
    versions = tomllib.loads((root / "gradle/libs.versions.toml").read_text())["versions"]
    wrapper = (root / "gradle/wrapper/gradle-wrapper.properties").read_text()
    digest = re.search(r"^distributionSha256Sum=([a-f0-9]{64})$", wrapper, re.M)
    url = re.search(r"^distributionUrl=(.+)$", wrapper, re.M)
    if not digest or not url:
        raise SystemExit(f"{root}: Gradle wrapper missing URL or SHA-256")
    return {**{key: versions[key] for key in KEYS}, "wrapper": url[1], "sha256": digest[1]}


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--peer", type=Path, help="Compare another reviewed ecosystem checkout")
    args = parser.parse_args()
    ours = read(ROOT)
    for path in SHARED:
        if not (ROOT / path).is_file():
            raise SystemExit(f"Missing shared file: {path}")
    if args.peer:
        theirs = read(args.peer)
        differences = [key for key in ours if ours[key] != theirs[key]]
        differences += [path for path in SHARED
                        if not (args.peer / path).is_file() or
                        (ROOT / path).read_bytes() != (args.peer / path).read_bytes()]
        if differences:
            raise SystemExit("Ecosystem drift: " + ", ".join(differences))
    print("Ecosystem checks passed")


if __name__ == "__main__":
    main()
