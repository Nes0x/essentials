"""Run Gradle with bounded retries for dependency-resolution failures in CI."""
import re
import subprocess
import sys
import time
from pathlib import Path
import xml.etree.ElementTree as ET

MAVEN_RATE_LIMIT = re.compile(r"repo\.maven\.apache\.org.*(?:429|Too Many Requests)", re.I)
PLUGIN_RESOLUTION = re.compile(r"could not resolve plugin artifact '[^']+'", re.I)
ROBOLECTRIC_FAILURE = "Failed to fetch maven artifact org.robolectric:"


def retry_reason(output, started, reports=Path("app/build/test-results/testDebugUnitTest")):
    if MAVEN_RATE_LIMIT.search(output):
        return "Maven Central rate limit"
    if PLUGIN_RESOLUTION.search(output):
        return "Gradle plugin resolution failure"
    if ":app:testDebugUnitTest FAILED" not in output:
        return None
    failures = []
    for path in reports.glob("*.xml"):
        if path.stat().st_mtime < started:
            continue
        try:
            root = ET.parse(path).getroot()
        except (ET.ParseError, OSError):
            return None
        failures.extend(node for node in root.iter() if node.tag in ("failure", "error"))
    if failures and all(
        ROBOLECTRIC_FAILURE in ((node.get("message") or "") + " " + (node.text or ""))
        for node in failures
    ):
        return "Robolectric runtime download failure"
    return None


def main(args):
    if not args:
        return 2
    for attempt, delay in enumerate((30, 90, None), 1):
        started = time.time()
        lines = []
        with subprocess.Popen(
            args, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
            text=True, errors="replace", bufsize=1
        ) as process:
            for line in process.stdout:
                print(line, end="", flush=True)
                lines.append(line)
            status = process.wait()
        if status == 0:
            return 0
        if status < 0:
            return 128 - status
        reason = retry_reason("".join(lines), started)
        if not reason or delay is None:
            return status
        print(f"::warning::{reason}; retry {attempt}/2 in {delay}s.", flush=True)
        time.sleep(delay)
    return 1


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
