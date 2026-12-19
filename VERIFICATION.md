# CE QoL 验证记录

## 1.6.4 分类显示、兼容检查与刷怪笼标记

- 2026-12-19，离线 test build、JER 合并、压缩包校验通过。dist/ceqol-1.6.4.jar 共 1,426,885 字节，SHA-256 为 A22E1CEAAB4A9AFCFDC18E15561C98C7C0F668217FE0AD2209B685C607CD2781。正式 v涛.5 保留 1.6.3。
- 137 个测试类共 703 项全部通过，无跳过。覆盖分类设置、标签优先级、屏幕投影、搜索、个人备份 v6 和旧版恢复与撤销。对照整合包校验 1593 个中文键，未包含实例缺少的 Minecraft-Mod-Language-Modpack.zip 和 VMTranslationPack-1.12.2.zip。
- 中英文静音隔离客户端 build/tools-ui-164c 和 build/tools-ui-164d 均通过 MOB_DISPLAY_PASS 和 SMOKE_COMPLETE。
- [整包联动与内存对照](verification/performance/PROFILE_1.6.4.md)记录了 1.6.4 的分类显示、112 个目标、兼容报告、Xaero 标记和退出清理。长测使用 1.6.3 关闭高亮，对照此前开启组，采集 72 个样本。

## 1.6.3 高亮性能与设置按钮

- 2026-12-18，离线 test build、JER 合并、JAR 完整性检查通过。成品 dist/ceqol-1.6.3.jar 共 1,410,437 字节，SHA-256 为 E5AA77A4F34121C61244BD70F6D8533D69B67C32F5839F46CF5AEF5E81C36BF8。正式 v涛.5 仍保留 1.6.2。
- 137 个测试类，700 项全部通过。覆盖等距离目标顺序、屏幕投影、标签重叠、显示预设不改检测条件、搜索、v4 个人备份与旧撤销文件、v5 完整性。校验 1549 个中文键，未包含实例缺少的 Minecraft-Mod-Language-Modpack.zip 和 VMTranslationPack-1.12.2.zip。
- 中英文静音 GUI 测试均通过 MOB_SETTINGS_PASS 和 SMOKE_COMPLETE。实测预设切换、错误输入拦截、手动微调、保存及取消。日志和截图在 build/runtime-config-1450-163a-zh 和 build/runtime-config-1450-163a-en。
- [高亮、按钮和内存实测](verification/performance/PROFILE_1.6.3.md)记录了 102,795 帧、扫描与绘制对照、进出 12 次本地世界的结果及局限。

## 1.6.2 个人备份、兼容检查和设置搜索

- 2026-12-17，`dist/ceqol-1.6.2.jar` 的 SHA-256 为 `6AC6FD3995E9AFC3F45D6A38A0102E7B8426FA58C8A4526A76B91BC2E9E1A61C`。离线 test build、JER 合并和压缩包完整性检查通过。136 个测试类共 696 项通过，无跳过。对照 v涛.5 校验了 1534 个中文键，未包含实例缺少的 Minecraft-Mod-Language-Modpack.zip 和 VMTranslationPack-1.12.2.zip。
- 中英文静音隔离客户端 `build/runtime-config-1450-162e-{zh,en}/stdout.log` 均记录 SMOKE_PERSONAL_BACKUP_PASS、SMOKE_OPTION_SOURCES_PASS、SMOKE_SETTINGS_SEARCH_PASS、SMOKE_FEATURE_REVIEW_PASS 和 SMOKE_COMPLETE。测试包含修改备份后分组恢复、运行中检查开关与范围、撤销、按来源过滤、搜索定位及小窗口翻页。取消保存的检查对比操作前后的文件内容，允许此前已保存过设置。
- 保留其他辅助模组的 v涛.5 静音副本 `build/compat-162b/stdout.log` 记录 CE_COMPAT_PASS 和 DROPS_SMOKE_COMPLETE。在这份配置下，42 项里有 18 项由其他模组提供同类功能，CE QoL 对应开关均关闭。DebrisClient 15 项，BluesClient、HE Characters 和 Great Scrollable Tooltips 各 1 项。已适配的检查项中，0 项需要留意。此结果仅反映该副本的已知功能与配置。此处使用调整刷怪笼缓冲区之前的构建，与最终包对比只有 SpawnerAlerts.class 不同。

### 1.6.2 扫描与设置页性能

在 v涛.5 静音隔离副本里暂时排除 BluesClient、DebrisClient 和 Great Scrollable Tooltips，确保 CE QoL 自己执行相关逻辑。向客户端加载列表临时增加 512 个生物和 1024 个方块实体，检测到 70 个高亮生物、256 个箱子和 64 个目标刷怪笼。生物和刷怪笼与旧版的数量一致。刷怪笼移除、重新出现和关闭检测后的清理均通过。测试方法见[性能测试说明](verification/performance/README.md)，日志在 build/scan-162d/stdout.log。

同一 JVM 交替运行 v1.6.1 的三个类与最终版，每个扫描实现预热 8000 个周期，界面预热 200 次。下表单位为微秒，取 6 轮各自中位数和 P95 的中位数。

| 测试项目 | 1.6.1 中位数 | 1.6.2 中位数 | 1.6.1 P95 | 1.6.2 P95 | 中位耗时下降轮数 |
|---|---:|---:|---:|---:|---:|
| 生物高亮，5 tick | 107.35 | 82.95 | 132.25 | 115.10 | 6/6 |
| 刷怪笼，20 tick | 8.15 | 6.70 | 11.25 | 9.50 | 6/6 |
| 探索与高亮页，绘制一次含 glFinish | 1944.95 | 1942.65 | 3138.85 | 2887.20 | 3/6 |

容器高亮保留原有实现，10 tick 周期中位数 37.60 微秒，P95 为 45.20 微秒。三项检测关闭后每 100 tick 一批折算每 tick 中位数 0.059 微秒，P95 为 0.076 微秒。设置页没有稳定提升。上述数据仅测相应方法，不代表整包帧率变化。

早期短预热中刷怪笼耗时波动大，延长预热后仅缓存枚举的版本仍比基线慢约 0.4 微秒。最终版本用两张表轮换，省去每轮复制。容器扫描和刷怪笼检测保持原有频率。

## 1.6.1 选项来源

- 2026-12-16，`dist/ceqol-1.6.1.jar` 的 SHA-256 为 `BA435691C810350DF9BC27ABDE16DCE8BA2677490000C0F91F0E1A304E0ED808`。离线构建、合并 JER 和压缩包完整性检查通过。使用 v涛.5 补水规则及 v涛.3、v涛.5 的 GraveStone，136 个测试类共 691 项通过，无跳过。首次运行的备份测试替换临时文件时遇到 AccessDeniedException，后续两轮均通过。
- 对照 v涛.5 校验了 1498 个中文键。未包含实例缺少的 Minecraft-Mod-Language-Modpack.zip 和 VMTranslationPack-1.12.2.zip。
- `build/runtime-config-1450-161b-{zh,en}/stdout.log` 均记录 SMOKE_CATEGORIES_PASS、SMOKE_OPTION_SOURCES_PASS、SMOKE_SETTINGS_SEARCH_PASS 和 SMOKE_COMPLETE。中英文在隔离桌面上静音运行，核对搜索 Champions、Scaling Health、Waystones 后进入的页面、按钮宽度和悬停说明。测试副本只装了界面测试所需依赖，截图中部分行显示缺少依赖。

## 1.6.0 分类设置与收藏

- 2026-12-16，`dist/ceqol-1.6.0.jar` 的 SHA-256 为 `F2FABE51A8BFBE0E9620C949548E79092289B3BAC901D3903E9F51E163FD0282`。Gradle 离线 test build、合并 JER 和压缩包完整性检查通过。136 个测试类的 690 项 JUnit 无失败、无跳过。对照 v涛.5 校验了 1497 个中文键，未包含实例缺少的 Minecraft-Mod-Language-Modpack.zip 和 VMTranslationPack-1.12.2.zip。
- 单测检查所有功能开关均有且只有一个分类，分类重置不改其他分类的开关，收藏的增删和新标记能跨读取保留，搜索结果路径覆盖声音、HUD、钓鱼、探索、备份和饰品重铸。
- `build/runtime-config-1450-160d-{zh,en}/stdout.log` 的 SMOKE_CATEGORIES_PASS 验证 8 类、31 个功能开关、11 个工具开关、搜索定位、收藏、取消和预览。首页测试 320×224 双列、176×200 单列翻页和 128×164 小窗退回，分类列表用 208×210 逐页检查。缩小时搜索结果仍能定位到「钓鱼摘要」。SMOKE_CATEGORY_SAVE_PASS 确认同时修改重铸目标保护和铁砧等级后可保存并改回，其他功能开关值未变。中英文均运行至 SMOKE_COMPLETE，包含键位方案、个人备份、预设和 HUD 回归。
- `build/runtime-config-1450-160e-{zh,en}/stdout.log` 再次运行至 SMOKE_COMPLETE，逐一点击「预设与备份」中的三个入口并检查目标页面。未重新执行辅助模组跨版本重启迁移测试。
- `build/verify-160-final/stdout.log` 记录 v涛.5 全套模组在独立桌面、主音量零的副本中执行 `verification/drops/run-cleanroom.ps1 -CheckHelpers` 的结果。依次点击全部分类，打开冠军怪物和自动重铸设置后正确返回。保留原辅助模组时，滚动提示显示同类功能提醒。原有三类刷怪笼检查和重铸测试通过，重铸消耗 10 点经验。RS 使用实际配方和模拟终端网络。游戏截图在 `dist/ceqol-1.6.0-preview/`。仅测试副本预先启用了上版六个新开关，正式包和开关默认值均未改。
- 本版保留既有玩法设置文件。单独写入 `ceqol-navigation.cfg` 的收藏和已读记录仅在本实例保存，未加入个人备份导出。浏览位置仅在同一次游戏中保留。重复功能提示覆盖代码能识别的接管来源，未遍历所有第三方模组。

## 1.5.3 饰品、刷怪笼和长物品提示

- 2026-12-15，`dist/ceqol-1.5.3.jar` 的 SHA-256 为 `A61312AE61F8E601E6D38781A6DD9D9BDD522A93B39C82EC4D82B85E42E2BBD7`。Gradle 离线 test build 通过，686 项 JUnit 均通过，检查了 1449 个中文键。外部汉化对照不含实例缺少的 Minecraft-Mod-Language-Modpack.zip、VMTranslationPack-1.12.2.zip。
- `build/runtime-config-1450-1503-{zh,en}/stdout.log` 记录了中英文设置页测试，覆盖 31 项开关、翻页、说明、取消和保存。随后仅将饰品重铸弹窗标题和次数改为深灰色。
- 首轮在 v涛.5 的两份独立桌面静音副本中完成，见 `build/verify-153-{solo,both}/stdout.log`。带原辅助模组时 CE QoL 让出滚轮。去掉 BluesClient、DebrisClient 和 Great Scrollable Tooltips 后，用 Forge 绘制 90 行物品说明，调用滚动处理方法确认普通滚轮不接管、潜行滚动 20 像素，切换物品时归零。未向系统发送真实鼠标输入。
- 副本内分别放置凋零、蛇发女妖、远古守卫者、猪刷怪笼。聊天栏只收到前三种的提醒，距离依次为 21、22、23 格，坐标与放置位置一致。使用丰富饰品的气球打开重铸台，读取 19 项词条（含无词条），已命中时不重铸，未命中时可按一次上限执行。
- 最终 JAR 的两次复测见 `build/verify-153-{solo,both}-final/stdout.log`，运行参数为 `-CheckHelpers`，solo 另加 `-WithoutHelpers`。两个进程均在独立桌面运行，主音量为零，均输出 DROPS_SMOKE_COMPLETE。生存模式下，目标含当前「坚硬」时保留 160 点经验。改选「全心」、上限一次，按台上标价扣 10 点，余额 150。两次随机刷新后的下次费用分别为 78 和 30 点。
- 关闭通用品质补货，仅开饰品补货。使用整合包配方 `bountifulbaubles:trinketankhcharm` 第 7 号槽（从 0 开始），向带额外标签的候选物品执行补货。测试使用 More Refined Storage 的 StackListItem 和模拟的终端网络，实际调用 fillMissing。两次都取出一件并保留 NBT，配方不变。没有在完整存储网络中点击「＋」。
- v涛.5 未安装 Crafting Tweaks。使用模拟的 ClientProvider 字节码验证仅补货方法的标签比较接入，重复转换不叠加。未进行 Crafting Tweaks 实机补货或远程服务器测试。

## 1.5.2 搜索、视觉效果、群系和额外提示

- 2026-12-15，最终 JAR 的 SHA-256 为 `C857B01D1FD6F3F70C65927A2FD7BEF4D77A8B4C67C6071C9B65AECD12ED3BE2`。678 项 JUnit 通过，含九项独立开关的保存、重启和恢复，校验 1417 个中文键。外部对照未包含实例缺少的 Minecraft-Mod-Language-Modpack.zip 和 VMTranslationPack-1.12.2.zip。
- v涛.5 独立桌面静音运行 `verification/drops/run-cleanroom.ps1 -CheckExtras`。保留 DebrisClient 和 HE Characters 的记录见 `build/verify-152-both2/stdout.log`，只移除 DebrisClient 的记录见 `build/verify-152-world/stdout.log`。两份都保留 JE Characters。两边均可搜「钻石」、zuanshi、zs，MaLiLib 可搜注释及用 | 分隔的拼音。HEI 配置中的说明搜索设为禁用时，启用 CE QoL 补充后运行时说明索引为 ENABLED。
- `build/verify-152-solo2/stdout.log` 同时排除 DebrisClient 和 HE Characters，搜索、界面和提示通过。zuanshi 匹配 554 项，HE Characters 版本为 603 项，均含钻石。补搜仅给名称添加拼音，不能覆盖其他索引和所有多音字。这次在客户端单独加药水的测试未保留状态，随后改用内置服务器施加效果。
- `build/verify-152-world/stdout.log` 临时世界复测通过。服务器施加 500 刻反胃和失明。客户端剩余 478、456 刻时分别测试开启和关闭，雾距终点 288 → 5，扭曲进度 0 → 0.14666666，隐形僵尸模型可见性 true → false。实体仍隐形，两种药水状态持续存在。
- Xaero 两处渲染调用接入见对应 `game/logs/debug.log`，实测翻译方法返回「平原」。未逐个走访 95 个群系。锋利 III 显示基础费用 3 级和互斥列表，惩罚值 7，XP Tome 的 1395 点折合 30 级。DebrisClient 开启额外提示时 CE QoL 不再追加。
- `build/runtime-config-1450-1502-extra-{zh,en}/stdout.log` 两种语言下全部 25 项开关可见，悬停说明、窄窗翻页、保存和取消通过。
- `build/runtime-config-1450-1502-book2-{zh,en}/stdout.log` 的 SMOKE_BOOK_KEY_PASS 记录了在临时客户端世界中用 LWJGL 2 按键缓冲区模拟潜行键的结果。通过 ItemStack.getTooltip 触发实际 Forge 事件，松开时无附加行，按住时含费用和铁砧惩罚，关闭功能再按仍不显示。未向前台桌面发送按键。

