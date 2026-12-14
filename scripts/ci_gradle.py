"""Run Gradle with bounded retries for dependency-resolution failures in CI."""
import os
import re
import subprocess
import sys
import time
from pathlib import Path
import xml.etree.ElementTree as ET

CENTRAL = "https://repo.maven.apache.org/maven2"
MIRROR = "https://maven-central.storage-download.googleapis.com/maven2"
MAVEN_RATE_LIMIT = re.compile(r"(?:repo\.maven\.apache\.org|maven-central\.storage-download\.googleapis\.com).*?(?:429|Too Many Requests)", re.I)
MAVEN_MIRROR_FAILURE = re.compile(r"maven-central\.storage-download\.googleapis\.com.*(?:Could not|404|50[0234]|timed out|unavailable|not found)", re.I)
PLUGIN_RESOLUTION = re.compile(r"could not resolve plugin artifact '[^']+'", re.I)
ROBOLECTRIC_FAILURE = "Failed to fetch maven artifact org.robolectric:"


def retry_reason(output, started, reports=Path("app/build/test-results/testDebugUnitTest")):
    if MAVEN_RATE_LIMIT.search(output):
        return "Maven Central rate limit"
    if MAVEN_MIRROR_FAILURE.search(output):
        return "Maven Central mirror unavailable"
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


def attempt_environment(base, mirror):
    """Change only the Maven Central endpoint, including Robolectric's separate resolver."""
    env = dict(base)
    env["CI_MAVEN_MIRROR"] = "1" if mirror else "0"
    if "JAVA_TOOL_OPTIONS" in env:
        old, new = (CENTRAL, MIRROR) if mirror else (MIRROR, CENTRAL)
        env["JAVA_TOOL_OPTIONS"] = env["JAVA_TOOL_OPTIONS"].replace(old, new)
    return env


def main(args):
    if not args:
        return 2
    # First retain the normal repository/cache identity. On a transient download
    # failure, switch to Google's documented Central mirror instead of hammering
    # the same server. Return to Central for the last bounded attempt.
    initial_mirror = os.environ.get("CI_MAVEN_MIRROR") == "1"
    for attempt, delay in enumerate((5, 90, None), 1):
        mirror = initial_mirror if attempt != 2 else not initial_mirror
        env = attempt_environment(os.environ, mirror)
        started = time.time()
        lines = []
        with subprocess.Popen(
            args, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
            text=True, errors="replace", bufsize=1, env=env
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
        print(f"::warning::{reason}; retry {attempt}/2 using the alternate Maven Central endpoint in {delay}s.", flush=True)
        time.sleep(delay)
    return 1


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
