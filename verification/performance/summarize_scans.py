"""Summarize scans from an isolated Cleanroom -CompareScans run (durations in microseconds)."""
import argparse
from collections import defaultdict
from pathlib import Path
import re
from statistics import median


def summarize(path):
    text = path.read_text(encoding="utf-8", errors="replace")
    if "SCAN_BENCH_PASS" not in text or "DROPS_SMOKE_COMPLETE" not in text:
        raise ValueError("Missing completed scan and mob checks")
    samples = defaultdict(list)
    for name, typical, p95 in re.findall(r"SCAN_US (\w+) median=([.\d]+) p95=([.\d]+)", text):
        samples[name].append((float(typical), float(p95)))
    print(re.search(r"SCAN_COUNTS .+", text)[0])
    for name in ("mobs", "spawners", "category"):
        before, after = samples["old_" + name], samples["new_" + name]
        if len(before) != 6 or len(after) != 6:
            raise ValueError("Expected six paired runs of " + name)
        for index, metric in enumerate(("median", "p95")):
            old = median(row[index] for row in before)
            new = median(row[index] for row in after)
            count = sum(b[index] < a[index] for a,b in zip(before, after))
            print(f"{name} {metric}: {old:.3f} -> {new:.3f} us, {100*(new/old-1):+.1f}%, faster in {count}/6")
    for name, ticks in (("containers", 1), ("disabled100", 100)):
        typical, p95 = map(median, zip(*samples[name]))
        print(f"{name} median {typical/ticks:.4f} us, p95 {p95/ticks:.4f} us")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("log", type=Path)
    summarize(parser.parse_args().log)