## 1.5.1 快捷键冲突检测和改键

- 2026-12-15，v涛.5 静音副本，独立 Windows 桌面。运行 `verification/drops/run-cleanroom.ps1 -CheckShortcutConflicts`，结果见 `build/verify-151-tab2/stdout.log` 和同目录下的 `captures`。8 个 CE QoL 快捷键里，温度分析与玩家列表、RS 终端搜索框共用 Tab。首页计 1 项，建议 Home。取消后维持 Tab，确认后仅温度分析改为 Home，撤销后三者在 options.txt 中均为 15。
- 整包验证后仅补充了 `assets/sdtemperaturehud/lang/en_us.lang` 的英文键名和分类，逐项比较两个 JAR 的解压内容确认。最终 JAR 的 SHA-256 为 `C57141A45C868BF3F5497106BF2CFE52FAB298934FC93743888B04340A12EA74`。
- 精简 Forge 客户端用最终 JAR 验证中英文界面，见 `build/runtime-config-1450-1501-final-{zh,en}/stdout.log` 的 `SHORTCUT_SCREEN_PASS`。覆盖搜索直达、空格与跳跃冲突、鼠标侧键、撤销、窄窗分页和从快捷功能定位。自动输入由测试程序调用游戏界面处理方法。
- 669 项 JUnit 通过，无跳过。校验 1394 个中文键，外部对照不包含实例中缺少的 Minecraft-Mod-Language-Modpack.zip 和 VMTranslationPack-1.12.2.zip。检测仅覆盖游戏控制列表内的绑定。

## 1.4.58 图书管理员交易与 VintageFix

- 2026-12-14，使用 v涛.5 的 Cleanroom 0.5.17-alpha、HEI 4.37.2、RLCraft Luckified 1.1.0 和 VintageFix 0.7.0。静音、独立 Windows 桌面，运行 `verification/drops/run-cleanroom.ps1 -CheckTradesAndPack`。28 项检查通过，见 `build/verify-158-trades/stdout.log` 第 8555–8562、8718 行。
- 沿用原始权重 0.10000000149011612。1.4.57 的 HEI 列表只有 12 项，1.4.58 实测 13 项，含且仅含一个图书管理员，其输出包含附魔书，制图师也在。未改变真实村民、Luckified 或交易算法，未实测玩家在不同幸运下的实际交易分布。
- VintageFix 实际扫描得到六个 assets 路径，反向筛选为空，Hwyla 和 SmoothFont 的中文均有效。图书管理员注册失败警告从 1 条减至 0 条，针对 CE QoL 补译包的枚举警告从 2 条减至 0 条。其他资源包的警告照常保留。
- 精简 Forge 客户端未安装这两个可选模组，`build/runtime-config-1450-158-zh/stdout.log` 完成 SMOKE_COMPLETE。664 项 JUnit 通过，检查 1371 个中文键。外部对照未包含未安装的 Minecraft-Mod-Language-Modpack.zip 和 VMTranslationPack-1.12.2.zip。
- 成品及两个测试副本 SHA-256 相同，均为 `249aa7aeca736cbd87dd3f1e08d44570128c2c0708f23494f210fe298a0656fc`。对比 1.4.57，仅 CEQoL.class、mcmod.info、FakeMerchant.class 和 SupplementalChinesePack.class 内容变化。

## 1.4.57 实用工具悬停说明

- Gradle 离线 test build 通过，661 项通过，无失败、错误或跳过。交付 JAR 中实用工具中英文各 216 个键，无重复。构建检查提示未找到 VMTranslationPack-1.12.2.zip，未验证该外部翻译包。
- 静音隔离桌面上的 Forge 精简客户端 `build/runtime-config-1450-157-rel-zh` 和 `build/runtime-config-1450-157-rel-en` 均完成 SMOKE_TOOLS_PASS 和 SMOKE_COMPLETE。测试逐个悬停 40 组音效、8 项稀有生物、5 个快捷功能，检查来源、换行及移开收起，并核对冠军、紫火、心跳、精灵等具体来源。最近音效用模拟记录检查已知和未知命名空间。
- 只读核对 v涛.5 的 Lycanites Mobs 2.0.8.10，宙斯盾有 say、hurt、death、attack、beg、tame 六个音效。未启动正式整合包。预设标注的是规则对应的来源，未检测模组是否全部安装。
- 交付文件与两个客户端的 JAR SHA-256 一致，均为 `9a33b38dfd8d0633e3296c70f4cb4ff514f93e6d68c15c26cd1f9843466d1fbe`。中文截图在 `dist/ceqol-1.4.57-preview`。

## 1.4.56 快捷功能

- 离线构建和 1360 条翻译检查通过，661 项 Gradle 测试与 78 项钓鱼回归通过。新增用例覆盖铁砧合并顺序、已有维修惩罚、超过 39 级、草稿隔离和重铸上限。
- 中文设置副本 `build/runtime-config-1450-156-f-zh` 完成五项搜索、切换标签、保存及上限校验。测试图中的 12 次为手动输入的测试值，默认 16 次。
- Forge 精简副本 `build/runtime-reforge-156-hit` 使用铁镐与 7 个铁锭。无目标时拒绝启动，确认和停止之间未发请求时不消耗材料。上限为 2 时两次后停止。随后只在测试进程里把普通品质权重设为 0，选择所有非普通品质，确认第一次命中仅消耗 1 个铁锭，再点不会重新洗掉目标。使用 `verification/reforge/run-stock.ps1 -CheckAutoRoll` 复测。
- 所有启动都用独立的 Windows 桌面和静音游戏副本。使用 `verification/drops/run-cleanroom.ps1 -CheckActions` 在 v涛.5 副本创建临时单人世界，按键在测试进程内模拟。没有对正式整合包执行安装、写入地图或修改设置。

- 整包初测遇到人物尚未落地和客户端还未收到重铸台的问题。将工作台预先放置，等待角色站稳且客户端加载实体后，`build/runtime-tools-156-final` 和 `build/runtime-tools-156-release` 两轮均通过。最终版本模拟按键在 (34.5, 128, 40.5) 添加路径点，Xaero 文件只有一条 (34, 128, 40)。移动视角时玩家留在原位，退出后恢复原视角和鼠标处理器。规划读取钻石镐和三本书。附魔台第三档预览效率 I、耐久 I，执行后结果一致。带 DebrisClient 的单人重铸台两次后铁锭从 7 变为 5。
- 交付包、最终整包测试及 `build/runtime-config-1450-156-rel-zh` 中文界面测试 SHA-256 均为 `73e02e86329496b3058c275a1f41d34dc08f697a334fe4df73e2cd0b35c5bb3e`。截图在 `dist/ceqol-1.4.56-preview`。附魔截图由测试程序调用悬停绘制方法，不涉及真实键盘操作。未实测多人、交易及石碑编辑界面的按钮、第三方附魔台或全部模组附魔组合。

## 1.4.55 生物方框与轮廓

- 658 项 Gradle 测试和 78 项自动钓鱼回归通过。覆盖原版开发名、生产名、RenderLib 的轮廓查询，遇到重复或不识别的调用时保留原实现。中英文设置页验证了分开勾选、切换标签、保存和取消。配置字段为 `ceqol-tools.cfg` 中的 `mobs.boxes` 与 `mobs.glow`。
- 首轮 `build/runtime-tools-155-live` 中原版轮廓查询的返回值正确，但截图中的金色书卷龙白边没有消失，3 星僵尸也没有按预期发光。v涛.5 实际使用 RenderLib 1.4.3 的 `EntityRenderer.shouldRenderOutlines`。补上该路径后，测试同时核对两个查询和实际画面。

- `build/runtime-tools-155-render` 五种模式均取得符合预期的截图，随后旧测试在客户端更新时读取尚未渲染的新标记，误报方框缺失。测试改为在渲染帧结束时记录实际绘制的目标。同一 JAR 在 `build/runtime-tools-155-final` 的静音后台世界复跑通过。仅方框、仅发光、同时开启、全部关闭、仅标签这五种模式下，五个样本共 25 次原版与 RenderLib 轮廓对照均通过。另验证了金色书卷龙的原版本地发光仍可显示。未实测多人服务器。
- 截图在 `dist/ceqol-1.4.55-preview`。交付 JAR 与最后两轮测试用 JAR 的 SHA-256 均为 `499cccf90301ac3c8b4bdf7b6930bd9b0e6bb2e4ce3b0b28d692bfcd490e7903`。

## 1.4.54 生物高亮与出现提醒

- Gradle 离线构建和翻译检查通过。655 项测试通过，无跳过。另用发布 JAR 跑自动钓鱼回归，78 项通过。新增用例覆盖名单与设置读写、星级边界、草稿隔离、按 UUID 去重、离开范围满一分钟和切换世界。
- Forge 1.12.2 中英文精简副本均通过 `MOB_SETTINGS_PASS` 和 `SMOKE_COMPLETE`。覆盖搜索「紫火」、切换标签、调整星级、编辑名单、错误 ID 拦截、保存与取消，并保留旧容器与音效设置。精简副本无 Champions，界面会提示缺少依赖。
- v涛.5、Cleanroom 0.5.17-alpha，静音隔离桌面，临时单人世界。用测试服务端生成固定样本，客户端读取实际同步数据。在 20 格内，3 星门槛下仅标出 3 星僵尸、5 星紫火僵尸、金色书卷龙和普通紫火僵尸。排除 2 星僵尸、普通着火僵尸和普通书卷龙。聊天栏只报一次，另有 3 只。改为 5 星并关闭紫火后，剩 5 星僵尸和金色书卷龙。半径改为 4 格后清空。见 `build/runtime-tools-154-live/stdout.log`。
- 复测入口为 `verification/drops/run-cleanroom.ps1 -PackRoot <整合包目录> -Artifact <发布包> -RunName <新目录名> -CheckMobHighlights`。为避免测试分辨率下地图遮住样本，脚本仅在副本内隐藏 Xaero 小地图。不涉及正式存档或多人服务器。

- 第二次整包复测 `build/runtime-tools-154-review` 同样通过。9 个预置生物 ID 均已注册，金色书卷龙单独按变种判断，白袍村民按职业判断。两轮均只出现一条合并提醒。截图见 `dist/ceqol-1.4.54-preview`，其中白色发光轮廓来自 DebrisClient。两轮测试 JAR 与交付包 SHA-256 相同，为 `dd320e610478b55774127c3a4392b45729f1de2563abd86438f0549480d9db3b`。

## 1.4.53 更多音效

- 653 项单元测试、78 项自动钓鱼回归测试全部通过。检查 1255 个中文键，仍缺少 1.4.52 提到的两个外部对照包。成品 SHA-256 为 222E79554AB2D90BCC5F8B271BC5537D6E9B338797DE3E58EFC663D4C8355DD2。
- v涛.5 静音后台副本加载到主菜单，在声音管理器逐个查到 147 个音效事件。分别只启用一个新增选项，40 组目标均命中。见 build/runtime-tools-153-live/stdout.log。独立 Forge 世界的事件总线测试验证了雷声与雨声、流水与咬钩、传送门嗡鸣与传送、村民日常和受伤声分别处理，最近列表与自定义规则仍可用。见 build/runtime-reforge-153-sound/stdout.log。未逐项试听。
- 首轮英文界面用「龙吼」检索无结果，补充双语关键词后重新构建。对比归档内容，仅 SettingsSearch 及其内部类发生变化。最终成品在中英文客户端均通过全部 40 个标签、分组搜索、保存与取消检查。见 build/runtime-config-1450-153-final-zh 和 build/runtime-config-1450-153-final-en。

## 1.4.52 容器高亮、铁砧等级和音效静音

- 构建使用 Java 8，649 项单元测试和 78 项成品钓鱼测试全部通过。检查 1192 个中文键，未找到的两个外部资源包仍同 1.4.51。成品 SHA-256 为 80E5C8FAC1685A1D0C5CB8381DBB913CADE3D0F1B9FA1E80885F95B601049FED。下列四个独立桌面副本均设主音量为零，JAR 与成品一致。
- 在未安装两款原模组的精简 Forge 单人世界里，白名单只有普通箱子。双箱只画一圈，旁边的陷阱箱不描边。向本地服务器发出开箱操作，收到箱子界面后两格一起取消高亮。用生存模式铁砧界面和设为 55 级的测试数据，核对有输出但等级不足和无输出两种情况，确认费用和取出限制未被放宽。音效经事件总线验证，指定的铁砧使用声与咬钩声被过滤，损坏声与收竿声保留。最近声音可以加入或移出草稿。见 build/runtime-reforge-152-proof，复测入口为 verification/reforge/run-stock.ps1 的 -ExpectClientTools。
- 中英文设置验证通过。搜索进入各页、取消不写盘、拒绝 999 格、三页设置保存、页面切换与原有设置测试均完成。见 build/runtime-config-1450-152-final-zh 和 build/runtime-config-1450-152-final-en。
- v涛.5 整包副本保留 BluesClient 0.0.17 和 DebrisClient 1.1.10。在主菜单检查两款原模组的开关优先级，分别关闭并重新打开开关后能交还显示权。读取三页原配置，核对 64 格、30% 不透明度、隐藏已开容器、铁砧费用及宙斯盾静音。两个原 JSON 与正式整合包文件哈希一致。见 build/runtime-tools-152-live，复测入口为 verification/drops/run-cleanroom.ps1 的 -CheckClientTools。整包启动日志有两条 CTM 纹理收集报错，1.4.44 副本已有同类记录。整包未进入存档测试。

## 1.4.51 HUD 情景显示和布局避让

- Java 8 构建和重混淆完成。644 项 JUnit、78 项成品钓鱼测试全部通过。检查了 1152 个中文键。外部对照缺少 Minecraft-Mod-Language-Modpack.zip 和 VMTranslationPack-1.12.2.zip。合并 JER 的成品与以下三个客户端的 JAR 一致，SHA-256 为 716A0E275EB0BA30A05B5880CECB9410A45AD5970CBE5FC598BF410699D5C197。
- 独立桌面、主音量为零。中英文精简 Forge 客户端均完成开关搜索、定位、重叠面板选择、参考区开关、避让、打开说明再返回、撤销和重做。确认避让只移动选中的面板，未保存时不写配置。单元测试另覆盖刚好能放下的空隙、空间不足和预警边界。见 build/runtime-config-1450-151-final-zh 和 build/runtime-config-1450-151-final-en。
- 测试世界使用 Xaero 小地图 26.6.0、XaeroLib 1.7.3，复制了 v涛.5 的 config/xaero 和 config/xaerohud.txt。界面宽 512，高 320。地图主体参考区左上角为 (166, 2)，宽高均为 274，右侧间距 72。加入两行计分板后识别到三个参考区，避让将简栏移到 (145, 245)。移除计分板后 10 个更新周期内对应参考区消失。
- 同一世界开启两项情景显示。检查正常体温隐藏、分析缺失时极寒预警可见，以及空手隐藏钓鱼栏、重新拿竿恢复提示。见 build/runtime-reforge-151-live/stdout.log。使用精简测试环境，未运行完整 v涛.5。参考区估算小地图主体范围，不包含地图外的坐标和群系文字。

