# 怪物掉落实机验证

从项目根目录运行。脚本将 v涛.4 的配置、模组、脚本和资源复制到 `build/<RunName>/game`，使用 Java 25、Cleanroom 0.5.17-alpha 和整合包自带的 HEI 4.37.2 启动。需要本机的 Java 8、Forge 开发依赖及现有的 `build/createMcpToSrg/output.tsrg`，各工具路径可通过脚本参数指定。

```powershell
.\verification\drops\run-cleanroom.ps1 `
    -PackRoot 'E:/PCL/.minecraft/versions/Rlcraft-CEAddons v涛.4' `
    -Artifact 'dist/ceqol-1.4.17.jar' `
    -RunName 'runtime-drops-v4-1417-loot-final' -PrepareOnly
$java = Join-Path $env:USERPROFILE '.cleanroom/java/azul_zulu-25/zulu25.28.85-ca-jdk25.0.0-win_x64/bin/java.exe'
python -B verification/windows/run-isolated.py $java build/runtime-drops-v4-1417-loot-final
```

测试在主菜单调用 HEI 的实际 `U`、`R` 按键处理，并给处理器提供测试物品作为悬停对象。它检查僵尸和骷髅刷怪蛋查询能隔离正确实体、普通 JER 掉落可查、同化末影龙的五条实装规则按网格分页，以及相同物品在同页占两个槽时各自显示的数量、概率和玩家击杀条件。

LootTweaker 检查用赛奈矿按 `R`、烈焰人刷怪蛋按 `U`。两个入口都须显示加载表中的 1–4 个赛奈矿，以及仅玩家击杀时独立判定的基础 0–1 个赛奈矿。后者保留抢夺说明，`U` 同时检验原有烈焰棒掉落仍然可查。1.4.16 对照中两处都只有后者。

测试从莱卡尼特的创造物品列表取得 `lycanitesmobs:maka` 和 `lycanitesmobs:makaalpha` 的刷怪蛋。两者使用相同物品和元数据，生物 NBT 不同。HEI 物品列表中各有一个条目，分别按 `U` 只打开对应生物的掉落。缺少生物 NBT 的同款蛋没有怪物掉落页。对 Maka 的 `quqimod:ice_wolf`（3 个、100%）和 `quqimod:big_fruit_device`（1 个、1%）按 `R` 也能查到原有掉落规则。测试脚本只在隔离副本中添加鲑鱼规则和 Maka Alpha 的燧石样例掉落（1 个、34%）。

默认 4×4 网格通过后，测试发出 JER 配置变更事件，验证切换至 2×2 及恢复后生成的页面。可以另指定 `-SmallGrid`，让隔离副本用 2×2 配置启动。用不同的 `-RunName` 保存基线和候选包的日志及截图。

原生掉落用玛卡、玛卡首领和巴盖斯特验证。玛卡类的皮革、生肉和熟肉通过 `U` 和 `R` 检查独立的输出格、基础数量、概率和燃烧条件，同时复核脚本掉落与 1×2 网格分页。简体中文环境还会抽查 Hwyla 和 SmoothFont 的新译文。

变种掉落检查水晶猫刷怪蛋 `U`、钻石 `R`，核对绯红和深蓝两条规则各自的数量、概率与变种标签，以及普通石英掉落。银律 Aegis 的两条独立碎片规则必须保留两个输出格。整包检查也会从 CE QoL 配置打开 HUD 编辑器，验证三个选择按钮及一像素移动。

传入 `-CheckNewFeatures` 可检查冰头盔、羊毛头盔和烈焰棒的温度提示，并在独立测试世界中验证准星查掉落。脚本用骷髅、玛卡和玛卡首领填入实际准星命中结果，触发已注册的快捷键，核对生物页、来源、数量和条件。未命中、盔甲架与功能关闭时应保持当前画面。

成功时标准输出包含 `DROPS_SMOKE_COMPLETE`，截图位于对应的 `build/<RunName>/captures`。启动日志位于同目录的 `stdout.log` 和 `stderr.log`。

传入 `-CheckTargetVariant` 可用同一个准星查询键分别查询绯红、深蓝和普通水晶猫。前两只必须把各自的 1% 钻石掉落列在通用石英之前，普通种只显示通用规则。客户端无法识别服务器同步的变种时，则回到普通刷怪蛋查询。之后再次核对用蛋按 U 和用钻石按 R 时，仍能查到两个变种的规则。成功标记为 `DROPS_SMOKE_CROSSHAIR_VARIANTS_PASS`。

传入 `-CheckRecentQueries` 还会在准星移开后从最近掉落中重新打开绯红和深蓝水晶猫的准确掉落页。测试同时检查记录去重、关闭掉落页返回列表、重复打开记录时维持顺序，以及隐藏对应 HEI 配方后显示不可用提示。成功标记为 `DROPS_SMOKE_RECENT_LOOKUPS_PASS`。

传入 `-CheckFavorites` 时使用一个新的 `-RunName`。第一次启动会收藏绯红水晶猫、深蓝水晶猫和玛卡首领，第二次启动会在没有最近记录时从收藏重新打开这三个页面，再验证取消移除与确认移除。两个阶段分别检查 `DROPS_SMOKE_FAVORITES_SAVE_PASS` 和 `DROPS_SMOKE_FAVORITES_RESTART_PASS`。第一次的日志保存在 `stdout-saved.log`，第二次在 `stdout.log`。
传入 `-CheckSharedSettings` 可从新建的静音独立副本验证辅助模组配置分享。第一次实际点击配置菜单，确认、取消并再次排定应用，检查正在运行的实例文件字节一致。第二次启动核对 FirstAid 界面位置、BluesClient 提示选项、Xaero 小地图比例和位置，以及原配置备份。成功标记为 `DROPS_SMOKE_SHARED_SETTINGS_QUEUE_PASS` 和 `DROPS_SMOKE_SHARED_SETTINGS_RESTART_PASS`。

传入 `-CheckSharedSettingsUndo` 会继续执行第三次启动。第二次启动确认应用后，改动一项 FirstAid 设置，再用原版设置界面预览、取消并排定撤销。关闭客户端后再改动小地图位置，第三次启动核对两次手动修改均保留，仍匹配应用结果的设置已还原。额外成功标记为 `DROPS_SMOKE_SHARED_SETTINGS_UNDO_QUEUE_PASS` 和 `DROPS_SMOKE_SHARED_SETTINGS_UNDO_RESTART_PASS`。

传入 `-CheckBackupOnboarding` 可额外检查功能预设、个人备份和辅助模组配置的页内说明，核对 256×184 界面和导出按钮写出的内容。成功标记为 `DROPS_SMOKE_BACKUP_ONBOARDING_PASS`。

传入 `-CheckFreeCam` 可用含 DebrisClient 与 EntityCulling 的整合包（例如 v涛.5）检查灵魂出窍。测试在静音的独立桌面创建临时世界，固定镜头、石墙和两只羊的位置，分别在普通视角、出窍、退出出窍三个阶段采集实际剔除线程的位置、实体遮挡状态与渲染事件。成功标记为 `DROPS_SMOKE_FREECAM_PASS`。
