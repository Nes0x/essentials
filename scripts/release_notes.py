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
    for line in git("log", "--first-parent", "-12", "--format=%h %s", span).splitlines():
        # Keep commit subjects literal, including mentions and Markdown.
        print("- `" + line[:180].replace("`", "'") + "`")


if __name__ == "__main__":
    notes()