## 1.4.50 低耐久提示和设置界面

- Java 8 构建及重混淆完成，637 项 JUnit 通过，无跳过。检查 1133 个中文键。整合包未找到 Minecraft-Mod-Language-Modpack.zip 和 VMTranslationPack-1.12.2.zip，外部对照未包含这两个包。合并 JER 的成品 SHA-256 为 D8EEAEA287E3144FE6C7F083344E6E9139846FDB906EFCE453C1F7AD4C670146。
- 1.4.49 未通过新增的换竿、修竿与收竿提示测试。1.4.50 成品处理器通过 77 项测试。额外在独立单人世界触发耐久保护，换新鱼竿一个玩家更新后状态为 off，未自动重启。侧键和连续重铸保护仍通过。见 build/fish150-50.log 和 build/runtime-reforge-150-fish/stdout.log。
- 在独立桌面静音运行精简 Forge 客户端，中英文均完成配置流程。检查首页双栏、窄屏、重铸直达、搜狗搜索、高亮定位、开关分页、保存确认、钓鱼位置加减、预设、备份与撤销。英语环境下汉化开关显示仅限中文，仍校验保存后等待重启。未加载 Cleanroom，不验证输入法实际选字。测试日志及截图位于 build/runtime-config-1450-final-zh 和 build/runtime-config-1450-verified-en。三次测试的 JAR 与 dist 成品一致。

## 1.4.49 手动用竿、鼠标侧键和重铸保护

- Java 8 离线构建和重混淆成功。637 项 JUnit 全部通过，无跳过。使用 v涛.5 消耗品规则及 v涛.3、v涛.5 的 GraveStone 校验。检查 1129 个中文键，未参与外部对照的缺失资源包与 1.4.48 相同。合并 JER 后的 SHA-256 为 135A0463D464AF9B23B4DD74443ED3736A2B83EEC1E79F5A4258D044334097F9。
- 成品处理器配模拟事件测试。按手动接管后取消后续重抛的要求更新原有断言，增加 4 项测试。1.4.48 在 75 项中失败 5 项，1.4.49 全部通过。覆盖收竿前手动操作、迟到咬钩声、重抛前手动抛竿、已确认收竿计数、键鼠切换。见 build/fish149-48.log 和 build/fish149-49.log。
- 在独立桌面静音启动精简 Forge 客户端，加载 QualityTools 1.0.7 和 v涛.3.3 重铸配置。1.4.48 开启保护后同帧连点两次，材料由 7 减至 5。1.4.49 仅减至 6。开启和关闭命中提示分别测试，确认重铸后再次连点、材料被替换、取消和重新确认均通过。见 build/runtime-reforge-149-red、149-green、149-no-notice 各自的 stdout.log。
- 游戏内临时绑定鼠标第 4 键，用 KeyBinding.onTick 和 Forge 事件总线模拟两次侧键输入，中间插入键盘事件。确认按下立即处理，随后成功关闭并显示摘要。未使用物理鼠标，也未改动正式整合包。

## 1.4.48 温度绘制与首次掉落查询

- Java 8 构建、重混淆及 635 项 JUnit 通过，检查 1128 个内置中文键。已选资源包中的 Minecraft-Mod-Language-Modpack.zip 和 VMTranslationPack-1.12.2.zip 缺失，未参与外部对照。成品 SHA-256 为 911813FFE7A82F6CF76DF5FDF814DF3E32927183B22146432951B39307E3A321。
- 静音独立桌面，v涛.5 全屏单人存档，同一计时方法对比 1.4.47。展开分析并轮换物品时，模组客户端回调均值由 0.631 降至 0.214 毫秒/帧。恢复分析后复测由 0.562 降至 0.192 毫秒/帧。背包中由 0.510 降至 0.012 毫秒/帧。日常生存均为 0.149 毫秒/帧。单轮场景数据不能直接推算 FPS 增幅。验证了聊天、背包、选项、隐藏与重开标题和装备行，末次检查 glError=0。
- HEI 4.37.2 在两个版本各重启两次，每次均有 219 个生物掉落页。骨头 R 布局用时从 24.61、34.40 降至 20.27、17.72 毫秒。按键到首帧从 235.91、347.35 变为 291.49、217.21 毫秒。随后骷髅蛋 U 从 13.81、21.98 变为 29.82、16.65 毫秒。初始化会提前做一页布局，首次查询总耗时没有稳定改善。记录见 build/perf148.md、build/perf14{7,8}-cold-v5/measurements 和 build/runtime-fps-v5-148。

## 1.4.44 钓鱼提示与灵魂出窍兼容

- Java 8 构建及重混淆通过。630 项 JUnit 全部通过，核对 1117 条内置中文键。钓鱼专项回归 71 项全过，覆盖首次抛竿、有效咬钩、再次抛竿、提示消失、换竿和耐久保护。
- 中文 Forge 客户端通过配置、HUD 撤销和现有功能回归。游戏验证在静音的独立 Windows 桌面运行。日志见 `build/runtime-config-1444-fishing-freecam-zh/stdout.log`。
- v涛.5（DebrisClient 1.1.10、EntityCulling 6.5.0）使用整包的 CPU 剔除配置和相同隔墙站位对照。1.4.43 出窍后采到 18 帧角色位置和 8 帧出窍位置，应当可见的羊实际绘制了 15 帧。1.4.44 出窍后采到的 42 帧均从出窍镜头判断遮挡，可见的羊绘制了 42 帧，墙后的羊绘制了 0 帧。退出后 132 帧均从角色位置判断遮挡。对照日志见 `build/runtime-freecam-1444-final-{baseline,patch}/stdout.log`。
- 1.4.44 单独复测通过。出窍时 100 帧均使用出窍镜头，无遮挡实体每帧渲染，墙后实体均被剔除。退出后 186 帧均使用角色视角。日志见 `build/runtime-freecam-1444-confirmed/stdout.log`。
- 成品 SHA-256 为 `24493FA82E170BF3A7F62FEC94095056FB501D00419E38B3B518A1CB14886322`，与钓鱼回归、中文客户端和 v涛.5 所用 JAR 一致。

## 1.4.43 设置界面操作引导

- Java 8 构建和重混淆通过。628 项 JUnit 全部通过，核对 1114 条内置中文键。温度说明测试验证了分析按键、按住或切换模式和页名的格式参数。
- 英文和中文 Forge 客户端验证配置首页、温度与地图、补水、自动钓鱼、键位图和键位方案的说明入口及返回。子页说明在 148×90 下可翻页。中文客户端另通过 208×210 功能开关翻页、320×210 温度滑条和固定底栏，以及预设、个人备份、键位冲突、补水和钓鱼保存、HUD 草稿撤销与重做回归。游戏测试在静音的独立 Windows 桌面运行。
- 运行日志与截图见 `build/runtime-config-1443-settings-final-{zh,en}/`。
- v涛.4 的同一 JAR 通过备份说明导航、共享 JSON 导出、应用预览和取消。重启后 FirstAid、BluesClient 和 Xaero 读到了预期设置，FirstAid 的玩法选项保留。日志见 `build/runtime-settings-final-v4-1443/{stdout-saved,stdout}.log`。
- 成品 SHA-256 为 `DC43976F9052E3D86DC56B15BF4A2DE34CDDD8012F88E0A4ECF3730CF8630282`。

## 1.4.42 预设和备份操作说明

- Java 8 完整构建、重混淆和 628 项 JUnit 通过，核对 1034 条内置中文键。成品改动集中在配置界面、查找入口、英中说明和版本信息。
- 静音的独立 Windows 桌面完成中文 Forge 客户端回归。实际操作预设保存、预览应用、导入导出和撤销，也验证个人备份的导出、按项恢复和撤销。截图见 `build/runtime-config-1442-backup-guide-zh/captures/`。
- 英文 Forge 客户端通过个人备份和辅助模组说明的导航、个人备份实际恢复以及设置搜索检查。后续整套测试的汉化开关用例预期中文环境，在英文模式下返回 `CHINESE_ONLY`。日志见 `build/runtime-config-1442-backup-guide-final-en/stdout.log`。
- v涛.4 通过三个页面的导航和说明，检查 256×184 下辅助模组备份的导出、说明、列表与返回位置。用界面导出 JSON，确认包含 FirstAid、BluesClient 和 Xaero 设置。随后验证预览、取消、重启应用和重启撤销，保留了后来手动改过的设置。日志见 `build/runtime-backup-ui-v4-1442-verified/{stdout-saved,stdout-applied,stdout}.log`。
- 成品 SHA-256 为 `FCB2684D744D9EB2E77ED991F65ED60EF506A049193682C266694D6954FBA4C4`。

## 1.4.41 Xaero 雷达与重铸方案重构

- Java 8 完整构建、重混淆和 628 项 JUnit 通过，核对 997 条内置中文键。对照 1.4.40 JAR，内容变化集中在两处代码、关联类和版本信息。
- 用 v2.7.涛、v涛.3.3 和 v涛.4 的实际 Xaero 雷达配置比较两个版本的备份、合并和撤销结果。另比较保留 BOM／CRLF、自定义雷达分类、确认后修改和重复键拒绝。输出文件、改动条目与跳过数逐项一致。对照记录见 `build/refactor-1441-baseline/radar-v1.4.{40,41}.txt`。
- 静音的独立 Windows 桌面通过中文 Forge／JEI 实测。新建方案、重命名、归档、恢复、切换和旧方案回退正常。验证多目标概率、搜索、更换品质池、小窗口与真实重铸。用 1.4.40 写出的方案文件再启动，核对自动恢复勾选和当前概率。日志见 `build/runtime-reforge-1441-{targets-verified-zh,targets-from-1440-zh}/stdout.log`。
- v涛.4 在静音的独立 Windows 桌面通过备份应用、撤销预览和取消测试。首次撤销启动已写入设置，客户端校验前中断。再用同一副本启动并完成核对，FirstAid、BluesClient 和 Xaero 恢复了预期设置，后续手改项保留，待应用记录清除。日志见 `build/runtime-shared-undo-v4-1441-verified/{stdout-saved,stdout-applied,stdout-interrupted,stdout}.log`。
- 成品 SHA-256 为 `A4D5AA7E97ED3F12EA64D292B37EA0A342FDD203CA22AE4125EBDF5B44532C69`，与实机使用的 JAR 一致。

## 1.4.40 辅助模组配置撤销

- Java 8 完整构建、重混淆和 628 项 JUnit 通过，核对 997 条内置中文键。服务测试覆盖排定后取消、排除预览之外的改动、确认后继续编辑、1.4.39 记录兼容以及中断后继续恢复。
- 共享配置测试覆盖 Forge、JSON、Xaero 的标量、信息行和雷达类别。JSON、Xaero 的小数到整数迁移可以还原为旧值，普通导入沿用原有兼容检查。雷达以同级分类名查找并保留后续编辑。
- v涛.4 成品在静音的独立 Windows 桌面通过三次启动。第一次排定应用，第二次核对应用结果并验证撤销预览、取消及确认，第三次确认 FirstAid 横向偏移、BluesClient 选项和 Xaero 小地图比例恢复。后改的 FirstAid 纵向偏移和确认后改的 Xaero 小地图位置均保留。原应用记录保留，待应用记录清除。日志见 `build/runtime-shared-undo-v4-1440-verified/{stdout-saved,stdout-applied,stdout}.log`。
- 用 1.4.39 整包实测留下的记录查看撤销预览，识别到四项可还原设置。中文 Forge 客户端用同一成品通过既有配置与 HUD 回归，日志见 `build/runtime-config-1440-shared-undo-verified-zh/stdout.log`。成品 SHA-256 为 `E9DF4C3505F07472B12E6E93BB28717A7AC1A127212B5FB6E19308E895551508`。

## 1.4.39 辅助模组统一配置

- Java 8 完整构建、重混淆和 615 项 JUnit 通过，核对 990 条内置中文键。服务测试覆盖共享目录、确认后延迟应用、取消、新版字段保留、过期预览、多进程锁和中断时按原 Xaero 配置档恢复。
- 用 v涛.4 的实际设置导出七个模组共 13 份配置，并在 v涛.3.3 找到全部对应目标。核对了 v涛.4 的 13 份源文件 SHA-256。Forge 与 JSON 配置在 v涛.3、v涛.3.3、v涛.4 做过只读验证，Xaero 另验证 v2.7.涛。
- 1.4.39 成品在 v涛.4 两次静音独立启动。第一轮从 CE QoL 配置打开共享备份，排定、取消并再次确认，运行中的配置文件字节一致。第二轮实测 FirstAid 的界面偏移、BluesClient 的提示选项和 Xaero 的小地图比例都由模组读取，并核对了小地图位置、FirstAid 玩法配置、原始文件备份和待应用记录。日志见 `build/runtime-shared-settings-v4-1439-final/{stdout-saved,stdout}.log`。
- 中文 Forge 客户端用同一成品通过既有配置和 HUD 回归。日志见 `build/runtime-config-1439-shared-final-zh/stdout.log`。成品 SHA-256 为 `AD4386FAA88434F36010AE721572E04F9974BEAF09EC07D0BD6EE3ABF62D0CC8`。

## 1.4.38 HUD 草稿历史、钓鱼收竿上限与个人备份

- Java 8 完整构建、重混淆和 583 项 JUnit 通过，核对 967 条内置中文键。使用重混淆成品直接跑 67 项自动钓鱼行为回归，确认达到上限后没有发送下一次重抛，低耐久保护优先。日志见 `build/autofish-1.4.38.log`。
- 中文 Forge／JEI 实测 HUD 快捷键、完整拖拽、缩放、小窗口恢复、重置和方向键。无效操作保留重做历史，草稿撤销期间配置文件内容一致。同次验证钓鱼上限可编辑、保存及显示确认收竿进度。
- 中文 Forge／JEI 实测个人备份可单独恢复收藏和命名键位方案。验证了同名冲突与缺失条目提示，撤销时保留之后修改的内容。旧版备份和撤销记录、部分失败回滚与容量边界经 Java 8 回归通过。上述客户端日志见 `build/runtime-config-1438-portable-hud-fishing-zh/stdout.log`。
- v涛.4 HEI 成品通过两次独立启动，验证收藏保存、重启后按准确物种与变种打开、取消和确认移除。日志见 `build/runtime-favorites-v4-1438/{stdout-saved,stdout}.log`。
- 游戏测试均在静音的独立 Windows 桌面运行。功能测试 JAR 与成品相同，SHA-256 为 `D76776356730F041D210649BF62BE49505F46227CFA8B5EC1D2F78907159AF79`。

