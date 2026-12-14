"""Read paired HEI query timings and attribute the cold path with JFR stacks."""

import argparse
from collections import Counter
import csv
from datetime import datetime, timedelta
from pathlib import Path
import re
import statistics
import subprocess


MARKER = re.compile(r"FRAMEBENCH_COLD_DISPATCH_(START|END) (\w+_first) (\S+)")
ARMS = {"recipe_first": "首次 R", "uses_first": "首次 U"}


def stamp(value):
    return datetime.fromisoformat(value.replace("Z", "+00:00"))


def frames_by_phase(recording, java, windows):
    arguments = [str(value) for key, times in windows.items()
                 for value in (key, *(time.isoformat() for time in times))]
    samples = subprocess.run(
        [java, Path(__file__).with_name("ColdQuerySamples.java"), recording, *arguments],
        check=True, capture_output=True, encoding="utf-8",
    )
    result = {key: {"dispatch": Counter(), "after": Counter()} for key in windows}
    for line in samples.stdout.splitlines():
        key, phase, *methods = line.split("\t")
        result[key][phase][classify([method.split(":", 1) for method in methods])] += 1
    return result


def classify(methods):
    if any(name == "jeresources.util.Font" and method in {"<init>", "<clinit>"} for name, method in methods):
        return "JER 字体初始化"
    if any(name.startswith("dev.rlcraftceaddons.ceqol.compat.drops.") for name, _ in methods):
        return "CE QoL 掉落适配"
    if any(name == "bre.smoothfont.util.GLUtils" and method == "uploadTextureImage" for name, method in methods):
        return "SmoothFont 字形纹理上传"
    if (any(name == "net.minecraft.client.gui.FontRenderer" and method == "func_78277_a"
            for name, method in methods)
            and any(name == "net.minecraft.client.renderer.texture.SimpleTexture" and method == "func_110551_a"
                    for name, method in methods)):
        return "原版 Unicode 字形纹理加载"
    if any(name == "jeresources.compatibility.MobRegistryImpl" and method == "applyRenderHooks"
           for name, method in methods):
        return "JER 实体渲染兼容"
    if any(name.startswith(("org.spongepowered.asm.", "org.objectweb.asm."))
           or name.startswith("java.lang.ClassLoader") and method == "defineClass0"
           for name, method in methods):
        return "类加载与字节码转换"
    if any(name.startswith(("net.minecraft.client.renderer.entity.RenderItem",
                            "net.minecraft.client.renderer.RenderItem"))
           for name, _ in methods):
        return "物品渲染"
    if any(name.startswith(("net.minecraft.client.renderer.entity.", "jeresources.util.RenderHelper"))
           for name, _ in methods):
        return "实体渲染"
    if any("RecipeRegistry" in name or "RecipeMap" in name or "RecipeCategoryLookup" in name
           for name, _ in methods):
        return "HEI 配方索引查询"
    if any(name.startswith("mezz.jei.gui.recipes.") for name, _ in methods):
        return "结果布局与绘制"
    if any(name.startswith("org.lwjgl.") for name, _ in methods):
        return "图形调用"
    owner, method = methods[0]
    return f"`{owner.rsplit('.', 1)[-1]}.{method}`"


def arm(root, directory, java):
    name = directory.name
    with (directory / "actions-hei.csv").open(newline="", encoding="utf-8") as stream:
        data = {r["action"]: r for r in csv.DictReader(stream) if r["action"] in ARMS}
    if data.keys() != ARMS.keys():
        raise ValueError(f"{name} lacks a cold R or U")
    if not java:
        return data, None
    raw = (root / f"{name}-stdout.log").read_text(encoding="utf-8", errors="replace")
    marks = {(action, phase): stamp(time) for phase, action, time in MARKER.findall(raw)}
    windows = {}
    for action, row in data.items():
        start = marks[action, "START"]
        end = marks[action, "END"]
        frame_end = max(end, start + timedelta(microseconds=int(row["elapsed_ns"]) / 1000))
        windows[action] = start, end, frame_end
    return data, frames_by_phase(root / f"{name}.jfr", java, windows)


