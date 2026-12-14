"""Compare SmoothFont modes over grouped process launches."""

import argparse
import csv
from pathlib import Path
import re
from statistics import median

from summarize import ms, percentile
from summarize_cold import arm


ENTRY = re.compile(r"FRAMEBENCH_WORLD_ENTRY frames=(\d+) openNs=(\d+)")
REGISTRY = re.compile(r"FRAMEBENCH_REGISTRY recipes=(\d+) supplements=true")
LABELS = {"on": "启用（0）", "off": "禁用（1）"}
METRICS = {
    "first_world": "打开世界到首个可操作帧（毫秒）",
    "p95": "进场 8 秒 P95（毫秒）",
    "p99": "进场 8 秒 P99（毫秒）",
    "slow": "进场 8 秒慢帧数",
    "r": "首次 R 到首帧（毫秒）",
    "layout": "首次 R 布局累计（毫秒）",
    "wait": "首次 R 类别选定后等绘制（毫秒）",
    "draw": "首次 R 绘制（毫秒）",
    "u": "随后首次 U 到首帧（毫秒）",
}


def read_arm(root, round_number, mode, java):
    name = f"smoothfont-{round_number}-{mode}"
    directory = root / "measurements" / name
    raw = (root / f"{name}-stdout.log").read_text(encoding="utf-8", errors="replace")
    entry = ENTRY.search(raw)
    registry = REGISTRY.search(raw)
    if entry is None or registry is None or "FRAMEBENCH_COMPLETE" not in raw:
        raise ValueError(f"{name} did not complete entry and HEI measurements")
    with (directory / "world-entry.csv").open(newline="", encoding="utf-8") as stream:
        frames = [int(row["frame_ns"]) for row in csv.DictReader(stream)]
    if not frames or min(frames) <= 0 or len(frames) != int(entry[1]):
        raise ValueError(f"Invalid world-entry frames in {name}")
    actions, samples = arm(root, directory, java)
    recipe, uses = actions["recipe_first"], actions["uses_first"]
    if any(int(row["round"]) != round_number or row["condition"] != "on" for row in actions.values()):
        raise ValueError(f"Invalid round or disabled drop supplements in {name}")
    stacks = samples["recipe_first"]["after"] if samples is not None else {}
    return {
        "frames": len(frames), "pages": int(registry[1]), "first_world": ms(int(entry[2])),
        "p95": ms(percentile(frames, .95)), "p99": ms(percentile(frames, .99)),
        "slow": sum(frame > 33_300_000 for frame in frames),
        "r": ms(int(recipe["elapsed_ns"])), "layout": ms(int(recipe["layout_ns"])),
        "wait": ms(int(recipe["await_draw_ns"])), "draw": ms(int(recipe["draw_ns"])),
        "u": ms(int(uses["elapsed_ns"])),
        "font_samples": stacks.get("SmoothFont 字形纹理上传", 0) if samples is not None else None,
        "vanilla_samples": stacks.get("原版 Unicode 字形纹理加载", 0) if samples is not None else None,
    }


def report(root, rounds, java, all_modes=False):
    labels = {**LABELS, "optimized": "仅优化（2）"} if all_modes else LABELS
    results = {(number, mode): read_arm(root, number, mode, java)
               for number in range(1, rounds + 1) for mode in labels}
    pages = {row["pages"] for row in results.values()}
    if len(pages) != 1:
        raise ValueError("The HEI mob page count changed between runs")
    order = f"{rounds} 轮冷启动，每轮测三种模式并轮换启动顺序" if all_modes else f"{rounds} 对冷启动，交替反转顺序"
    lines = [
        "# v涛.4 SmoothFont 三种模式对照" if all_modes else "# v涛.4 SmoothFont 启用与禁用对照",
        "",
        f"静音独立桌面，{order}。所有轮次的 HEI 生物掉落页数为 {pages.pop()}。"
        "每次创建同一种子的平坦单人世界，采集首个可操作帧之后 8 秒的相邻帧间隔。"
        "等测试玩家状态就绪并稳定 8 秒后，执行首次 R 和随后首次 U。",
        "",
        "进场慢帧为超过 33.3 毫秒的帧。每项差值在同轮计算后取中位数，单位与指标相同。"
        "布局发生在调用方内部，与按键或绘制的耗时有重叠。",
        "",
    ]
    if all_modes:
        lines += [
            "| 指标 | 启用中位数 | 禁用中位数 | 仅优化中位数 | 仅优化减启用 | 仅优化减禁用 |",
            "|---|---:|---:|---:|---:|---:|",
        ]
    else:
        lines += [
            "| 指标 | 启用中位数 | 禁用中位数 | 同轮启用减禁用 | 差值中位数 |",
            "|---|---:|---:|---|---:|",
        ]
    for metric, title in METRICS.items():
        enabled = [results[number, "on"][metric] for number in range(1, rounds + 1)]
        disabled = [results[number, "off"][metric] for number in range(1, rounds + 1)]
        row = f"| {title} | {median(enabled):.2f} | {median(disabled):.2f} |"
        if all_modes:
            optimized = [results[number, "optimized"][metric] for number in range(1, rounds + 1)]
            vs_enabled = median(opt - on for opt, on in zip(optimized, enabled))
            vs_disabled = median(opt - off for opt, off in zip(optimized, disabled))
            lines.append(f"{row} {median(optimized):.2f} | {vs_enabled:+.2f} | {vs_disabled:+.2f} |")
        else:
            deltas = [on - off for on, off in zip(enabled, disabled)]
            values = "／".join(f"{value:+.2f}" for value in deltas)
            lines.append(f"{row} {values} | {median(deltas):+.2f} |")
    lines += [
        "",
        "| 轮次 | SmoothFont | 进场帧数 | 进场 P95 毫秒 | 慢帧 | R 首帧毫秒 | R 绘制毫秒 | SmoothFont 字形采样 | 原版字形采样 |",
        "|---:|---|---:|---:|---:|---:|---:|---:|---:|",
    ]
    for (number, mode), row in results.items():
        font = row["font_samples"] if row["font_samples"] is not None else "—"
        vanilla = row["vanilla_samples"] if row["vanilla_samples"] is not None else "—"
        lines.append(f"| {number} | {labels[mode]} | {row['frames']} | {row['p95']:.2f} | {row['slow']} | "
                     f"{row['r']:.2f} | {row['draw']:.2f} | {font} | {vanilla} |")
    lines += ["", "采样数用于确认调用路径，不能换算成墙钟耗时。"]
    return "\n".join(lines) + "\n"


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("root", type=Path)
    parser.add_argument("--rounds", type=int, default=3, choices=range(1, 11))
    parser.add_argument("--java", type=Path, help="Java 25 executable for reading JFR samples")
    parser.add_argument("--all-modes", action="store_true")
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    args.output.write_text(report(args.root, args.rounds, args.java, args.all_modes), encoding="utf-8")