### SmoothFont 三种模式

- 固定 v涛.4 隔离环境、CE QoL 1.4.37 成品和 219 个 HEI 生物掉落页。测三轮冷启动，每轮轮换启用、禁用和仅优化的启动顺序，每种模式各测三次。使用固定种子的平坦单人世界，在静音的独立桌面运行。
- 启用／禁用／仅优化时，进场 8 秒的 P95 中位数为 39.38／24.05／24.53 毫秒，超过 33.3 毫秒的帧数中位数为 30／10／12。仅优化相对启用的同轮 P95 差值中位数为 −13.82 毫秒，相对禁用为 +0.48 毫秒。
- 三组首次 R 到首帧的中位数为 204.12／279.45／315.05 毫秒。仅优化的三次首查都慢于同轮启用组，相对禁用组的差值方向不一致。禁用与仅优化三次均在首查采样到原版 Unicode 字形纹理加载，启用组三次采样到 SmoothFont 字形纹理上传。
- 测试副本的 SmoothFont 配置文件与 HEI JAR 在结束后按原 SHA-256 还原。逐轮数据见 `build/smoothfont-three-1.4.38.md`，原始 CSV 和 JFR 见 `build/runtime-smoothfont-three-1438/`。

## 1.4.37 重铸方案、掉落收藏与换装温度

- Java 8 完整构建、重混淆和 574 项 JUnit 通过，核对了 947 条内置中文键。
- 中文 Forge／JEI 验证全量方案备份、归档状态、同名冲突预览、取消和撤销。回归覆盖旧版备份与撤销记录、保留后来切换的方案，以及合并 256 套以上方案后的撤销记录可读性。游戏日志见 `build/runtime-config-1437-target-library-zh/stdout.log`。
- 中文 Forge／JEI 验证方案重命名、归档、归档当前项后切换到可用方案、恢复和重开。另一次实机验证了真实重铸、命中提醒和确认后只扣除一个材料。日志见 `build/runtime-reforge-1437-management-zh/stdout.log` 和 `build/runtime-reforge-1437-management-guard-zh/stdout.log`。
- v涛.4 HEI 客户端保存了绯红水晶猫、深蓝水晶猫和玛卡首领。重启后从空的最近列表切到收藏，三个条目均打开正确的掉落页，并验证了取消和确认移除。首次启动同时用 SimpleDifficulty 实际计算核对换装差值，包含基础 −4、同款头盔内衬 +2、内衬与附魔合计 +6。日志见 `build/runtime-favorites-v4-1437/{stdout-saved,stdout}.log`。
- 游戏测试均在静音的独立 Windows 桌面运行。功能测试 JAR 与成品相同，SHA-256 为 `8BA34A6B68047E34EA9578D33D0DFD21640213840F4E9DFF43EC435CF3E331D5`。

### SmoothFont 对照

- 固定 v涛.4 隔离环境和 CE QoL 1.4.36 成品，保持 219 个 HEI 生物掉落页。交替切换 SmoothFont `runMode=0` 和 `runMode=1`，共三对独立冷启动。每次按同一种子新建平坦世界，在静音的独立桌面运行。
- 启用／禁用时，进场 8 秒的 P95 中位数为 38.67／23.36 毫秒，超过 33.3 毫秒的帧数中位数为 43／11。三对都观察到启用时进场慢帧更多。打开世界到首个可操作帧的同轮差值方向不一致。
- 启用／禁用时，首次 R 到首帧的中位数为 198.57／314.27 毫秒，结果页首绘为 78.88／192.93 毫秒。三对中启用时首绘均更快，同轮差值的中位数为 −115.21 毫秒。在三次禁用组的首查中均采样到原版 Unicode 字形纹理加载，三次启用组均采样到 SmoothFont 的字形纹理上传。
- 测试副本的 SmoothFont 配置文件与 HEI JAR 在结束后按原 SHA-256 还原。逐轮数据与进场样本见 `build/smoothfont-ab-1.4.37.md` 和 `build/runtime-smoothfont-ab-1437-final/`。

## 1.4.36 备份撤销、重铸方案和最近掉落

- Java 8 完整构建、重混淆和 564 项 JUnit 通过，核对了 921 条内置中文键。
- 中文 Forge／JEI 客户端验证个人备份的分组导入、撤销预览、取消和确认。恢复后再改过的值保留，仍与恢复结果相同的键位成功撤回。回归测试另核对了从磁盘重读撤销记录和切换重铸方案后的撤销。日志见 `build/runtime-config-1436-personal-undo-zh/stdout.log`。
- Forge／JEI 中文客户端存下两套铁镐目标，切换时验证预览勾选、概率、命中标记和保护使用当前方案。弓的目标独立。重新启动后核对了当前方案和概率。英文客户端完成一次实际重铸，命中提示与游戏结果一致，确认目标保护后才扣除材料。日志见 `build/runtime-reforge-1436-final-named-zh/{named-feature,stdout}.log`、`build/runtime-reforge-1436-final-guard-en/stdout.log`。
- v涛.4 HEI 客户端在移开准星后，从记录打开了绯红、深蓝和普通水晶猫以及玛卡首领。核对了重复查询去重并移至最上、从掉落页返回记录、隐藏掉落时提示以及恢复显示后可重开，原 HEI 的 R／U 查询通过回归。日志见 `build/runtime-drops-v4-1436-recent/stdout.log`。
- 游戏测试均在静音的独立 Windows 桌面运行。成品与实测 JAR 的 SHA-256 为 `49B22CC189AFF8CEC34ED949DDA06988C6E9AA7055E80644A2EDD3446AE98DB3`。

### HEI 冷查询与重铸预览布局

- v涛.4 隔离世界独立启动三次，使用 1.4.35 和仅在隔离副本内加计时点的 HEI 4.37.2。首次 R 到首帧为 144.30～220.44 毫秒，中位数 186.27 毫秒。中位数分段为 HEI 处理按键 43.50 毫秒、选择生物掉落类别 2.71 毫秒、从选择结束到开始绘制 47.85 毫秒、结果页首绘 91.06 毫秒。布局在调用方内部累计计时，三轮分别为 24.94、29.29 和 22.31 毫秒，各调用两次。
- 客户端线程反复采样到类加载与字节码转换、SmoothFont 的字形纹理上传及 HEI 类别标签物品渲染。对 CE QoL 掉落适配添加缓存缺少耗时依据。首绘相关模组使用现有实现，计时点保留在验证脚本中。汇总见 `build/hei-split-1.4.36.md`，CSV 和 JFR 见 `build/runtime-hei-split-1435/`。
- 用 1.4.36 成品再启动一次，首次 R 到首帧为 159.79 毫秒，其中首绘 76.10 毫秒。单次结果落在 1.4.35 的三次观测范围内。脚本退出后核对了隔离实例的 HEI 已还原到原始 SHA-256。汇总见 `build/hei-split-1.4.36-final.md`。
- Forge／JEI 客户端使用同一把铁镐，分别在 1.4.35 和 1.4.36 上各记录 181 帧。稳定显示、滚动、搜索时，布局 P95 在 1.4.35 为 5.7、4.7、4.8 微秒，在 1.4.36 为 7.8、5.6、5.4 微秒。新版布局耗时占预览绘制的逐帧比例中位数为 3.1%～3.7%，因此继续实时计算。原始数据见 `build/runtime-reforge-1436-layout-baseline/preview-layout.csv` 和 `build/runtime-reforge-1436-layout-final/preview-layout.csv`。

## 1.4.35 键位预览与重复变种查询

- Java 8 完整构建、重混淆和 556 项 JUnit 通过。用旧版配对算法对照 96 个预览场景，覆盖组合键、单独绑定修饰键、非对称冲突上下文、重复标识、缺失项和原有冲突。未改动方案跳过配对遍历，单项改动只遍历与该项相关的配对。
- 中文 Forge／JEI 静音独立客户端通过键位方案导入、冲突处理、应用、撤销，以及设置页和 HUD 回归。日志见 `build/runtime-config-1435-key-preview-zh/stdout.log`。
- 静音独立 v涛.4 用 244 个实际键位同 JVM 比较已发布的 1.4.34 与成品。每种场景预热 300 对，交替计时 600 对完整预览。改 0、1、8 项时，P50 分别从 90.2、113.7、136.5 微秒降为 24.8、13.7、19.6 微秒。冲突条目与顺序逐项一致，预览前后实际键位和 `options.txt` 一致。日志见 `build/runtime-key-profile-oracle-v4-1435/stdout.log`。
- 在静音独立 v涛.4 中，测量了 12 次预热后的 64 次真实快捷键查询。同查绯红水晶猫时，物种页读取、规则筛选和分页的 P50／P95 为 0.102／0.143 毫秒，到 HEI 首帧为 7.381／9.760 毫秒。绯红与深蓝交替时，两项分别为 0.106／0.189 毫秒和 7.241／8.075 毫秒。准备阶段占首帧耗时的逐次比值中位数均约 1.5%，因此保留实时组页。CSV 见 `build/runtime-drops-v4-1434-query-bench/variant-query.csv`。
- 与 1.4.34 的合并 JAR 逐项比对，差异仅包含键位预览类和版本信息，掉落路径与计时基线一致。成品 SHA-256 为 `E988D2F1DC9E4ABB7340D5469EDD851BCC6A390962FF32B93A38304F5A8174F3`。

### 1.4.35 卡顿复测

- 用成品在静音独立 v涛.4 客户端新建固定站位的平坦单人世界。1024×640，视距 14，垂直同步关闭。等待进场稳定后，每窗预热 5 秒、采样 10 秒。温度分析和手持补水各做三对开关，HEI 掉落补充开与关各独立启动一次，共有 14 个稳态窗口、23,599 帧。
- 温度分析关闭／开启的窗口 P95 中位数均约 13.71 毫秒。手持补水为 13.02／13.08 毫秒，三轮开启减关闭分别为 +0.14、+0.06、+0.20 毫秒。HEI 稳态 P95 为 16.11／13.55 毫秒。三个开启组的全部 11,874 帧均在 33.3 毫秒以内。三次打开温度分析到首帧的中位数为 5.75 毫秒，最长 43.23 毫秒。
- HEI 第一次按 R 到首帧，补充关闭／开启时分别为 182.19／219.50 毫秒。开启时按键处理和选类别完成后仍有 176.63 毫秒到首帧。首次 U 在 R 之后，为 27.35／25.33 毫秒。开启掉落补充时，稳定段的重复 R 和 U 各 5 次，均在 10 毫秒以内。冷查询两种各采样一次，估计额外掉落的影响需要更多独立冷启动样本。
- 三次运行均确认音量为零、启动桌面独立，所用 JAR 的 SHA-256 与成品一致。报告见 `build/stutter-1.4.35.md`，原始帧和操作记录见 `build/runtime-stutter-1435-hud/measurements/`、`build/runtime-stutter-1435-hei/measurements/`。

## 1.4.34 重铸保护、个人备份、变种掉落和首次查询

- Java 8 构建与重混淆通过，554 项 JUnit 全部通过，核对了 894 条内置中文键。
- 在中文 Forge／JEI 客户端通过个人设置导出、分组选择、预览、取消和选择性恢复。重启后核对键位、功能开关、设置历史和 HUD。日志见 `build/runtime-config-1434-personal-backup-zh/{full-stdout,stdout}.log`。
- 中文 Forge／JEI 实测确认已保存的目标品质持续显示。反复点击重铸按钮、按 Esc、点取消和材料变化均未触发重铸。点击「继续重铸」后走一次原重铸动作并扣除一个材料。日志见 `build/runtime-reforge-1434-protection-final-zh/stdout.log`。
- v涛.4 最终 JAR 通过 29 项掉落与兼容检查。绯红、深蓝水晶猫的准星查询各自优先显示本变种的 1% 钻石规则，也能查通用石英。普通种和未知变种分别验证了筛选与回退，刷怪蛋 U 和掉落物 R 仍能查完整规则。字体的两种宽度计算均保留了客户端 Unicode 设置。日志见 `build/runtime-drops-v4-1434-variants/stdout.log`。
- v涛.4 稳定入场后分别重启测量 1.4.33：关闭及开启掉落补充时，首次 R 到首帧分别为 540.12 和 525.02 毫秒，其中 HEI 按键处理分别为 61.46 和 53.04 毫秒。两组 JFR 均捕获了结果页绘制中初始化 JER 两套字形资源的调用栈。
- 保持其余类及 219 个掉落页相同，只替换 JER 字体实现。开启掉落补充时，首次 R 到首帧为 354.97 毫秒，首次 U 为 52.94 毫秒。改动前的首次 U 为 72.16 毫秒。字体初始化调用栈在对照采样中消失。数据为一次单变量对照。原始 CSV 和采样见 `build/runtime-hei-attribution-1433/`、`build/runtime-hei-font-ablation/`。
- 隔离实机运行时主音量为零。成品的字体类指令与单变量对照相同。成品 SHA-256 为 `D57BCB474C80442087C50E7A213E02C633441D68EB71074A8E3ADD88227F61D6`。

## 1.4.33 键位冲突、重铸提醒、换装温度和掉落反馈

- Java 8 构建与重混淆通过，546 项 JUnit 全部通过，核对了 858 条内置中文键。
- 中文 Forge／JEI 客户端实测在键位预览中保留原键、取消录入、另选键和重新检查冲突。确认前游戏按键未改动，确认后单次撤销可还原整批改键，保存的方案原文保留。重启后核对键位、方案及功能开关。日志见 `build/runtime-config-1433-controls-verified-zh/{full-stdout,stdout}.log`。
- Forge／JEI 和 v涛.4 Cleanroom／HEI 均验证了实际重铸扣除一个铁锭，提示与游戏确认的品质一致。v涛.4 同时核对了 Luckified 装备幸运记录从 12.75 更新到 27.5。日志见 `build/runtime-reforge-1433-target-final-zh/stdout.log`、`build/runtime-reforge-1433-v4-target/stdout.log`。
- v涛.4 核对羊毛头盔换冰头盔的基础温度差值为 −4。准星落空和生物没有掉落页会出现不同的动作栏文本，骷髅、玛卡和玛卡首领仍能打开正确页面。日志见 `build/runtime-drops-v4-1433-final/stdout.log`。
- 实机验证在静音的独立桌面完成。成品 `dist/ceqol-1.4.33.jar` 与实测 JAR 一致，SHA-256 为 `D8CD14794ECCDBD37A07E8E5123344E843EAD5201F542D02004C7BE2AF0AC655`。

