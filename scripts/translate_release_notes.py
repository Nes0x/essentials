"""Preview or update existing release descriptions only; never modify tags or assets."""
import argparse
import difflib
import json
from pathlib import Path
import subprocess

REPOSITORY = "Nes0x/essentials"
PLAN = Path(__file__).with_name("release_notes_translation.json")

def gh(*args, data=None):
    return subprocess.check_output(
        ["gh", "api", *args], input=data, text=True
    )

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--apply", action="store_true", help="Explicitly apply reviewed body edits")
    args = parser.parse_args()
    plan = json.loads(PLAN.read_text(encoding="utf-8"))
    pending = []
    for tag, item in plan.items():
        endpoint = f"repos/{REPOSITORY}/releases/{item['id']}"
        current = json.loads(gh(endpoint))
        if current["tag_name"] != tag:
            raise SystemExit(f"Unexpected tag for release {item['id']}")
        if current["body"] == item["after"]:
            print(f"{tag}: already translated")
            continue
        if current["body"] != item["before"]:
            raise SystemExit(f"{tag}: body changed since review; refusing to overwrite")
        print("".join(difflib.unified_diff(
            item["before"].splitlines(keepends=True),
            item["after"].splitlines(keepends=True),
            fromfile=tag + " (current)", tofile=tag + " (English)"
        )))
        pending.append((tag, endpoint, item))
    if not args.apply:
        print("Dry run: no GitHub release was changed.")
        return
    for tag, endpoint, item in pending:
        current = json.loads(gh(endpoint))
        if current["tag_name"] != tag or current["body"] != item["before"]:
            raise SystemExit(f"{tag}: release changed during review")
        updated = json.loads(gh("--method", "PATCH", endpoint, "--input", "-", data=json.dumps({"body": item["after"]})))
        if updated["body"] != item["after"] or updated["tag_name"] != tag:
            raise SystemExit(f"{tag}: verify release manually")
        print(f"{tag}: description updated; tag and assets not modified")

if __name__ == "__main__":
    main()
