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

## CE QoL 1.6.3 高亮、界面及世界切换测试

[本次测试结果与结论](PROFILE_1.6.3.md) · [上版测试记录](PROFILE_1.6.2.md)

在项目根目录用 PowerShell 7 运行。沿用 v涛.5 和已构建的 1.6.3。每个场景使用不同的新目录，按顺序执行，避免多个游戏同时绘制。脚本要求独立 Windows 桌面和静音设置，测试副本不复制玩家存档。排除 BluesClient、DebrisClient、Great Scrollable Tooltips，避免检测被接管。仅测试环境使用 1024×640 窗口、6 区块视距、关闭垂直同步和最高帧率档位（260，实测可超过该值）。

    foreach ($mode in 'memory','control','soak','parts','frames') {
        $run = "profile-162-163$mode-$(Get-Date -Format yyyyMMddHHmmss)"
        & ./verification/drops/run-cleanroom.ps1 -PackRoot '../../../Rlcraft-CEAddons v涛.5' -Artifact dist/ceqol-1.6.3.jar -RunName $run -ProfileHighlights $mode -CleanProfile
        python -B verification/performance/summarize_highlights.py "build/$run"
    }

- control 保留场景中的实体但关闭高亮与刷怪笼检测，作为内存对照。
- memory 在一个 JVM 内连续进入同一本地集成服务器存档 4 次，每次主世界与下界往返 2 次。每次在固定位置停留 16 秒，退出后等 7 秒再测。在独立测试进程中显式请求两次 GC，报告前后 Java 堆用量、直接缓冲区用量、旧客户端世界弱引用存活数，并验证高亮和发现记录的实际大小。每个维度有 32 只猪、32 个箱子和 1 座刷怪笼。基础堆用量包含整个整合包。弱引用不能指出是谁持有对象。
- soak 将同一存档的进出次数提高到 12 次，每次停留 30 秒。限制 40 FPS 并检查最近目标和发光名单。退出时两者均应清空。
- parts 从 v1.6.2 标签提取旧版扫描和按钮实现，只编入独立测试 JAR。测试场景为 96 个真实生物，再将 416 个模拟生物临时加入客户端列表并打乱顺序。每组有真实紫火附着，检查所有目标、颜色、紫火数量及最近 12 项顺序。每种实现预热 5000 个完整扫描周期，再交错跑 6 轮，每次测量前预热 250 个周期，记录 500 个周期。界面测试包含上版按钮作为对照，另分别省略行标题与状态、整组按钮或二者，其他绘制保持不变。每次绘制包括 glFinish 等待，预热 200 帧后交错跑 6 轮，每次预热 60 帧、采集 120 帧。两类开销可能相互影响。额外的 paired 测试仅交替绘制两版完整页面，12 轮，每组预热 150 帧、采集 300 帧。
- frames 在相同固定视角下隐藏小地图，切换九种显示组合（包括均衡、关闭避让和单独限制发光距离），目标是 96 只猪和 96 个单箱。检查 RenderLib 发光结果、方框与目标数。每组预热 4 秒、采集 8 秒，轮换正反顺序共 5 轮。新手饰品选择弹窗会使当前窗口重测。frames.csv 记录相邻渲染开始之间的间隔、渲染回调墙钟耗时及 OpenGL 时间戳差值。时间戳在后续帧异步读取，时间跨度包含 GPU 等待提交的空档，不能当作 GPU 忙碌时长。engine.csv 单独采样 Windows 对该 Java PID 最繁忙的 3D 引擎的利用率，仅统计完全落入采样窗口的秒。windows.csv 保留各轮明细。指标按各轮中位数汇总，慢帧为全部窗口合计。
- 可选的 -CleanProfile 在成功退出后仅清理该次测试生成的游戏副本，保留日志、截图、报告和测试工具。失败时保留现场。诊断后如需清理已退出的测试副本，可单独运行 verification/performance/clear-profile-copy.ps1 -RunName <该次目录名>。

## 1.6.4 分类显示与内存对照

以下命令在项目根目录按顺序运行。每次重测要换一个未使用过的目录名。长测使用上一版发行包，方便与 1.6.3 的开启组对照。两组都排除 BluesClient、DebrisClient 和 Great Scrollable Tooltips。focus 保留三个模组。

```powershell
$pack = '../../../Rlcraft-CEAddons v涛.5'
& ./verification/drops/run-cleanroom.ps1 -PackRoot $pack -Artifact dist/ceqol-1.6.3.jar -RunName profile-162-164control-a -ProfileHighlights soak-control -CleanProfile
& ./verification/drops/run-cleanroom.ps1 -PackRoot $pack -Artifact dist/ceqol-1.6.4.jar -RunName profile-162-164focus-a -ProfileHighlights focus -CleanProfile
python -B verification/performance/summarize_highlights.py build/profile-162-164control-a build/profile-162-164focus-a
& ./verification/hud/run-tools.ps1 -Artifact dist/ceqol-1.6.4.jar -Label 164c -Language zh_cn
& ./verification/hud/run-tools.ps1 -Artifact dist/ceqol-1.6.4.jar -Label 164d -Language en_us
```

- soak-control 关闭生物与容器高亮和三类刷怪笼提醒。每次退出后记录仍存活的弱引用序号。第 1、6、12 次退出后额外取类直方图，growth.csv 统计各类的实例数和浅大小。不会自动导出堆。
- focus 先测试兼容检查和分类设置，再测试镜头背后的目标、重叠标签补位、同类刷怪笼标记、Xaero 路径点去重、退出后的记录清空。使用真实的聊天命中测试，再调用标记处理函数，无需操作系统鼠标。
- run-tools.ps1 仅用于在轻量 Forge 测试环境检查界面，整包联动以 focus 为准。