## 1.4.32 键位方案

- Java 8 完整构建通过，541 项 JUnit 全部通过。用例覆盖方案文件、换键冲突判断、保存失败时恢复键位、撤销失败后重试。
- 在静音的独立 Forge／JEI 中文客户端保存、导出、导入和切换键位方案。核对了新增冲突、找不到的功能、组合键、取消时文件无改动、批量撤销和小窗口分页。重启后核对了当前键位和方案文件。日志见 `build/runtime-config-1432-key-profiles-zh/{full-stdout,stdout}.log`。
- v涛.4 的静音独立 Cleanroom／HEI 副本通过同一套键位操作检查。导入样例预览列出了 2 项改动、4 组新增冲突和 1 项缺失功能。日志见 `build/runtime-key-profiles-v4-1432/stdout.log`。
- 成品 `dist/ceqol-1.4.32.jar` 与验证时所用 JAR 一致，SHA-256 为 `4E2915DEA9E769A7CF95D1DDAB9CF3FF07909BFE4A48C1894FFDCE5EF256E8F3`。

## 1.4.31 物品温度、准星掉落和重铸目标

- Java 8 完整构建通过，529 项 JUnit 全部通过。简中译文校验通过。成品与各客户端本次所用 JAR 一致，SHA-256 为 `230A4B7C2615A3E9E4F26D977950AD9EF9E565755405B410A331EC754BFA46F2`。
- v涛.4 的隔离 HEI 副本通过 28 项检查。用实际游戏实体和注册的按键触发准星查询，覆盖骷髅、玛卡和玛卡首领。核对冰头盔 −2、羊毛头盔 +2 和手持烈焰棒 +2 的提示生成，以及未按 Shift 的物品提示。日志见 `build/runtime-drops-v4-1431-new-features/stdout.log`。
- Forge／JEI 客户端重启后从旧文件载入工具目标，并验证弓的品质池隔离和 256×184 的界面。v涛.4 的 Luckified 实测装备记录幸运从 12.75 更新到 27.5，重开重铸台载入常用目标时按当前概率计算。日志见 `build/runtime-reforge-1431-saved-zh/stdout.log`、`build/runtime-reforge-1431-v4-saved/stdout.log`。
- 中文配置界面验证了两个新增开关、分页、搜索直达和重启保留。所有实机验证在静音独立桌面运行。日志见 `build/runtime-config-1431-additions-zh/`。

## 1.4.30 整包帧耗时对照

- 在静音的 v涛.4 独立桌面采集了 30 个窗口，共 154,253 帧和 1,225 次操作。三项各做 5 轮开关对照，每组预热 15 秒后采集 30 秒，轮流交换开启组和关闭组的先后。分辨率 1024×640，视距 14，垂直同步关闭。
- 按同轮开启减关闭的差值取中位数，温度分析、手持补水和 HEI 浏览的 P95 分别增加 0.19、0.10 和 0.06 毫秒。三项的慢帧数差值中位数均为 0。温度分析打开到首帧五次为 3.47～65.72 毫秒，其中四次低于 5.2 毫秒。
- HEI 每组重启，实际注册页数从 61 到 219。开启掉落补充后，进程内首次 `R` 有 4/5 轮更慢，差值中位数为 75.3 毫秒。首次 `U` 有 5/5 轮更慢，差值中位数为 27.5 毫秒。`U` 在首次 `R` 后执行。重复查询的 P95 均在 17 毫秒以内。
- 测试使用同一种子、同一站位的平坦生存世界。准备阶段压掉测试角色的延迟开局饰品弹窗。后台 HEI 悬停用固定坐标调用原有绘制函数。汇总见 `build/framebench-1.4.30.md`，原始数据和日志见 `build/runtime-framebench-1430-hud-final/`、`build/runtime-framebench-1430-hei/`。

## 1.4.30 简体中文文案

- Java 8 完整构建通过，522 项 JUnit 全部通过。对照 1.4.29 核对了 119 条改写的翻译键、格式参数和换行。成品 JAR 的差异仅涉及简体中文文本、模组简介和版本号。
- 静音独立桌面实测中文配置、设置搜索、预设、重铸概率说明及自动钓鱼聊天提示。日志和截图见 `build/runtime-config-1430-wording-zh/` 和 `build/runtime-reforge-1430-wording-zh/`。
- 成品与两套客户端测试所用 JAR 相同，SHA-256 为 `B95B1013B6F0B341FCC8036ECD851584BBB6737190E374469422162C9F758E06`。

## 1.4.29 配置界面原版风格

- Java 8 完整构建通过，522 项 JUnit 全部通过。与 1.4.28 的 JAR 差异集中在配置界面和版本元数据。
- 静音独立 Windows 桌面验证了中文首页、设置搜索与目标高亮、功能开关、温度滑条、改键、预设确认和 HUD 布局编辑。重启后确认功能开关、预设历史和设置持久化。截图和日志见 `build/runtime-config-1429-vanilla-zh/`。
- 成品与客户端验证使用的 JAR 相同，SHA-256 为 `B6EBC21C437F872DD550B1D90CE336C54ABB6706E733DFAABF5B3BDF13237E21`。

## 1.4.28 设置搜索与直达

- Java 8 完整构建通过，522 项 JUnit 全部通过。搜索测试覆盖中文别名、英文大小写和全角格式、多个搜索词以及本地化名称。
- 在静音的独立 Windows 桌面验证中文搜索。鱼竿耐久阈值、物品提示水滴、重铸候选预览、钓鱼摘要和温度闪烁预警均可直达并高亮。小窗口分页、返回保留关键词、空结果、Esc 清空和配置值保持通过，现有配置页和预设流程也通过。截图和日志见 `build/runtime-config-1428-search-zh/`。
- 成品与实机验证使用的 JAR 相同，SHA-256 为 `4D0130F4CFD49B1E02CF4578D9C2CE3981603DD16478FED9A822B6F88AAE990E`。

## 1.4.27 功能状态和保存预览

- Java 8 完整构建通过，519 项 JUnit 全部通过。状态测试覆盖缺少依赖、JER 隐藏、服务端控制、单人限制、语言和待重启，另验证过期确认会保留较新设置。
- 静音的独立中文 Forge 客户端验证了缺少依赖、即时关闭、等待重启、撤销待重启改动、保存前查看更改与生效时机，以及返回继续编辑。复验预设应用、逐项撤销和历史记录。重启后核对功能开关和汉化状态。日志和截图见 `build/runtime-config-1427-review-zh/`。
- 成品与客户端验证所用 JAR 相同，SHA-256 为 `83EF20382025B49C9AA910EE6F2AAD30550DE7EB2F1E4325F6843AAE94B1DA2D`。

## 1.4.26 功能开关与说明

- Java 8 完整构建通过。515 项 JUnit、64 项钓鱼回归全部通过。汉化检查覆盖 766 个简中键。
- 静音独立桌面的中文客户端验证了八项说明、小窗口翻页、取消和保存。关闭两项重铸功能时，原重铸台界面保留。重启后确认掉落与汉化设置生效，CE QoL 自身中文仍可用。日志与截图见 `build/runtime-config-1426-release-zh/`。
- 实机验证第三方汉化开启、关闭和自选资源包优先级。RS 本地测试确认关闭品质补取料时没有读取库存，重新开启后补齐八格。隔离 v涛.4 中关闭三项掉落补充仍可查询 JER 原有骷髅骨头掉落。日志见 `build/runtime-lang-1426-final-{on,off,custom}/`、`build/runtime-rs-local-1426-switch/` 和 `build/runtime-drops-1426-disabled/`。这些专项测试所用包与成品仅功能页的绘制类不同。
- 成品与中文配置和重启测试的 JAR 相同。SHA-256 为 `A6681B6852570F940F5DDF936C362E59D38268599EFF35EF248C73921AC222F2`。

## 1.4.25 重铸多目标与预览结构

- Java 8 完整构建通过，513 项 JUnit 全部通过。概率测试覆盖互斥品质合计、重复尝试、完整已知品质池和未知权重。
- 简体中文 Forge 实测鼠标勾选、空格勾选、搜索隐藏目标后保持合计、修改重铸次数、清空和更换品质池。勾选两个各为 10/192 的品质，12 次内至少命中一次显示 73.3%，3 次显示 28.1%。日志与截图见 `build/runtime-reforge-1425-final-zh/`。
- 在 v涛.4 Cleanroom 隔离客户端重新放入铁镐，把装备记录幸运从 12.75 更新到 27.5，勾选保留并按新权重重算。实测重铸后打开预览仍保留目标，切换到弓则清空。两轮游戏验证均在静音的独立 Windows 桌面进行。日志见 `build/runtime-reforge-1425-v4/stdout.log`。
- 成品 SHA-256 为 `709485331B911BCE429B99744FE9A51BD9080AA3CC555BFB1CA28B70CAAD35B5`，与两套客户端验证所用 JAR 相同。

## 1.4.24 自动钓鱼代码重构

- Java 8 构建通过，511 项 JUnit 全部通过。重构前后的 JAR 均通过 63 项钓鱼行为检查，包括新鱼漂在下一次玩家更新前收到咬钩声。日志见 `build/autofish-1.4.24-baseline.log` 和 `build/autofish-1.4.24.log`。
- 在静音的独立 Windows 桌面验证了简体中文客户端的手动关闭和耐久保护摘要。日志见 `build/runtime-reforge-1424-fishing-zh/stdout.log`。
- 逐项比对两版 JAR，文件差异集中在自动钓鱼处理代码和版本元数据。成品 SHA-256 为 `D2D66B5B826591D3F2AA5D2C413E685C0E540049644450115B60D28A73FA0DAF`。

## 1.4.23 自动钓鱼会话摘要

- Java 8 构建通过，511 项 JUnit 全部通过。打包后的鱼漂与收竿回归测试共 62 项通过，验证了同一鱼漂只计一次、超时和切竿的处理，以及最后一次收竿确认后触发耐久保护的情况。日志见 `build/autofish-1.4.23.log`。
- 在静音的独立 Windows 桌面运行简体中文 Forge 客户端。手动关闭时实际聊天栏显示剩余耐久 64，低耐久保护停止时显示 10，并分别验证停止原因。日志见 `build/runtime-reforge-1423-fishing-zh/stdout.log`。
- 成品 SHA-256 为 `EFFA1B4EFD7EC28A4F62422AE3C8E9002E76174CC242A7872D167D7DD18F2C5E`，与游戏中验证的 JAR 相同。

## 1.4.22 改键冲突、重铸搜索和预设历史

- Java 8 完整构建与重混淆通过，508 项自动测试全部通过，语言检查覆盖 730 条内置中文键。
- 在静音的独立 Windows 桌面验证可视化按键。将自动钓鱼改为空格时，预览会列出被筛选隐藏的跳跃操作。重新选键和取消期间配置文件未被写入，确认和撤销均写入预期值，之后另行修改过的按键受保护。日志见 `build/runtime-config-1422-integrated-zh/full-stdout.log`。
- 在同一客户端连续撤销两次预设，核对每次确认页的变化值和保存结果，并验证旧记录可查看、原撤销和重做可用。重启后核对历史顺序及前后值。日志见 `build/runtime-config-1422-integrated-zh/stdout.log`。
- 在隔离的 v涛.4 简体中文客户端使用「攻速」搜索，另在英语 Forge 客户端验证大小写混合的「aTTack sPeed」。检查候选定位、空结果、重新打开同池保留搜索、切换品质池清空，以及已有概率和输入次数。日志见 `build/runtime-reforge-1422-v4/stdout.log` 和 `build/runtime-reforge-1422-en/stdout.log`。
- 成品与测试客户端使用的 JAR 相同。SHA-256 为 `5B57ED6D048E9711AE311CFB44E4434F58B9A55A452913220F7AC0A68C85489F`。

## 1.4.21 小窗口、预设库、重铸次数与钓鱼缩放

- Java 8 完整构建与重混淆成功，500 项 JUnit 通过，语言检查覆盖 706 条内置中文键。
- 在静音的独立 Windows 桌面验证 320×210 下温度页的固定底栏、滚动和滑条草稿。实际执行预设搜索、重命名、归档、恢复、应用和撤销。钓鱼状态缩至或放大时的尺寸通过布局测试，实机验证 150% 缩放、保存、撤销、重做与重启。日志见 `build/runtime-config-1421-verified-zh/{full-stdout,stdout}.log`。
- 隔离 v涛.4 Cleanroom 实测默认 30 次、输入 12 次、拒绝无效字符以及同一重铸台内保留次数。铁镐「传奇的」在记录幸运 12.75 时，12 次内至少一次的机率为 60.5%。实际重放铁镐并刷新到幸运 27.5 后显示 77.6%。原重铸、候选切换和 Luckified 记录刷新通过。日志见 `build/runtime-reforge-1421-v4/stdout.log`。该次测试包和成品仅钓鱼配置启动迁移类不同。
- 成品 `dist/ceqol-1.4.21.jar` 的 SHA-256 为 `1483BEC3A20500C05183D64A794484DE0682DE232B24BD911EF61C98CC2E63A4`。

## 1.4.20 按钮配色

- Java 8 完整构建通过。在独立 Windows 桌面静音运行中文客户端，检查钓鱼设置、开关、温度滑条和预设流程。钓鱼设置实拍中，普通按钮底色从 `#E8EEEE` 调暗为 `#AEBCC0`。
- 截图与日志见 `build/runtime-config-1420-final-zh/`。成品 `dist/ceqol-1.4.20.jar` 的 SHA-256 为 `EBABC6C735BAB14139582D62344D3EF26E1820B17197D18900AF67599F10722B`。

## 1.4.19 设置按钮样式

- Java 8 完整构建成功，488 项测试通过。用 1.4.18 验证原版按钮可触发测试失败，1.4.19 的中英文 Forge 客户端通过设置页回归。
- 在独立 Windows 桌面静音验证页签、开关悬停、温度滑条拖动与松开、预设确认和 HUD 面板选择。截图和日志见 `build/runtime-config-1419-final-zh/` 与 `build/runtime-config-1419-final-en/`。
- 成品 `dist/ceqol-1.4.19.jar` 的 SHA-256 为 `21B91AEA53DCEB59DC4098B080FF95BE3D345598915E2A2F83DE6F4FA373568E`。

## 1.4.18 配置首页

