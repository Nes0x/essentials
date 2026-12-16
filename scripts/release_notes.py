"""Review the changes since the previous release or validate curated release notes."""
import argparse
from pathlib import Path
import re
import subprocess
import sys

import tomllib

ROOT = Path(__file__).resolve().parents[1]
CONFIG = tomllib.loads((ROOT / "config/release-notes.toml").read_text(encoding="utf-8"))
SECTIONS = (
    "New Features",
    "Improvements",
    "Bug Fixes",
    "Performance",
    "Breaking Changes",
)


def git(*args):
    return subprocess.check_output(["git", *args], cwd=ROOT, text=True).strip()


def previous_release_tag(head="HEAD"):
    try:
        tag = git(
            "describe",
            "--tags",
            "--first-parent",
            "--match",
            CONFIG["tag_pattern"],
            "--abbrev=0",
            f"{head}^",
        )
    except subprocess.CalledProcessError:
        return None
    return tag if re.fullmatch(CONFIG["tag_regex"], tag) else None


def validate_notes(text):
    lines = text.strip().splitlines()
    if not lines:
        raise ValueError("Release notes are required.")

    section_positions = []
    seen_sections = set()
    for index, line in enumerate(lines):
        if line.startswith("#"):
            match = re.fullmatch(r"## (.+)", line)
            if not match or match[1] not in SECTIONS:
                raise ValueError(f"Unsupported heading: {line}")
            section = match[1]
            if section in seen_sections:
                raise ValueError(f"Duplicate section: {section}")
            seen_sections.add(section)
            section_positions.append((index, section))

    if not section_positions:
        raise ValueError("Add at least one supported release-notes section.")
    if section_positions[0][0] != 0:
        raise ValueError("Start with a supported section heading; do not add a title or preamble.")
    order = [SECTIONS.index(section) for _, section in section_positions]
    if order != sorted(order):
        raise ValueError("Release-notes sections must use the documented order.")

    bullets = set()
    for position, (start, section) in enumerate(section_positions):
        end = section_positions[position + 1][0] if position + 1 < len(section_positions) else len(lines)
        body = [line.strip() for line in lines[start + 1:end] if line.strip()]
        if not body or any(not line.startswith("- ") or not line[2:].strip() for line in body):
            raise ValueError(f"{section} must contain one or more non-empty bullet points.")
        for line in body:
            normalized = line[2:].strip().casefold()
            if normalized in {"...", "…", "todo", "tbd"}:
                raise ValueError(f"Replace the placeholder release note: {line}")
            if normalized in bullets:
                raise ValueError(f"Duplicate release note: {line}")
            bullets.add(normalized)
    return "\n".join(lines) + "\n"


def review(require_previous_release=False):
    head = git("rev-parse", "HEAD")
    print("# Release change review\n")
    print(f"Current commit: `{head}`\n")
    previous = previous_release_tag()
    if previous is None:
        print("No previous fork release tag is available; fetch the release tags before reviewing.")
        return not require_previous_release

    base = git("rev-parse", f"{previous}^{{commit}}")
    comparison = f"https://github.com/{CONFIG['repository']}/compare/{previous}...{head}"
    print(f"Previous release (stable or beta): `{previous}` (`{base}`)\n")
    print(f"[Review the complete source diff]({comparison})\n")
    changed = git("diff", "--name-status", "--find-renames", previous, head)
    print("## Changed files\n")
    print("```text")
    print(changed or "(no changed files)")
    print("```\n")
    summary = git("diff", "--stat", "--find-renames", previous, head)
    print("## Diff summary\n")
    print("```text")
    print(summary or "(no changes)")
    print("```\n")
    print(
        "Write notes from the user-visible behavior in the source diff, not from commit titles. "
        "The previous release may be a beta; describe only changes since that release."
    )
    return True


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--review", action="store_true", help="show the source diff since the previous release")
    mode.add_argument("--validate", action="store_true", help="validate curated notes read from standard input")
    parser.add_argument("--output", type=Path, help="write validated notes to this path")
    parser.add_argument(
        "--require-previous-release",
        action="store_true",
        help="fail if no previous fork release tag is available (for release runs)",
    )
    args = parser.parse_args()

    if args.validate:
        if args.output is None or args.require_previous_release:
            parser.error("--validate requires --output and cannot be combined with --require-previous-release")
        try:
            notes = validate_notes(sys.stdin.read())
        except ValueError as error:
            parser.error(str(error))
        args.output.write_text(notes, encoding="utf-8")
        print(f"Validated curated release notes: {args.output}")
    else:
        if args.output is not None:
            parser.error("--output is only valid with --validate")
        if not review(args.require_previous_release):
            raise SystemExit("Cannot prepare a release without a previous release tag; fetch release tags.")


if __name__ == "__main__":
    main()
