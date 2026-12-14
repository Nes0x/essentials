"""Compare Android gfxinfo summaries, without guessing unavailable frame metrics."""
import re
import sys
from pathlib import Path


def parse_report(text):
    patterns = {
        "total": r"(?m)^\s*Total frames rendered:\s*(\d+)",
        "janky": r"(?m)^\s*Janky frames:\s*(\d+)\s*\(",
    }
    data = {}
    for key, pattern in patterns.items():
        matches = re.findall(pattern, text)
        if len(matches) == 1:
            data[key] = int(matches[0])
    for percentile in (50, 90, 95, 99):
        matches = re.findall(rf"(?m)^\s*{percentile}th percentile:\s*(\d+(?:\.\d+)?)ms", text)
        if len(matches) == 1:
            data[f"p{percentile}_ms"] = float(matches[0])
    if data.get("total", 0) > 0 and 0 <= data.get("janky", -1) <= data["total"]:
        data["jank_pct"] = 100 * data["janky"] / data["total"]
    return data


def main(args):
    if len(args) != 2:
        print("Usage: visual_frame_report.py BEFORE.txt AFTER.txt", file=sys.stderr)
        return 2
    before, after = (parse_report(Path(path).read_text(encoding="utf-8", errors="replace")) for path in args)
    print("Metric | Before | After | Change")
    for key in ("total", "janky", "jank_pct", "p50_ms", "p90_ms", "p95_ms", "p99_ms"):
        a, b = before.get(key), after.get(key)
        delta = "n/a" if a is None or b is None else f"{b-a:+.2f}"
        print(f"{key} | {a if a is not None else 'n/a'} | {b if b is not None else 'n/a'} | {delta}")
    return 0 if before and after else 1


if __name__ == "__main__":
    raise SystemExit(main(sys.argv[1:]))