- Java 8 完整构建及重混淆成功，488 项测试通过。
- 在独立 Windows 桌面静音运行了英文和简体中文 Forge 客户端。确认 320×224 的双栏、176×200 的分组标签及极小窗口退回界面，按钮没有重叠。用鼠标切换两个标签，用 Tab 和回车进入温度设置。补水、钓鱼、预设和 HUD 编辑器回归通过。
- 截图与日志见 `build/runtime-config-1418-final-zh/` 和 `build/runtime-config-1418-final-en/`。成品 `dist/ceqol-1.4.18.jar` 的 SHA-256 为 `87E37D9ED8AE8154BB72700F40FE23E045B375ADCE37983A31E03301B57D922C`。

## 1.4.17 候选记忆、烈焰人掉落与温度分析恢复

Java 8 构建和重混淆通过，488 项 JUnit、56 项自动钓鱼回归通过，构建时以 v涛.4 为对照检查 662 条内置中文键。

- v涛.4 隔离 Cleanroom／HEI 通过 26 项检查。1.4.16 中，赛奈矿 `R` 和烈焰人刷怪蛋 `U` 只显示玩家击杀且受抢夺影响的 0～1 个条目。1.4.17 两个入口均新增独立的 1～4 个、100% 条目。原有 0～1 条目和烈焰棒保留，脚本掉落、普通掉落和分页通过回归。日志见 `build/runtime-drops-v4-1416-loot-baseline/stdout.log` 和 `build/runtime-drops-v4-1417-loot-final/stdout.log`。
- 隔离 Forge／JEI 与 v涛.4 Cleanroom／HEI 用实际重铸台验证同一品质池的选中项和列表位置在重开与重铸后保留，新品质正确显示，同一台重铸台切换到弓的品质池时重置。v涛.4 同时验证 Luckified 幸运记录改变后刷新概率，候选位置仍保留。日志见 `build/runtime-reforge-1417-selection-verified/stdout.log` 和 `build/runtime-reforge-1417-v4-green/stdout.log`。
- 在实际客户端中注入一个缺失的温度修正项。旧版丢失已读体温，1.4.17 的简栏仍显示 2，低温预警判定为极寒，分析面板显示不可用，恢复数据后读取完整明细。日志见 `build/runtime-reforge-1417-temperature-red/stdout.log` 与新版重铸测试日志。

实机测试均使用独立 Windows 桌面。启动器检测子进程所在桌面与输入桌面不同后才启动游戏，并在隔离副本中关闭主音量。成品 `dist/ceqol-1.4.17.jar` 的 SHA-256 为 `B73FE68386306C971D770AF45E4C6E4922E734F563AA72ABAF87B1C17F56C9BC`。

## 1.4.16 技能补水与预设改动预览

Java 8 构建和重混淆通过，487 项 JUnit、56 项自动钓鱼回归通过，构建时以 v涛.4 为对照检查 660 条内置中文键。

中英文隔离 Forge 实测使用相同的 1.4.16 候选包，验证预设只列出发生变化的字段，显示前后值，支持分页和取消。应用、恢复默认、导入后预览、逐项撤销和 HUD 回归均通过。1.4.15 基线缺少改动预览。日志见 `build/runtime-hud-1416-green-{en,zh}/full-stdout.log`，实测截图为各夹具的 `captures/presets-apply-confirmation.png`。

隔离 v涛.4 单人世界中，面包在技能解锁前无补水预览，解锁后预览 2 点，实际进食后服务端从 10 升至 12。苹果的基础值为 1 点，手持预览在解锁后为 3 点。条满时预览仍以 20 点为上限。移走隔离副本中的技能脚本后，解锁同名技能也不会触发额外补水，面包实际进食后的水分保持 10。两组日志见 `build/runtime-skill-thirst-1416-verified/stdout.log` 和 `build/runtime-skill-thirst-1416-no-script-verified/stdout.log`。

四个通过实机验证的夹具均使用同一成品并关闭主音量。成品 `dist/ceqol-1.4.16.jar` 的 SHA-256 为 `78AEAA094DBFC1480A914C5A09567C88D1193F3E514841E4C6E6EDCA3540E63F`。

## 1.4.15 重铸幸运提示、变种掉落与 HUD 微调

Java 8 构建和重混淆通过，484 项 JUnit、56 项自动钓鱼回归通过，构建时以 v涛.4 为对照核查 619 条内置中文键。成品 `dist/ceqol-1.4.15.jar` 的 SHA-256 为 `9F321DE5C226D8A6CF5F95E3E9A3CA2154BD06A3C18C3B441864F03FEB64C409`。

- 重铸使用同一成品在隔离的 v涛.4 Cleanroom／HEI 与普通 Forge／JEI 中实测。v涛.4 的铁镐记录幸运为 12.75 时，「传奇的」30 次累计概率显示 90.2%。角色幸运升至 27.5 后概率仍为 90.2%，界面提示重新放入装备。实际重放后，提示消失，概率更新为 97.6%。普通 Forge 使用原始权重时显示 54.7%。悬停说明、三类装备和原重铸消耗均通过检查。日志见 `build/runtime-reforge-1415-odds-help-v4/final-stdout.log` 与 `build/runtime-reforge-1415-odds-help-final-en/stdout.log`。
- v涛.4 的 HEI 检查通过 24 项。4×4 网格收录 604 个 Lycanites 原生掉落输出格，1.4.14 对照版为 481 个。水晶猫刷怪蛋按 `U` 和钻石按 `R` 都能查到绯红、深蓝各自的 1–2 颗钻石和 1% 条件概率。银律 Aegis 的两条碎片掉落规则各占一格。原有脚本掉落和分页通过回归。无 Lycanites 的普通 Forge／JEI 环境通过 15 项。日志见 `build/runtime-drops-v4-variant-1415-green/stdout.log` 与 `build/runtime-drops-stock-ceqol-1.4.15-before-tooltip-review/stdout.log`。
- v涛.4 整包验证了三个 HUD 选择按钮及一像素移动。英文和简体中文 Forge 夹具还验证了重叠面板选择、边界、保存、取消、撤销和重启保留。简体中文夹具在所有断言完成后，于退出时出现 LWJGL 的 Windows 显示清理错误。日志见 `build/runtime-hud-1415-green-{en,zh}/{full,restart}-stdout.log`。掉落和 HUD 所用候选包与最终 JAR 逐条比较，差异仅在重铸预览类与对应中文说明。

## 1.4.14 重铸概率与幸运记录

Java 8 构建和重混淆通过，484 项 JUnit、56 项自动钓鱼回归通过。Forge／JEI 的英中实测中，工具池原始权重显示「传奇的」5/192、「神话的」2/192。工具、弓及中文环境的绿宝石戒指预览和原重铸通过回归。

在 v涛.4 隔离 Cleanroom／HEI 副本使用 RLCraft Luckified 1.1.0 和实际重铸台。1.4.13 基线记录了幸运 12.75，实际池权重合计 228，候选面板缺少概率。1.4.14 与变换后的实际权重一致，传奇为 17/228（7.46%），神话为 14/228（6.14%）。角色幸运升至 27.5 时，装备上的记录和概率保持原值。实际取出并放回铁镐后，记录更新为 27.5，传奇变为 32/273（11.72%），神话变为 29/273（10.62%）。同一测试覆盖工具、弓和饰品、百分比和标题栏文本、槽位和光标原样，以及原重铸消耗一个铁锭。

成品 `dist/ceqol-1.4.14.jar` 的 SHA-256 为 `43396C0C66C69F46A2B4575B6E3FC9A2DBD033BACD9EA441CBEC53852B32E1AC`。基线与成品的整包日志见 `build/runtime-reforge-1414-v4-{red,green}/retry-stdout.log`，实测截图位于绿色夹具的 `captures/`，普通 Forge 日志位于 `build/runtime-reforge-1414-stock-odds/` 与 `build/runtime-reforge-1414-stock-zh-odds/`。

## 1.4.13 Lycanites 原生掉落与简体中文补全

Java 8 构建和重混淆通过，484 项 JUnit、56 项自动钓鱼回归通过。`checkTranslations` 对照 v涛.4 检查 605 条已内置中文键。使用独立测试项目故意删除 `%s`、引入跨命名空间 `gui.head` 错译，确认构建分别报错。

v涛.4 的隔离 Cleanroom／HEI 4.37.2 副本上，1.4.12 缺少玛卡、玛卡首领和巴盖斯特的原生掉落查询。1.4.13 在 4×4 网格收录 481 个原生输出格。20 项实机检查通过，包括用 `U` 区分两种玛卡刷怪蛋、用 `R` 查皮革和生熟玛卡肉、原有脚本掉落、成年与燃烧条件、数量和基础概率、1×2 网格分页及恢复。原汉化资源启用时，Hwyla「配置显示内容」和 SmoothFont「渲染质量」的译文通过实际客户端语言表检查。Forge／JEI 4.16.1.1013 无 Lycanites 时的 15 项掉落回归也通过。

成品 `dist/ceqol-1.4.13.jar` 的 SHA-256 为 `2705AC258B85E964FBCC811A2E222F5CF19FB82D647E9FFB46512D06589CA71B`。实机日志与截图位于 `build/runtime-drops-v4-native-1413-final/`，旧版对照位于 `build/runtime-drops-v4-native-1412-combined/`，JEI 回归位于 `build/runtime-drops-stock-ceqol-1.4.13-candidate/`。

## 1.4.12 简体中文补全

Java 8 构建和重混淆通过，484 项 JUnit、56 项自动钓鱼回归通过。校验成品的 205 条 UTF-8 简中译文，包括 Quality Tools 92 条、HEI 51 条、More Refined Storage 26 条和 Elemental End 36 条。成品 JAR 与 1.4.11 的内容变化限于本轮语言资源、First Aid 兼容代码和版本信息。

在隔离 Forge 14.23.5.2860 的真实单人世界打开 First Aid 1.6.22 血量界面。1.4.11 开启原汉化时复现「头颅编辑」，关闭后 Quality Tools 标题回退到英文。1.4.12 在原包开启时将头部按钮修正为「头部」，共用的 `gui.head` 仍由原资源决定，原包的重铸台译文依然优先。关闭原包时加载内置译文。自选资源包的头部和重铸台译文、英文模式均通过。未装 First Aid 的环境中，铁镐和弓的重铸预览与原重铸按钮也通过回归。

在 v涛.4 的隔离 Cleanroom 副本保留原资源包顺序，用同一成品验证 First Aid 头部按钮、原汉化包的重铸台名称和品质译文，以及新补的 HEI 搜索、无线合成终端和 Elemental End 文字。实际自然之眼物品名称通过检查。日志与截图位于 `build/runtime-lang-v4-full/`。

成品 `dist/ceqol-1.4.12.jar` 的 SHA-256 为 `F9BDBA28BA99260CBA25E4F105EE7F125FE628A4F4AC7B5B33D740732BF01C43`。旧版日志见 `build/runtime-lang-1411-pack-red-retry/` 与 `build/runtime-lang-1411-off-red/`。新版对照见 `build/runtime-lang-1412-{pack,off,custom,english}/`，测试入口见 `verification/lang/`。

## 1.4.11 重铸候选品质预览

Java 8 构建和重混淆通过，484 项 JUnit 和 56 项成品自动钓鱼回归通过。与 1.4.10 逐项比对，JAR 内容变化限于重铸预览代码、语言和版本信息，仍包含原 JER。

在隔离的 Forge 14.23.5.2860／JEI 4.16.1.1013 单人世界使用真实重铸台和 v涛.3.3 品质配置。1.4.10 基线点击标题栏时没有预览。新版核对铁镐 21 项、弓 9 项和绿宝石戒指 24 项的顺序、名称、颜色和属性。测试覆盖点选、方向键浏览至末项、Esc 和关闭按钮，以及关闭后原重铸扣除一个铁锭。预览期间，客户端和服务端的原容器、槽位、光标物品、装备附加数据和材料数量均保持一致。精简环境的饰品用例允许加载含缺失模组物品的配置。

JEI 遮挡回归使用游戏截图核验关闭按钮和对比内容，英文和简体中文界面均通过。旧版日志见 `build/runtime-reforge-1410-red/`，遮挡复现见 `build/runtime-reforge-1411-jei-red/`。夹具代码位于 `verification/reforge/`。

同一成品在 v涛.3.3 的隔离 Cleanroom 0.5.17-alpha 副本通过三个候选池、容器和原重铸用例。HEI 4.37.2 与整合包汉化资源同时启用，关闭按钮和属性区完整显示。DebrisClient 1.1.8 的自动重铸按钮在原窗口正常显示，位置与预览入口分离。日志和截图位于 `build/runtime-reforge-1433-full-1411/`。

成品 `dist/ceqol-1.4.11.jar` 的 SHA-256 为 `71A249D1A03C35003F83C0C994A40C49D46E133A1EE8AE86BA32DE05CFC41811`。Forge／JEI 成品实测日志和截图位于 `build/runtime-reforge-1411-release-en/` 与 `build/runtime-reforge-1411-release-zh/`。

## 1.4.10 Lycanites 刷怪蛋查询

Java 8 构建、重混淆和 484 项 JUnit 通过。在 v涛.3.3 的隔离 Cleanroom 副本中，使用 Lycanites Mobs 2.0.8.10 生成的玛卡和玛卡首领刷怪蛋调用 HEI 4.37.2 的真实 `U` 按键处理。1.4.9 基线给两枚蛋相同的查询标识，`U` 找不到「生物资源」。新版的两枚蛋拥有不同查询标识，物品列表分别有一项，并只打开对应生物的页。

玛卡的 `ice_wolf` ×3／100% 和 `big_fruit_device` ×1／1% 均通过实际输出格提示检查，`U` 和 `R` 都能查询。玛卡首领的独立页面使用隔离夹具临时加入的燧石规则验证。两种生物在此整合包的 JER 原始页计数均为 0。空附加数据的同类蛋没有匹配页。完整 HEI 夹具 11 项通过，另有 Forge／JEI 4.16.1.1013 的 15 项标准蛋和掉落回归通过。

最终 JAR `dist/ceqol-1.4.10.jar` 的 SHA-256 为 `CC2374F1131E7A22A2DCDDA474EA78F72D2376608E9DDBF0D7B110D788101A1C`。基线日志在 `build/runtime-drops-v3.3-lycanites-149-key-red/`，HEI 复验和截图在 `build/runtime-drops-v3.3-lycanites-1410/`，旧 JEI 日志在 `build/runtime-drops-stock-ceqol-1.4.10-candidate/`。

## 1.4.9 普通预设逐项撤销

Java 8 构建和重混淆通过。484 项 JUnit 和 56 项自动钓鱼回归全部通过。新增回归覆盖同组后续修改、撤销与重做、过期确认、布局切换联动、重复应用、旧版备份、缩放精确比较及旧 HUD 撤销记录。

