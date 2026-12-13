"""Generate a bounded list of first-parent changes for the signed APK."""
import re
from subprocess import check_output


def git(*args):
    return check_output(["git", *args], text=True).strip()


def notes():
    head = git("rev-parse", "HEAD")
    previous = git("describe", "--tags", "--first-parent", "--match", "fork-v*-build.*",
                   "--abbrev=0", "--always", "HEAD^")
    if re.fullmatch(r"fork-v[0-9][0-9A-Za-z.-]*-build[.]\d+", previous):
        span = f"{previous}..{head}"
        print(f"## Changes since {previous}\n")
        print(f"[Full comparison](https://github.com/Nes0x/essentials/compare/{previous}...{head})\n")
    else:
        span = head
        print("## Recent changes\n")
    translations = {
        '1216182af': 'feat(island): add visibility exceptions and rule previews (#4)',
        'b067650ad': 'fix(island): remove notification pulsing and flashing (#3)',
        'fe76892f7': 'fix(island): prevent notification icons from flickering or disappearing when switching apps (#2)',
        '484b47e2b': 'feat(island): add app and screen-mode rules and handle message edits (#1)',
    }
    for line in git("log", "--first-parent", "-12", "--format=%h %s", span).splitlines():
        sha = line.split(' ', 1)[0]
        if sha in translations:
            line = f'{sha} {translations[sha]}'
        # Keep other commit subjects literal, including mentions and Markdown.
        print("- `" + line[:180].replace("`", "'") + "`")


if __name__ == "__main__":
    notes()