def describe(values):
    return "、".join(f"{name} {count}" for name, count in values.most_common(5)) or "无样本"


def report(root, java):
    lines = [
        "# HEI 首次查询耗时",
        "",
        "所有运行采用 v涛.4 隔离实例。分别统计游戏启动后第一次 R、以及同次启动中随后第一次 U。",
        "耗时单位为毫秒。最后一列包括输入处理结束后到首帧的渲染和帧调度。",
        "",
        "| 轮次 | 掉落补充 | 查询 | 到首帧 | HEI 按键处理 | 确认类别 | 余下到首帧 |",
        "|---:|---|---|---:|---:|---:|---:|",
    ]
    records = {}
    samples = {}
    split_records = []
    for directory in sorted((root / "measurements").glob("hei-*")):
        if not directory.is_dir():
            continue
        data, stacks = arm(root, directory, java)
        for action, row in data.items():
            total, dispatch, category = [int(row[k]) / 1e6 for k in ("elapsed_ns", "dispatch_ns", "category_ns")]
            records[int(row["round"]), row["condition"], action] = total, dispatch, category, max(0, total - dispatch - category)
            lines.append(f"| {row['round']} | {row['condition']} | {ARMS[action]} | {total:.2f} | "
                         f"{dispatch:.2f} | {category:.2f} | {max(0, total - dispatch - category):.2f} |")
            if row.get("draw_ns"):
                split_records.append((row, action))
        if stacks is not None:
            samples[directory.name] = stacks
    if not records:
        raise ValueError("No cold query measurements")
    rounds = sorted({key[0] for key in records})
    if {(r, mode, action) for r in rounds for mode in ("on", "off") for action in ARMS} == records.keys():
        lines += ["", "| 查询 | 到首帧差值中位数 | HEI 按键差值中位数 |", "|---|---:|---:|"]
        for action in ARMS:
            total, dispatch = [
                statistics.median(records[r, "on", action][column] - records[r, "off", action][column]
                                  for r in rounds) for column in (0, 1)
            ]
            lines.append(f"| {ARMS[action]} | {total:+.2f} | {dispatch:+.2f} |")
    if split_records:
        lines += ["", "## HEI 布局与首帧分段", "",
                  "布局统计包含在触发它的阶段里，不能与其他列直接相加。"
                  "等到绘制开始包括帧调度和其间完成的其他游戏工作。",
                  "", "| 轮次 | 掉落补充 | 查询 | 布局调用数 | 布局 ms | 等到开始画 ms | HEI 绘制 ms | 绘制结束到帧末 ms |",
                  "|---:|---|---|---:|---:|---:|---:|---:|"]
        for row, action in split_records:
            layout, wait, draw, tail = [int(row[k]) / 1e6 for k in
                                        ("layout_ns", "await_draw_ns", "draw_ns", "frame_tail_ns")]
            lines.append(f"| {row['round']} | {row['condition']} | {ARMS[action]} | {row['layout_calls']} | "
                         f"{layout:.2f} | {wait:.2f} | {draw:.2f} | {tail:.2f} |")
    if samples:
        lines += ["", "## JFR 客户端线程采样",
                  "", "采样数用于定位调用栈，不能直接换算成各段的墙钟耗时。",
                  "", "| 运行 | 查询 | 按键与类别阶段 | 到首帧阶段 |", "|---|---|---|---|"]
        for name, data in samples.items():
            for action, parts in data.items():
                lines.append(f"| {name} | {ARMS[action]} | {describe(parts['dispatch'])} | {describe(parts['after'])} |")
    return "\n".join(lines) + "\n"


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("root", type=Path)
    parser.add_argument("--java", type=Path, help="Java 25 executable for reading JFR samples")
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    args.output.write_text(report(args.root, args.java), encoding="utf-8")