在隔离的简体中文和英文 Forge 客户端中，应用完整预设后，从温度设置页分别保存两处颜色。一处颜色曾被预设修改，另一处在应用时相同。1.4.8 的撤销把两处颜色都还原成了应用前的值。1.4.9 确认框显示将恢复 8 项，撤销和重做都保留了两处新颜色。取消、磁盘读回、Forge 配置同步和完整重启通过，已有 HUD 布局的撤销也通过。

成品 `dist/ceqol-1.4.9.jar` 的 SHA-256 为 `4D96C8B8C5C18E5AB4D48EBECB59C62CC9DA79DCFDF6FF0E66B936309C719B2F`。构建记录见 `build/build-1.4.9-final.log`。实机日志和确认框截图位于 `build/runtime-hud-1.4.7-preset149-final-{zh_cn,en_us}/`，旧版复现日志位于 `build/runtime-hud-1.4.7-preset149-red-{zh_cn,en_us}/`。

## 1.4.8 HEI／JEI 双向查怪物掉落

2026-11-11，Java 8 构建、重混淆和 478 项 JUnit 通过，最终成品也通过 56 项自动钓鱼回归。与 1.4.7 的 JAR 逐项比对，变化限于版本信息和掉落查询代码。

在 v涛.3.3 的隔离 Cleanroom／HEI 4.37.2 副本里触发实际的 `U` 和 `R` 处理。1.4.7 基线中僵尸和骷髅蛋的 `U` 未返回掉落。新版通过以下检查。

- 被同化的末影龙有标准刷怪蛋。按 `U` 可打开包含五条固定脚本规则的单页。五种物品的掉落来源都指向该页，并通过其中一项验证了实际 `R` 按键。输出格的数量和概率符合脚本。图鉴保留原有骷髅骨头来源。
- 僵尸与骷髅的刷怪蛋各自返回本实体的原有 JER 与脚本页。两条同种鲑鱼规则分占两格，分别显示 2–4 个／25%／需要玩家击杀，以及 1 个／40%。这些鲑鱼规则来自隔离测试脚本。
- 运行中将 JER 网格从 4×4 改为 2×2 再恢复，末影龙的脚本页数按 1、2、1 变化。每个阶段仍能按 `U` 和 `R` 查到五条规则。

同一成品通过 Forge 14.23.5.2860／JEI 4.16.1.1013 的 15 项实机检查。通过物品栏悬停槽触发 `R` 和 `U`，验证僵尸、苦力怕和骷髅分别查询，原有 JER 掉落和附加脚本掉落均可见。同一砖块的两条规则保留各自数量、概率和击杀条件。JER 网格在 4×4、1×1 及恢复 4×4 时均通过。

成品 `dist/ceqol-1.4.8.jar` 的 SHA-256 为 `A430ADD96537EA8B22DF0863DE4A9A14FDCE5A5ACF715BB6420D9A75DF5E8479`。HEI 验证日志和截图位于 `build/runtime-drops-v3.3-candidate/`，基线日志位于 `build/runtime-drops-v3.3/`。JEI 日志位于 `build/runtime-drops-stock-ceqol-1.4.8-candidate/stdout.log`，测试脚本与运行入口位于 `verification/drops/`。

## 1.4.7 RS 合成终端取料优化

2026-11-09，Java 8 构建、重混淆及 478 项 JUnit 全部通过。成品与本轮基线逐项比对，更新了 `QualityRecipeTransfer.class` 并加入 `QualityNbtFilter.class`。局部取料的 10 组回归通过，包含库存不足、背包补位、空标签、混合候选、附加能力、配方身份和权限拦截。

使用 Forge 14.23.5.2860、JEI 4.16.1.1013 和 More Refined Storage 2.3.2，在隔离单人世界操作真实 JEI「＋」按钮、RS 控制器、磁盘及合成终端。点击计时覆盖服务端处理、回包以及客户端渲染合成格。无材料时以测试确认包标记完成。每个版本覆盖 500、5,000、50,000 种仓库物品各四组场景，每组 8 次预热和 20 次计时。

| 5 万种变体场景 | 点击 P50 / P95，毫秒 | 服务端处理 P50 / P95，毫秒 |
| --- | --- | --- |
| 8 格缺料，全不匹配 | 150.75 / 159.46 → **49.75 / 50.10** | 121.28 / 125.66 → **20.88 / 22.55** |
| 8 格需从变体中找到品质材料 | 49.98 / 79.47 → 49.97 / 50.97 | 13.34 / 40.79 → 4.11 / 4.85 |
| 普通材料齐全 | 50.28 / 51.85 → 50.22 / 57.93 | 0.97 / 1.08 → 1.07 / 1.52 |

命中位置会受仓库条目迭代顺序影响。全不匹配组每次都检查完整候选集合，局部取料中位数从 110.93 毫秒降至 28.47 毫秒。实测逐次检查客户端格子、品质标签、扣除数量和不匹配变体。上述点击耗时适用于该隔离单人环境。

同一成品在 v涛.3.2 的隔离 Cleanroom 快照中加载 281 个模组，五组 HEI 掉落与 RS 取料回归通过。自动钓鱼的 56 项回归也通过。日志见 `build/rs-cleanroom-final.log` 和 `build/rs-autofish-final.log`。

最终成品 `dist/ceqol-1.4.7.jar` 的 SHA-256 为 `E9CD343B7EDC25D39011A6EA7CAF45960561FEACA9F96C774ADA8AD83F1BD8EF`。日志见 `build/rs-optimization-build-verified.log`、`build/rs-e2e-before.log`、`build/rs-e2e-final.log`、`build/rs-local-before.log` 和 `build/rs-local-final.log`。测试复现方法见 [verification/rs](verification/rs/README.md)。

## 1.4.7 换竿与 HUD 布局撤销

- 用 1.4.6 成品复现换竿后仍发送排队操作。最终合并成品通过 56 项自动钓鱼回归，覆盖换快捷栏槽位、同槽替换、旧鱼漂与迟到重抛确认、手动首杆及正常收竿磨损同步。
- 旧版 Forge 界面复现「保存 HUD、提高耐久阈值、撤销」会回退阈值。最终成品在中英文隔离 Forge 客户端通过确认、取消、撤销和重做，恢复旧版温度布局时保留后来保存的耐久阈值。两次重启复查均逐项匹配预期配置。
- Java 8 完整构建和 474 项 JUnit 通过。配置回归覆盖同字段再次修改、过期确认、旧布局迁移、缩放规范化及写入失败回滚和重试。
- v涛.3.2 的隔离 Cleanroom 副本加载全部 281 个模组，五组 HEI 掉落和 RS 取料夹具通过。钓鱼回归使用模拟会话，整包验证使用隔离副本。

RS 优化前的构建保存在 `build/ceqol-1.4.7-before-rs.jar`，SHA-256 为 `F9F43D42D6929B92C2A6926EB4A83ED74DB0339342CFC84F38DD1709390684EF`。输出见 `build/build-1.4.7-final.log`、`build/ceqol-1.4.7-autofish-final.log`、`build/runtime-hud-1.4.7-final-{zh_cn,en_us}/` 和 `build/ceqol-1.4.7-cleanroom-final.log`。

## 1.4.6 自动钓鱼会话、GraveStone 补水预览和 RS 取料

- Java 8 完整构建、重混淆和 468 项 JUnit 通过。最终合并 JAR 的 SHA-256 为 `A172CB924003ADF167E3BB358AE28A619062E0A7D5FBDFB8850BA2E41EBECA19`。同一成品通过 44 项自动钓鱼回归，新增测试验证返回主菜单后清除上一个会话的引用，保留开关状态且无额外操作。
- 使用 v涛.3.2 的实际 GraveStone 和 Classic Bars 在隔离 Forge 客户端验证。通过真实 Forge 渲染事件比较手持水瓶前后的像素，覆盖左侧和右侧、有效 GUI 缩放 1、2、3，以及原生水滴条启用时的预览位置。指纹测试涵盖 v涛.3、v涛.3.2 和 Forge 报告的 JAR 内类文件来源。
- v涛.3.2 的隔离 Cleanroom 副本加载 281 个模组，HEI 中五组脚本掉落验证通过。RS 取料用实际物品索引和发射器配方，每组预热 15 次、计时 30 次。仓库有 50,000 条合成测试数据且缺少弓时，优化前 P95 为 3.77 毫秒，两轮优化后分别为 0.01 和 0.18 毫秒。找到弓时，两轮均验证取出一个且保留品质数据。计时只覆盖本地取料回退逻辑。
- v涛.3.2 已安装同一成品。旧版和原配置快照位于该实例的 `codex-backups/ceqol-1.4.6-20261104-212327/`。整包实测使用隔离副本和测试数据，未载入用户存档。

验证输出见 `build/build-1.4.6-final.log`、`build/ceqol-1.4.6-autofish-final.log`、`build/runtime-gravestone-1.4.6/stdout.log` 和 `build/rs-benchmark-1.4.6-{before,after,final}.log`。

## 1.4.0：统一 HUD 编辑与文字布局缓存

日期：2026-11-01，中国标准时间。

- Java 8 完整 `test build` / `reobfJar` 成功，468 项 JUnit，0 失败、错误或跳过。新增缓存、共享钓鱼位置、吸附、按面板合并及编辑会话测试均先验证缺少功能时失败，再实现通过；包含保存失败后草稿保留与重试、取消不写文件、按当前窗口重置、旧布局双面板转换、仅改钓鱼不涉及温度、保存时保留其他当前参数。
- 最终重混淆 JAR 450310 字节，SHA-256：`426B139FAEE0CB50AC114216141284EE933DC9D57E2E10ABCEA112498923D7AF`；247 个类，没有 Minecraft 测试桩、测试类、嵌套 JAR 或 smoke 模组。43 项真实 AutoFish 处理器回归对同一 SHA 的成品通过，钓鱼处理器未修改。
- 独立设计、代码审查和最终复审没有剩余重要问题。测量在稳定外观设置上缓存，分析标题/数值宽度也纳入缓存，警告颜色/动画仍逐帧绘制。所有缓存仅保留一条呈现，不保存世界、玩家或物品引用。
- 同一最终成品分别在中英文隔离 Forge 客户端通过原有单一身份、快捷键、品质容器构造、补水图标/RS、配置失败重试及预设检查；新入口 ID 8 打开统一编辑器，实际鼠标拖动温度简栏/分析和钓鱼状态，改变窗口保留同一草稿，Esc 放弃且原四项配置/选项字节不变。
- GUI 保存模拟被目录占用的配置文件：错误时编辑器与草稿保留，恢复正常服务后点击同一保存按钮成功；旧温度布局同时转换两个面板，钓鱼位置正确写入，普通 Forge 配置同步后仍保持。补水配置和 options.txt 字节不变；界面替换会取消草稿。
- 实际呈现连续 120 次相同温度样本/分析值及 120 次钓鱼状态复用同一呈现；温度数值、钓鱼状态/可用宽度、字体 Unicode/双向文字标志、当前语言和真实 `refreshResources()` 后正确失效。两种语言都完整退出再启动，逐项比对全部预设设置一致。
- 初次截图检查发现主菜单背景半透明造成拖动残影，修正为无世界时不透明清屏；最终中英文各 31 张截图（含重启），共 62 张，再次目检新界面、拖动及失败提示正常。成品为修正后的同一 SHA。

安装到 v涛.3 的文件与测试成品相同；旧 1.3.0 和配置快照备份至 `ceqol-1.4.0-20261101-203559`。安装前后温度、补水、options.txt 的指纹不变，原先不存在的 ceqol.cfg 仍不存在；未复制测试预设/配置到实际实例。

没有加载用户存档，没有实际连续钓鱼实玩或整包 FPS 基准。补水仍只显示水滴并跟随原口渴条。缓存范围为温度简栏/分析和钓鱼状态，短暂温度变化提示沿用原路径。保存仍采用 1.3.0 可检测失败回滚，不保证断电时跨文件原子性；合并粒度为发生变化的面板位置/比例。

日志：`build/build-1.4.0-final.log`、`build/autofish-regression/ceqol-1.4.0-final.log`、`build/runtime-hud-1.4.0/final-*-stdout.log`。可重编译的隔离测试模组源码与说明在 `verification/hud/`，不进入生产 JAR。沿用中文极窄提示夹具 128 像素和英文 44 像素，不宣称覆盖任意容器或极端字体布局。

## 1.3.0：设置预设、导入导出与按功能恢复默认

日期：2026-10-31，中国标准时间。

- Java 8 全量构建和重混淆成功，455 项 JUnit，0 失败、错误或跳过。最初四项预设测试在缺少实现时 RED，之后完善到十项预设场景并 GREEN。使用目标整合包消费规则与 GraveStone 指纹文件。
- 预设测试覆盖中文名称往返、导入不应用、未知/缺失/重复键、类型/颜色/枚举/数值范围/版本/文件大小、危险名称、意外覆盖、按功能默认与撤销、无关功能无效值隔离、第二份配置损坏后的前一份写入回滚、刷新失败的原字节/实际字段恢复与重试。Windows 符号链接创建缺少权限时采用目录 junction 回归，确认在拒绝外部目录前不会创建外部子目录；最终未跳过此项。
- 原 43 项真实钓鱼处理器回归对最终成品通过，未修改处理器或按键。最终 JAR 为 431218 字节，SHA-256：`DEA2D3F9E5DB31D067FA5ECDC7A0CC546D2E711582A7E050ED9B7D9B09E9C1E7`；238 个类，没有嵌套依赖或测试桩。
- 独立设计/代码审查和复审通过；修正了创建子目录前的路径边界检查、相关功能限定的备份捕获、固定导入确认文档与目标名称、导出位置反馈。枚举按原始名称保存，温度沿用原布局版本和偏移表示，不强制迁移布局。
- 最终同一成品在中英文隔离 Forge 客户端完成原有单一身份、按键、配置哨兵、品质容器构造、10 组提示生成、11 组 RS/Forge 提示绘制、保存失败/重试及既有界面检查；新增预设入口、保存、应用确认、导出、导入覆盖确认、按功能默认、取消默认、撤销均通过。
- 实际温度预设应用/撤销后再调用普通 `ConfigManager.sync`，值仍保持，验证 Forge 缓存不会覆盖预设；导入后实际设置未变，options.txt 字节不变。另执行客户端完整退出再启动检查，温度比例 1.6、紧凑面板 X=0.15、布局版本 1、补水开关及钓鱼保留耐久 37 均继续正确读取。

中英文各 26 张截图（含重启检查），共 52 张，见 `ceqol-1.3.0-render-checks.zip`。v涛.3 已安装同一 SHA 的成品，只有一个 CE QoL JAR。旧 1.2.0 和原配置快照在该实例 `codex-backups/ceqol-1.3.0-20261031-173836/`；安装前后配置指纹一致，未将测试预设或测试配置复制到实际实例。

没有加载用户存档，没有进行实际水域钓鱼或游戏 FPS 基准。多文件应用采用检测失败时回滚，不保证进程中断或断电时的跨文件原子性；外部并发改动可能阻止完整回滚，原字节备份会保留。

