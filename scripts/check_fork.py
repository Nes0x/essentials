"""Verify the documented Island settings and Android resource fallback."""
from pathlib import Path
import re
import sys
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]


def check(root):
    main = root / "app/src/main"
    repo = main / "java/com/sameerasw/essentials/data/repository"
    settings = (repo / "ForkNotificationSettings.kt").read_text(encoding="utf-8")
    aliases = (repo / "SettingsRepository.kt").read_text(encoding="utf-8")
    guide = (root / "docs/FORK.md").read_text(encoding="utf-8")
    declared = re.findall(r'const val (\w+) = "(island_\w+)"', settings)
    keys = [key for _, key in declared]
    documented = re.findall(r"^\| `(island_\w+)` \|", guide, re.M)
    if not keys or len(set(keys)) != len(keys) or sorted(keys) != sorted(documented):
        yield f"Island keys differ or repeat: Kotlin {keys}, docs {documented}"
    for name, key in declared:
        expected = rf"\bKEY_{key.upper()}\s*=\s*ForkNotificationSettings[.]{name}\b"
        if not re.search(expected, aliases):
            yield f"Missing settings alias for {key}"
    regional = ET.parse(main / "res/values-pl-rPL/strings.xml").getroot()
    if regional.tag != "resources" or len(regional):
        yield "Move Polish strings into values-pl to preserve pl-PL fallback."


if __name__ == "__main__":
    errors = list(check(ROOT))
    if errors:
        sys.exit("\n".join(errors))
    print("Fork preferences and Polish resource fallback OK")
