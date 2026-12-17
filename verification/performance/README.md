# CE QoL 帧耗时基准

计时模组只放进隔离副本。它通过相邻客户端渲染结束事件的时间差记录帧耗时，也记录操作到首个绘制完成帧的时间。HEI 使用实际的 `R` 和 `U` 处理器，翻页和悬停走真实界面。后台窗口使用固定坐标调用 HEI 原有的绘制函数。

从项目根目录运行。源目录使用已经准备好的 Cleanroom v涛.4 测试副本，包含要测的 CE QoL 成品和 java.args。脚本另建副本，跳过源存档、掉落测试用 JAR 和它追加掉落的测试脚本。后台启动工具会将测试实例主音量设为 0。

```powershell
& ./verification/performance/run-frame-bench.ps1 -SourceFixture build/runtime-drops-v4-1430-baseline -RunName runtime-framebench-1430-hud
& ./verification/performance/run-frame-bench.ps1 -SourceFixture build/runtime-drops-v4-1430-baseline -RunName runtime-framebench-1430-hei -Suite hei
python -B verification/performance/summarize.py build/runtime-framebench-1430-hud/measurements build/runtime-framebench-1430-hei/measurements --output build/framebench-1.4.30.md
```

两项 HUD 的对照在同一局平坦生存世界中完成，每轮在相同视角测试。补水每半秒轮换一次木棍、苹果和水瓶。HEI 每次重启时新建同一种子、同一站位的测试世界。在两组都可查的 JER 类别里查询骨头和骷髅刷怪蛋，然后翻页及悬停。首次冷查询与预热后的重复查询分别记录。首次 `U` 在首次 `R` 之后。准备时取消测试角色的延迟开局饰品弹窗，避免计时过程中暂停游戏。

正式测试包含 30 个采样窗口，每窗预热 15 秒并采样 30 秒，总计 22.5 分钟，加上 11 次整包启动。每轮交换开关先后顺序，HUD 和 HEI 两套测试需串行执行。各窗口的原始纳秒记录保存在副本的 `measurements` 目录，启动日志包含分辨率、视距、实际渴值、HEI 注册页数和可见悬停帧数。

定位首次查询时，用 `-Suite hei -ColdProfile`。每次启动先让隔离世界稳定 8 秒，再记录第一次 R 和随后第一次 U。输出包括实际查询处理、选中 JER 类别和到首帧的分段时间，以及 Java 25 的 JFR 采样。要比较单个代码改动，可用 `-Artifact` 替换隔离副本内的模组，用 `-OnlyCondition on` 固定开启掉落补充。

```powershell
& ./verification/performance/run-frame-bench.ps1 -SourceFixture build/runtime-drops-v4-1433-final -RunName runtime-hei-attribution-1433 -Suite hei -ColdProfile -HeiRounds 1 -Artifact dist/ceqol-1.4.33.jar
$java = Join-Path $env:USERPROFILE '.cleanroom/java/azul_zulu-25/zulu25.28.85-ca-jdk25.0.0-win_x64/bin/java.exe'
python -B verification/performance/summarize_cold.py build/runtime-hei-attribution-1433 --java $java --output build/hei-cold-1433.md
```

加 `-SplitCold` 可细分到 `RecipesGui.updateLayout` 和首帧绘制。仅在隔离副本的 HEI 4.37.2 中加入计时点。布局列可能与按键或绘制阶段重叠，等到开始绘制的时间包括其间的游戏工作和帧调度。稳定性对照可在同一条件下用 `-HeiRounds 3 -OnlyCondition on` 启动三次，并用相同的汇总脚本。

加 `-SmoothFontComparison` 可在保持额外掉落开启的情况下，交替切换副本的 SmoothFont `runMode`。每次采集开世界到首个可操作帧的时间、随后 8 秒的帧间隔，以及首次 R 和随后的首次 U。脚本退出后会还原副本内的 SmoothFont 配置和 HEI JAR。

```powershell
& ./verification/performance/run-frame-bench.ps1 -SourceFixture build/runtime-drops-v4-1434-variants -Artifact dist/ceqol-1.4.36.jar -RunName runtime-smoothfont-ab -Suite hei -SplitCold -ColdProfile -SmoothFontComparison -HeiRounds 3
python -B verification/performance/summarize_smoothfont.py build/runtime-smoothfont-ab --java $java --output build/smoothfont-ab.md
```

同时加 `-SmoothFontAllModes`，可把 `runMode=2`（仅优化）纳入对照。每轮循环移动启动顺序，三轮中每种模式各在第一、第二和第三个位置启动一次。汇总时加 `--all-modes`。

```powershell
& ./verification/performance/run-frame-bench.ps1 -SourceFixture build/runtime-drops-v4-1434-variants -Artifact dist/ceqol-1.4.37.jar -RunName runtime-smoothfont-three -Suite hei -SplitCold -ColdProfile -SmoothFontComparison -SmoothFontAllModes -HeiRounds 3
python -B verification/performance/summarize_smoothfont.py build/runtime-smoothfont-three --java $java --all-modes --output build/smoothfont-three.md
```

重复查变种掉落使用另一套计时。将源码与待测 JAR 保持同一版本，传入已经准备好的 v涛.4 掉落实例。脚本在隔离副本里单独编译带计时点的查变种类。

```powershell
& ./verification/performance/run-variant-query-bench.ps1 -SourceFixture build/runtime-drops-v4-1434-variants -Artifact dist/ceqol-1.4.34.jar -RunName runtime-drops-v4-1434-query-bench
```

等测试世界稳定后，先预热 12 次。每次打开 HEI 并绘制一帧才关闭结果页。固定绯红水晶猫和绯红、深蓝水晶猫交替两种场景各采集 32 次，按四组交错执行。输入走已注册的准星查询快捷键。每条记录保存在 `variant-query.csv`，包含准备变种页的耗时、按键处理耗时、HEI 绘制耗时以及从输入到首帧的耗时。

## 高亮扫描与配置页对照测试

先构建当前版本并确认本地有 v1.6.1 标签。下面的命令会在 build 下创建静音隔离副本，不复制存档。使用独立目录名，避免复用旧的测试配置。测试时移除副本里的 BluesClient、DebrisClient 和 Great Scrollable Tooltips，确保容器扫描由 CE QoL 执行。

    ./verification/drops/run-cleanroom.ps1 -PackRoot "../../../Rlcraft-CEAddons v涛.5" -Artifact dist/ceqol-1.6.2.jar -RunName scan-comparison -CompareScans
    python verification/performance/summarize_scans.py build/scan-comparison/stdout.log

在测试客户端创建平坦世界，先校验冠军星级、紫火、稀有生物和距离过滤。在客户端线程向已加载列表临时添加 512 个生物和 1024 个方块实体，结束后恢复原列表。测试代码仅进入单独的测试 JAR。对照从 v1.6.1 提取三个类，改名后与当前实现共用同一 JVM、世界、依赖和字体。先交替预热新旧两边，生物、刷怪笼各 8000 个扫描周期，界面各 200 次绘制，再开始记录。每轮交替先后顺序，共六轮。扫描每轮预热 250 次，记录 500 次，每次覆盖完整周期（生物 5 tick、刷怪笼 20 tick）。设置页每轮预热 50 次，记录 100 次绘制，包含 glFinish 等待。报告取各轮中位数及各轮 P95 的中位数。容器仅计当前实现的 10 tick 周期。计时后移除并重新加入一个刷怪笼，检查本轮和上轮记录。关闭后按每批 100 次调用折算三项检测合计的单 tick 开销。计时不包含游戏主循环的其他工作，不能换算为整包 FPS。