本地验证日志：`build/build-1.3.0-final.log`、`build/autofish-regression/ceqol-1.3.0-final.log`、`build/runtime-presets-1.3.0/final-*-stdout.log`。沿用 1.2.0 的中文极窄提示夹具 128 像素及英文 44 像素条件，不宣称覆盖任意极端字体布局。

## 1.2.0：三项优化、钓鱼状态与耐久保护

日期：2026-10-31，中国标准时间。

- Java 8 全量 `test build` / `reobfJar` 成功，445 项 JUnit，0 失败、错误或跳过；使用目标整合包的 133 条消费规则与 GraveStone 指纹文件。
- 新搜索索引、槽位快照缓存和配置写入测试先出现 5 项预期 RED；审查发现的损坏输入恢复、缺键默认值验证漏洞各有独立 RED，修复后均 GREEN。配置测试同时覆盖其他值和原文备份保留、不变值时间戳、失败不更新实际值并保留草稿。
- 最终重混淆成品使用 `-Xverify:all` 运行 43 项真实钓鱼处理器回归：保留原 33 项，再覆盖低耐久收竿前停止、延迟期间掉耐久取消重抛、阈值边界、不可损坏、关闭保护、自定义阈值、无耐久、手动首杆、状态查询及确认超时的手动处理提示；低耐久提醒仅一次。超时状态的误导文案也先 RED 后修复。测试桩仅在隔离验证 JVM 中，不打入成品。
- 独立代码审查和复审通过。按键更改/清空/重置/全部重置会刷新冲突，搜索/筛选复用索引；品质缓存检查物品深拷贝/NBT、上下文和资源失效；低耐久检查位于自动动作前，未引入后台计时线程。
- 最终 JAR 为 401936 字节，SHA-256：`2CE34C784A5B33D55700B690D26E89CCE9E9A67746600ECFCF9852A73A7F6BEA`；229 个类，没有嵌套依赖、Minecraft 测试桩或测试类。

最终同一 SHA 的隔离 Forge 客户端分别使用英文和中文通过：

- 单一模组身份，原 AutoFish 格式化按键和分类、键码 43 保留，恰好一个处理器；菜单中的空世界事件安全。
- 原温度和补水配置哨兵、品质台实际构造与相同 38 槽容器、10 组生成提示断言、11 组 RS/Forge 提示绘制、原统一/温度/按键入口继续通过。
- 实际可视化按键界面替换为带冲突计数的受控绑定，连续调用十次筛选更新，冲突比较增量为 0；编辑后的刷新路径另由代码审查及原测试覆盖。
- 补水草稿的取消、Esc、重新初始化、保存及无改动不写文件通过；模拟无法保存时留在原界面、实际值和磁盘不变，修正路径后重试提交同一草稿，`.bak` 与保存前原字节一致。
- 新钓鱼设置页正常显示并可保存，实际值与 `ceqol.cfg` 的保留耐久同步更新到 11；状态文字绘制覆盖首杆、咬钩、重抛、新鱼漂、未持竿、超时和低耐久七种状态。
- 两种语言均有 `SMOKE_SEARCH_PERFORMANCE_PASS`、`SMOKE_SAVE_FAILURE_PASS`、`SMOKE_FISHING_CONFIG_PASS` 和最终 `SMOKE_COMPLETE` 标记。每种语言 20 张截图，共 40 张，见 `ceqol-1.2.0-render-checks.zip`。

中文极端夹具曾人为传入 44 像素的屏幕宽度，触发原版 FontRenderer 的递归溢出；以旧 1.1.1 复现相同位置和错误，确认不是本轮改动引入。中文极窄夹具调整为 128 像素后通过，英文仍验证原 44 像素用例。未对此原有字体边界问题修改生产代码，不宣称覆盖任意极端提示布局。

没有加载用户存档或连接真实服务器；状态文字截图是实际客户端中的受控展示，不等于真实水域的连续钓鱼实玩。保护仅依据物品暴露的耐久，无法预测其他模组的隐藏消耗。

v涛.3 安装同一成品，仅一份 CE QoL JAR；旧 1.1.1 与原配置快照备份至该实例 `codex-backups/ceqol-1.2.0-20261031-151209/`。温度、补水及 options.txt 三份实际设置的安装前后 SHA 一致。新的 ceqol.cfg 在首次启动生成，没有把测试夹具配置复制到用户实例。

此轮没有游戏 FPS 基准。构建与钓鱼日志：`build/build-1.2.0-final.log`、`build/autofish-regression/ceqol-1.2.0-final.log`。

## 1.1.1：配置与渲染优化

日期：2026-10-31，中国标准时间。

- 新增的 7 项回归先在旧实现失败：不变值保存仍重写文件、手持对象被重复解析、缺少设置草稿和横条帧就绪查询。随后 Java 8 全量构建及 `reobfJar` 成功，437 项 JUnit 全部通过，0 失败、错误或跳过。使用 v涛.3 的实际消费规则和 GraveStone 指纹测试。
- 最终成品运行既有 33 项 AutoFish 真实处理器回归，33/33 通过；自动钓鱼处理器及其按键没有修改。
- 配置草稿测试验证编辑/丢弃不改变实际设置、保存一次应用三项设置；文件测试通过内容和时间戳检查不变值保存不重写，并继续验证其他配置项值与自有描述保留。
- 手持解析测试验证相同对象不会重复解析，保留主动使用、主手、副手的优先级。横条适配仅在捕获有效帧后请求手持补水值；缺失适配、原生显示、隐藏状态仍跳过。
- 实际隔离 Forge 客户端通过单一模组身份、旧配置哨兵、原 38 槽品质容器构造、10 组生成提示断言、11 组 RS/Forge 提示绘制以及统一入口、温度、可视化按键、自动钓鱼入口检查，共 17 张截图。
- 新设置界面在实际客户端通过：切换按钮不写文件也不改实际设置；重新初始化保留草稿；取消、Esc 不改设置；保存更新旧 `thirstpreview.cfg`，其他配置项的值和自有描述保留；不变值保存不重写文件。日志标记 `SMOKE_THIRST_DRAFT_PASS cancel=true escape=true resize=true save=true unchangedNoWrite=true` 与 `SMOKE_COMPLETE ceqol 1.1.1 configuration and container integration`。
- 首次隔离运行遗漏了旧测试夹具的 SimpleDifficulty 消费规则，提示断言按预期失败。复制完整夹具配置后重新运行通过，生产代码和最终 JAR 没有因此改动。
- 最终 JAR：385477 字节，SHA-256：`54B2E23644E7828E53837694D9C930536BD72E2C40E2351ACF74AB2C802BFAD1`。222 个类，不包含测试桩或嵌套依赖。

没有加载用户存档或连接真实服务器，没有游戏 FPS 基准；性能结论限于消除了不必要的解析、格式器分配和配置写入，不代表整包帧率提升幅度。保存仍使用 Forge 原有配置机制，不宣称新增原子写入或任意原始注释保留。

构建日志、真实处理器日志与隔离客户端夹具分别位于本地 `build/build-1.1.1.log`、`build/autofish-regression/ceqol-1.1.1.log`、`build/runtime-config-1.1.1/`。成品截图包见 `ceqol-1.1.1-render-checks.zip`。

v涛.3 已安装同一指纹的成品，只保留一份 CE QoL JAR。旧 1.1.0 与原配置快照位于该实例 `codex-backups/ceqol-optimize-20261031-124121/`，安装前后三份设置文件（温度、补水、options.txt）指纹一致。

## 1.1.0：加入自动钓鱼

日期：2026-10-28，中国标准时间。

- Java 8 构建及 `reobfJar` 成功；430 项既有 JUnit 测试全部通过，无失败、错误或跳过。
- 从当前独立 stablefix2 JAR 运行原 33 项真实处理器回归，再针对最终 CE QoL 1.1.0 成品运行同一套回归，均为 33/33。处理器加载位置断言为指定成品，使用 `-Xverify:all`；测试桩仅在隔离 JVM 边界，不属于生产 JAR。
- 处理器源码经 20 个 stable39 标识符重命名归一化后，与稳定版原文一致。覆盖普通入水不收竿、真正咬钩、一漂一次、十 tick 后确认移除再抛竿、超时不重试、手动重抛、关闭/换物品/死亡/断线/会话变更清理，以及没有后台工作线程。
- 新成品有 221 个类：原 218 个自有类，加明确的三个 AutoFish 模块类。没有独立 AutoFish 入口、代理、旧计时匿名类、嵌套 JAR、Minecraft 测试桩或测试类。已包含 AutoFish 语言资源、归属说明和上游 GPLv3 原文。
- 独立源代码审查确认统一入口只初始化一次、按键和处理器注册防重复、原格式化按键名称与末尾格式重置保留。默认键码仍为 43，读取原版已有按键设置。

### 实际客户端检查

先以 CE QoL 1.0.0、没有独立 AutoFish 的隔离客户端执行 RED：现有四项功能可加载，但缺少自动钓鱼按键，按预期失败。

最终 1.1.0 在实际 Forge 客户端通过：

- 仅一个 `ceqol`，没有 `forgeautofish` 或四个旧独立模组 ID；恰好一个 AutoFish 按键和一个事件处理器。
- 按键默认/当前键码 43、原分类和完整格式化名称匹配；无世界菜单中的按键、声音与 tick 事件安全，声音事件没有被取消或修改。
- 统一设置页按钮 5 打开已有可视化按键界面，搜索为 AutoFish 分类，恰好一项对应绑定且在可见区域。
- 原温度/补水配置哨兵、品质台实际构造与相同的 38 槽容器、10 组补水生成断言、11 组 RS/Forge 实际绘制及原五组界面检查继续通过。
- 新增自动钓鱼按键界面，共 17 张最终截图；日志包含 `SMOKE_COMPLETE ceqol AutoFish merged client integration`，没有失败或异常，客户端自行退出。资源阶段的缺省模型提示与旧基线相同。

截图见 `ceqol-1.1.0-render-checks.zip`。没有加载存档或连接真实服务器，因此没有声称完成实际水域的连续钓鱼、服务器延迟、实时 HUD 或自动重铸的实玩检查。真实处理器的收抛行为由上述 33 项受控回归覆盖。

最终 JAR：383510 字节。SHA-256：`A378374A30FD893D6E0463546D0AB690289BE2D773CE8B142403ECFE30B609F4`。

v涛.3 已安装同一成品。旧 CE QoL 1.0.0 与独立 AutoFish 已备份到该实例 `codex-backups/ceqol-autofish-20261028-230530/`；两份配置与 options.txt 的安装前后指纹相同，没有改动原 v2.7.涛 实例或存档。

## 1.0.0：原四项合并历史记录

日期：2026-10-28，中国标准时间。首个四项功能合并测试版。

### 构建与来源检查

- Java 8、Forge 1.12.2-14.23.5.2860 构建、测试及运行时重混淆成功。430 项测试，0 失败、0 错误、0 跳过。
- 最初完整测试中，一项温度独立版元数据检查仍期待旧配置工厂，已调整为合并版工厂与身份；功能检查没有删除。退役的旧发行基线身份测试另见 SOURCE_MODULES.md。
- 实际配置回归先复现“保存开关会丢失说明文字”，随后补上三个自有字段的说明重建；真实 Forge 配置测试和实际界面保存均通过。保留其他键的值，不声称任意原始注释可由 Forge 原样往返。
- 最终 JAR 仅有自有包的 218 个类、一个 CE QoL 元数据条目和一个 `@Mod` 入口；无测试类、第三方模组类或嵌套 JAR。
- 原 Thirst Preview、Visual Controls、SD Temperature HUD Git 工作区保持干净，原品质显示源码未改；只在新项目中整合。独立源码审查未发现合并生命周期、配置归属、依赖打包或界面返回方面的阻塞问题。
- ForgeGradle 的旧元数据网络探测曾记录连接失败，本机使用缓存继续完成构建；构建退出码为 0，包含 `BUILD SUCCESSFUL` 和 `reobfJar`。

最终 JAR：363216 字节。SHA-256：`043888016EAECA2786EC302F952153A5F83C551281E060AC79962E134ABD6235`。

### 实际客户端 RED / GREEN

使用独立 Forge 客户端、实际 SimpleDifficulty 0.3.9、QualityTools 1.0.7、PotionCore、Baubles、本包 RS 及最终合并 JAR，没有加载世界或存档。

1. 独立版基线 RED：四个旧入口都存在而没有 `ceqol`，按预期触发统一身份断言失败。
2. 最终 GREEN：Forge 注册表中恰好一个 `ceqol`，没有四个旧模组 ID，注册的配置工厂为 CEQoLGuiFactory。
3. 旧配置哨兵通过：温度 Scale 1.25、BackgroundAlpha 173；补水三个开关均从原文件名加载。
4. 实际 QualityTools 原 GUI/容器与合并后的 QualityStationScreen 构造成功，沿用同一个 38 槽容器。未初始化或绘制完整重铸台，因为该过程需要真实玩家与世界。
5. 补水提示生成 10 组：1/3/0/-3/40 点 × 详情开/关，每组只有一条图标快照，没有补水点数行。
6. 实际 RS/Forge 绘制 11 组：苹果/西瓜在 RS 底部说明开/关、空物品上下文、极窄提示框；另加零/负/大值。正常显示整/半滴，底部说明保留；极窄时跳过图标且没有数字回退。
7. 实际五组界面：原版控制设置注入入口、可视化按键编辑器、CE QoL 配置中心、温度配置、补水开关页。验证原控制入口按钮能打开编辑器，统一配置页能打开子页面。
8. 实际点击补水 HUD 开关两次：内存和旧文件同步更新并恢复原值，三个自有字段说明保留，其他键的值保留。

共 16 张截图；最终日志有 10 条提示生成通过、11 条图标用例通过、11 条提示截图和 5 条界面截图，以及 `SMOKE_COMPLETE ceqol merged client integration`。无测试失败或异常，客户端自行退出。加载资源时仍有原基线同样存在的缺省模型提示，不影响上述画面。

截图和测试范围随 `ceqol-1.0.0-render-checks.zip` 提供。这里没有逐个操作完整整合包的所有 GUI，也没有新增存档中的实时温度 HUD、手持口渴条、重铸操作、DebrisClient 自动重铸或地图叠层的实玩验收。相关功能沿用原实现及既有行为测试。

### 当时的本机安装

已在 v涛.3 的 `mods` 中用同一最终 JAR 替换四个独立安装文件。原件和两份配置快照备份至该实例的 `codex-backups/ceqol-merge-20261028-121234/`。

安装前后两份实际配置文件的 SHA-256 一致，未修改存档、其他模组或原 v2.7.涛 实例。目标中没有重复的四个旧模组。重启后生效。
