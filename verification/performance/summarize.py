"""Summarize frame intervals and action latency from paired CE QoL runs."""

import argparse
from collections import defaultdict
import csv
from math import ceil
from pathlib import Path
import statistics


def percentile(values, fraction):
    ordered = sorted(values)
    return ordered[max(0, ceil(len(ordered) * fraction) - 1)]


def ms(ns):
    return ns / 1_000_000


def read_runs(roots):
    frames = {}
    actions = defaultdict(list)
    for root in roots:
        for path in sorted(root.rglob("*-frames.csv")):
            scene, round_number, condition, _ = path.stem.split("-")
            key = scene, int(round_number), condition
            if key in frames:
                raise ValueError(f"Duplicate frame sample: {key}")
            with path.open(newline="", encoding="utf-8") as stream:
                intervals = [int(row["frame_ns"]) for row in csv.DictReader(stream)]
            if not intervals or min(intervals) <= 0:
                raise ValueError(f"Invalid frame intervals in {path}")
            frames[key] = (len(intervals), len(intervals) * 1e9 / sum(intervals),
                           ms(percentile(intervals, .50)), ms(percentile(intervals, .95)),
                           ms(percentile(intervals, .99)), sum(ns > 33_300_000 for ns in intervals))
        for path in sorted(root.rglob("actions-*.csv")):
            with path.open(newline="", encoding="utf-8") as stream:
                for row in csv.DictReader(stream):
                    name = row["action"]
                    if name.startswith("hotbar_"):
                        name = "hotbar"
                    actions[row["scene"], int(row["round"]), row["condition"], name].append(int(row["elapsed_ns"]))
    return frames, actions


def report(frames, actions, rounds):
    labels = {"temperature": "温度分析", "thirst": "手持补水", "hei": "HEI 掉落"}
    action_labels = {"temperature_open": "打开分析面板", "hotbar": "切换手持物品", "next_page": "尝试翻页",
                     "recipe_first": "首次 R", "recipe_repeat": "重复 R",
                     "uses_first": "首次 U", "uses_repeat": "重复 U"}
    expected = {(scene, r, mode) for scene in labels for r in range(1, rounds + 1) for mode in ("off", "on")}
    if expected != frames.keys():
        raise ValueError(f"Missing samples: {sorted(expected - frames.keys())}. Unexpected: {sorted(frames.keys() - expected)}")

    lines = [
        "# CE QoL 1.4.30 帧耗时对照",
        "",
        "v涛.4 隔离客户端，1024×640，视距 14，VSync 关闭，帧率上限 200。"
        "前两项在同一局测试世界切换。HEI 在每次切换后重启，让额外掉落实际重新注册。",
        "",
        f"每组预热 15 秒，再采集 30 秒。每项有 {rounds} 对，奇偶轮反转先后顺序。"
        "帧耗时采用相邻客户端渲染结束事件的时间差，单位为毫秒。"
        "P95、P99 使用最近秩。慢帧指超过 33.3 毫秒的帧。",
        "",
        f"共记录 {sum(window[0] for window in frames.values()):,} 帧。",
        "",
        "## 各组中位数",
        "",
        "| 场景 | 状态 | FPS | P50 | P95 | P99 | 慢帧/30秒 |",
        "|---|---|---:|---:|---:|---:|---:|",
    ]
    for scene, label in labels.items():
        for mode, name in (("off", "关闭"), ("on", "开启")):
            entries = [frames[scene, r, mode] for r in range(1, rounds + 1)]
            fps, p50, p95, p99, slow = [statistics.median(column) for column in zip(*entries)][1:]
            lines.append(f"| {label} | {name} | {fps:.1f} | {p50:.2f} | {p95:.2f} | {p99:.2f} | {slow:.0f} |")

    lines += [
        "",
        "## 同轮差值",
        "",
        "按同一轮的开启值减关闭值，取差值的中位数。括号内是差值为正的轮数。",
        "",
        "| 场景 | P95 差值 | P99 差值 | 慢帧差值 |",
        "|---|---:|---:|---:|",
    ]
    for scene, label in labels.items():
        deltas = [[frames[scene, r, "on"][column] - frames[scene, r, "off"][column]
                   for r in range(1, rounds + 1)] for column in (3, 4, 5)]
        formatted = [f'{statistics.median(values):+.2f}（{sum(value > 0 for value in values)}/{rounds}）'
                     for values in deltas]
        lines.append(f"| {label} | " + " | ".join(formatted) + " |")

    lines += [
        "",
        "## 每轮原始统计",
        "",
        "| 场景 | 轮次 | 状态 | 帧数 | FPS | P50 | P95 | P99 | 慢帧 |",
        "|---|---:|---|---:|---:|---:|---:|---:|---:|",
    ]
    for (scene, number, mode), (count, fps, p50, p95, p99, slow) in frames.items():
        lines.append(f"| {labels[scene]} | {number} | {mode} | {count} | {fps:.1f} | {p50:.2f} | {p95:.2f} | {p99:.2f} | {slow} |")

    lines += ["", "## 操作到首个绘制完成帧", "",
              "| 场景 | 操作 | 状态 | 样本数 | P50 | P95 |",
              "|---|---|---|---:|---:|---:|"]
    combined = defaultdict(list)
    for (scene, _, mode, action), values in actions.items():
        combined[scene, action, mode].extend(values)
    for (scene, action, mode), values in sorted(combined.items()):
        lines.append(f"| {labels[scene]} | {action_labels[action]} | {mode} | {len(values)} | "
                     f"{ms(percentile(values, .50)):.2f} | {ms(percentile(values, .95)):.2f} |")

    lines += ["", "## HEI 首次查询的每轮差值", "",
              "分别统计每次启动后的首个 R 和 U。U 操作发生在 R 之后。",
              "", "| 查询 | 每轮开启减关闭（毫秒） | 差值中位数（毫秒） |", "|---|---|---:|"]
    for action in ("recipe_first", "uses_first"):
        deltas = [ms(statistics.median(actions["hei", r, "on", action])
                     - statistics.median(actions["hei", r, "off", action])) for r in range(1, rounds + 1)]
        lines.append(f"| {action_labels[action]} | " + "、".join(f"{value:+.1f}" for value in deltas)
                     + f" | {statistics.median(deltas):+.1f} |")
    return "\n".join(lines) + "\n"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("root", type=Path, nargs="+")
    parser.add_argument("--rounds", type=int, default=5)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    text = report(*read_runs(args.root), args.rounds)
    args.output.write_text(text, encoding="utf-8")


if __name__ == "__main__":
    main()
