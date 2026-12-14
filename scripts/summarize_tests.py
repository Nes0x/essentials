"""Write a concise unit test summary without logging test failure contents."""
from pathlib import Path
import os
import xml.etree.ElementTree as ET

totals = dict(tests=0, failures=0, errors=0, skipped=0)
reports = list(Path(".").glob("**/build/test-results/testDebugUnitTest/*.xml"))
for report in reports:
    suite = ET.parse(report).getroot()
    for key in totals:
        totals[key] += int(suite.get(key, 0))
summary = "### Unit tests\n\n"
if reports:
    summary += " | ".join(f"{key}: {value}" for key, value in totals.items()) + "\n"
else:
    summary += "No unit test reports found; no result inferred.\n"
print(summary)
if os.environ.get("GITHUB_STEP_SUMMARY"):
    with open(os.environ["GITHUB_STEP_SUMMARY"], "a") as out:
        out.write(summary)
