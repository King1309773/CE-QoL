package dev.rlcraftceaddons.ceqol.client;

import dev.rlcraftceaddons.ceqol.config.Feature;
import dev.rlcraftceaddons.ceqol.client.tools.ToolSwitch;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.regex.Pattern;
import static dev.rlcraftceaddons.ceqol.client.CEQoLConfigScreen.*;

final class SettingsSearch {
    private static final String HOME = "ceqol.config.home.";
    private static final String FISHING = "ceqol.presets.field.fishing.";
    private static final String HYDRATION = "ceqol.presets.field.hydration.";
    private static final String TEMPERATURE_CONFIG = "sdtemperaturehud.config.";
    private static final Pattern SPACES = Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);

    enum Entry {
        ROD_RESERVE(FISHING + "durabilityReserve", FISHING_SETTINGS, 30, "鱼竿 耐久 阈值 保留耐久 rod durability reserve threshold"),
        ROD_PROTECTION(FISHING + "protectRod", FISHING_SETTINGS, 2, "耐久 鱼竿 protection rod durability"),
        FISHING_STATUS(FISHING + "showStatus", FISHING_SETTINGS, 1, "钓鱼状态 提示 HUD fishing status"),
        FISHING_REEL_LIMIT(FISHING + "confirmedReelLimit", FISHING_SETTINGS, AutoFishConfigScreen.REEL_LIMIT_READOUT,
                "钓鱼 收竿 次数 上限 fishing confirmed reel limit"),
        WATER_DROPS(HYDRATION + "showTooltip", THIRST, 1, "水滴 口渴 补水 水分 tooltip water drops hydration thirst"),
        HELD_HYDRATION(HYDRATION + "showHud", THIRST, 2, "手持 补水 口渴 thirst bar held hydration"),
        HYDRATION_DETAILS(HYDRATION + "showDetailsWithShift", THIRST, 3, "Shift 脱水 饱和度 dehydration saturation"),
        QUALITY_PREVIEW(Feature.QUALITY_PREVIEW, "重铸 概率 候选 品质 多目标 常用目标 reforge candidate quality odds saved targets"),
        QUALITY_TARGET_NOTICE(Feature.QUALITY_TARGET_NOTICE, "重铸 命中 提示 提醒 reforge hit notification"),
        QUALITY_TARGET_PROTECTION(Feature.QUALITY_TARGET_PROTECTION, "重铸 目标 误点 保护 二次确认 reforge target protection confirmation"),
        QUALITY_PANEL(Feature.QUALITY_PANEL, "重铸 属性 词条 品质 reforge stats quality"),
        TEMPERATURE_ANALYSIS(TEMPERATURE_CONFIG + "temperature_analysis", TEMPERATURE, 300, "体温 温度分析 temperature analysis"),
        TEMPERATURE_SOUND(TEMPERATURE_CONFIG + "warning_sound", TEMPERATURE, 701, "预警 低温 高温 音效 alert warning sound"),
        TEMPERATURE_FLASH(TEMPERATURE_CONFIG + "warning_flash", TEMPERATURE, 700, "预警 闪烁 alert warning flash"),
        TEMPERATURE_TREND(TEMPERATURE_CONFIG + "change_hints", TEMPERATURE, 702, "温度变化 趋势 体温 temperature trend"),
        SCRIPTED_DROPS(Feature.SCRIPTED_DROPS, "掉落 生物 图鉴 HEI JEI JER 脚本 CraftTweaker"),
        LYCANITES_DROPS(Feature.LYCANITES_DROPS, "掉落 生物 图鉴 HEI JEI JER 变种 玛卡 Lycanites"),
        LOOT_TABLE_DROPS(Feature.LOOT_TABLE_DROPS, "掉落 生物 图鉴 HEI JEI JER LootTweaker"),
        RS_TRANSFER(Feature.RS_QUALITY_TRANSFER, "RS 合成终端 取料 品质 Refined Storage"),
        TRANSLATIONS(Feature.CHINESE_TRANSLATIONS, "汉化 中文 翻译 头部 First Aid Chinese translations"),
        FISHING_SUMMARY(Feature.FISHING_SUMMARY, "钓鱼 摘要 统计 fishing summary"),
        FISHING_WATER_HINT(Feature.FISHING_WATER_HINT, "钓鱼 水域 钓点 水池 深度 鱼漂 浮标 fishing pool water"),
        TEMPERATURE_TOOLTIP(Feature.TEMPERATURE_ITEM_TOOLTIP, "装备温度 物品温度 保暖 降温 手持 armor held temperature tooltip"),
        MOB_DROP_SHORTCUT(Feature.MOB_DROP_LOOKUP_SHORTCUT, "准星 怪物 看掉落 查掉落 怪物掉什么 掉落 快捷键 HEI JEI JER crosshair mob drop shortcut"),
        FULLSCREEN_IME(Feature.FULLSCREEN_IME, "全屏 输入法 打不了中文 打字 候选框 候选词 中文 拼音 搜狗 微软 IME Sogou fullscreen candidates"),
        TEMP_ALERTS_ONLY(Feature.TEMPERATURE_WARNINGS_ONLY, "HUD 情景显示 温度简栏 体温 仅预警 高温 低温 隐藏 temperature warnings only"),
        FISHING_ROD_ONLY(Feature.FISHING_ROD_ONLY, "HUD 情景显示 钓鱼状态 仅持竿 隐藏 手持鱼竿 fishing rod only"),
        CONTROLS_PAGE(CONTROLS, "按键 快捷键 键位 方案 备份 key bindings controls profiles backup"),
        SHORTCUT_CHECK(SHORTCUTS, "快捷键冲突 键位冲突 重键 占用 改键 换键 温度分析按键 tab home key conflicts shortcuts rebind"),
        FISHING_KEY(AUTO_FISH, "钓鱼快捷键 启停键 AutoFish key"),
        PRESET_LIBRARY(PRESETS, "预设 导入 导出 撤销 历史 presets import export undo history"),
        PERSONAL_BACKUP(BACKUP, "备份与迁移 个人设置备份 整合包 换包 迁移 恢复 键位 导出 personal settings backup migrate restore export"),
        HELPER_SETTINGS(SHARED_SETTINGS, "辅助模组 配置 共享 设置 迁移 地图 导出辅助模组配置 导出其他模组的配置 "
                + "蓝客户端 BluesClient DebrisClient FirstAid InventoryHUD Xaero SpartanHUDBaubles export backup migration"),
        HUD_LAYOUT(HUD_EDITOR, "HUD 移动界面 挪位置 调位置 位置 布局 缩放 避让 遮挡 重叠 参考区 小地图 计分板 死亡榜 layout scale position avoid overlap"),
        TEMPERATURE_PAGE(TEMPERATURE, "温度 体温 温度设置 temperature HUD"),
        PLAN_BOOKS("ceqol.tools.PLAN", TOOLS, 8, "附魔规划 铁砧 附魔书 合并顺序 enchant plan books"),
        ENCHANT_OFFERS("ceqol.tools.PREVIEW", TOOLS, 8, "附魔预览 附魔台 enchant preview"),
        AUTO_ROLL("ceqol.tools.AUTO", TOOLS, 8, "自动重铸 次数 上限 auto reforge"),
        CAMERA("ceqol.tools.CAMERA", TOOLS, 8, "灵魂出窍 自由视角 受伤自动返回 吸收生命值 低血量保护 低血量阈值 保护提示 freecam camera health damage absorption threshold"),
        QUICK_POINT("ceqol.tools.POINT", TOOLS, 8, "快速添加地图路径点 坐标 标记 传送石碑 xaero waypoint waystones"),
        MOB_HIGHLIGHT("ceqol.tools.mobs", TOOLS, 7, "稀有生物 冠军 星级 紫火 高亮 方框 发光 轮廓 出现提醒 金色书卷龙 宝箱怪 石精灵 海蟒 图书管理员 blight champion rare mob alert boxes glow outline"),
        CONTAINER_GLOW("ceqol.tools.containers", TOOLS, 0, "容器高亮 箱子 找箱子 显示箱子 描边 已打开 距离 颜色 BluesClient chest container highlight"),
        ANVIL_LEVEL("ceqol.tools.anvil", TOOLS, 1, "铁砧等级 昂贵 费用 经验 40级 DebrisClient anvil cost"),
        MUTE_SOUNDS("ceqol.tools.sounds", TOOLS, 2, "指定音效静音 音量 降低 试听 最近音效 搜索 volume preview 声音 铁砧 宙斯盾 DebrisClient mute sound aegis"),
        SOUND_ENV("ceqol.tools.category.0", TOOLS, 3, "静音 更多音效 雨声 下雨 打雷 雷声 闪电 风声 蟋蟀 虫鸣 蛙鸣 鸟叫 鸟鸣 流水 滴水 瀑布 洞穴 雷暴 岩浆 火焰 "
                + "rain thunder wind cave insects birds frogs lava fire water mute sounds"),
        SOUND_BASE("ceqol.tools.category.1", TOOLS, 4, "静音 更多音效 活塞 发射器 投掷器 开关门 村民 哼哼 箱子 传送门 矿车 畜牧 牛羊猪鸡 猫叫 狗叫 红石 "
                + "piston dispenser door villager chest portal minecart animals cats dogs mute sounds"),
        SOUND_MOBS("ceqol.tools.category.2", TOOLS, 5, "静音 更多音效 骷髅小号 小号骷髅 蝙蝠 僵尸 恶魂 龙吼 龙叫 龙翼 拍翅膀 振翅 翅膀 咆哮 飞行 塞壬 女妖 精灵 皮克森 坐骑 "
                + "trumpet skeleton bats zombie ghast dragon roar wings siren banshee nymph pixen mount mute sounds"),
        SOUND_PLAYER("ceqol.tools.category.3", TOOLS, 6, "静音 更多音效 低血量 物品拾取 经验球 捡东西 吃东西 进食 升级 护甲 盔甲 喘气 饥饿 轰鸣 爆炸 心跳 耳鸣 凋灵 "
                + "heartbeat pickup xp level up armor eating breathing ringing explosion wither mute sounds"),
        HEI_PINYIN(Feature.HEI_PINYIN, "HEI JEI 拼音搜索 首字母 物品名 pinyin"),
        HEI_COMMENTS(Feature.HEI_COMMENTS, "HEI JEI 注释搜索 物品提示 说明 tooltip comment"),
        SETTINGS_PINYIN(Feature.SETTINGS_PINYIN, "设置拼音搜索 MaLiLib pinyin"),
        SETTINGS_COMMENTS(Feature.SETTINGS_COMMENTS, "设置注释搜索 MaLiLib 说明 comments"),
        HIDE_NAUSEA(Feature.HIDE_NAUSEA, "反胃 扭曲 晕眩 药水 nausea"),
        HIDE_BLINDNESS(Feature.HIDE_BLINDNESS, "失明 黑雾 药水 blindness fog"),
        SHOW_INVISIBLE_MOBS(Feature.SHOW_INVISIBLE_MOBS, "隐形 隐身 生物 invisible mobs"),
        XAERO_BIOMES(Feature.XAERO_BIOMES, "Xaero 群系翻译 生态域 大地图 小地图 世界地图 biome"),
        EXTRA_TOOLTIPS(Feature.EXTRA_TOOLTIPS, "额外物品提示 附魔书 冲突 经验书 铁砧惩罚 Shift tooltip XP cost"),
        BAUBLE_REFILL(Feature.BAUBLE_REFILL, "合成补货 饰品 NBT rs craftingtweaks refill"),
        BAUBLE_REROLL(Feature.BAUBLE_REROLL, "丰富的饰品 自动重铸 饰品重铸 baubles reforge"),
        WARN_WITHER(Feature.WARN_WITHER, "凋零 刷怪笼 警告 wither spawner"),
        WARN_GORGON(Feature.WARN_GORGON, "美杜莎 蛇发女妖 刷怪笼 警告 gorgon spawner"),
        WARN_ELDER(Feature.WARN_ELDER, "远古守卫者 刷怪笼 警告 elder guardian spawner"),
        SCROLL_TOOLTIPS(Feature.SCROLL_TOOLTIPS, "超长物品提示 滚动 滚轮 tooltip scroll"),
        RAIDS_CLEANUP(Feature.RAIDS_CLEANUP, "内存 清理 退出世界 袭击 进度 监听 Raids Backport memory leak"),
        STALE_PACKETS(Feature.STALE_PACKETS, "退出世界 断线 崩溃 数据包 First Aid LLibrary 冰火 stale packets"),
        RS_GEAR(Feature.RS_GEAR, "RS 取料 防具 副手 穿戴 装备 保护"),
        RS_HOTBAR(Feature.RS_HOTBAR, "RS 取料 快捷栏 保护 hotbar"),
        RS_CONFIRM(Feature.RS_CONFIRM, "RS 品质 取料 确认 材料 保护"),
        MINING_RESYNC(Feature.MINING_RESYNC, "幽灵方块 隐形方块 秒挖 高级效率 圆石 挖掘回滚 卡住 方块同步 ghost blocks fast mining resync"),
        LYCANITES_PIERCE(Feature.LYCANITES_PIERCE, "恐怖生物 穿透伤害 破甲 护甲韧性 上限 抗性提升 保护附魔 倍率 仅玩家 Lycanites Mobs pierce armor cap resistance protection"),
        LYCANITES_INFERNAL(Feature.LYCANITES_INFERNAL, "恐怖生物 野生 精英词条 稀有级 超级 地狱级 天堂级 Infernal Mobs lycanitesmobs infernalmobs"),
        LYCANITES_CHAMPIONS(Feature.LYCANITES_CHAMPIONS, "恐怖生物 冠军属性修复 星级 血量 攻击 护甲 击退抗性 Lycanites Mobs Champions stats"),
        RAGE_FIX(Feature.RAGE_FIX, "狂怒效果重复叠加修复 寄生虫 重启读档 冠军 攻击力 移速 srparasites rage stacking"),
        PERF_HUD(Feature.PERF_HUD, "整合包优化 性能监测 fps 帧率 内存 tps 1% low"),
        PERF_LOG(Feature.PERF_LOG, "整合包优化 卡顿记录 慢帧 导出 ceperf stutter"),
        TILE_SCAN(Feature.TILE_SCAN, "整合包优化 合并扫描 方块实体 容器 刷怪笼 scan"),
        PARTICLE_CAP(Feature.PARTICLE_CAP, "整合包优化 限制密集粒子 烟雾 数量 particle limit"),
        FAR_EFFECTS(Feature.FAR_EFFECTS, "整合包优化 远距离特效 烟尘 粒子 distance effects"),
        FAR_CREATURES(Feature.FAR_CREATURES, "整合包优化 远处生物 距离 模型 玛卡 lycanites culling"),
        FILTER_CHECK(Feature.FILTER_CHECK, "整合包优化 草地蓝线 白边 显卡 各向异性过滤 nvidia anisotropic filtering"),
        SENSES_FIX(Feature.SENSES_FIX, "感知增强重复叠加修复 索敌范围 追踪距离 寄生虫 调度柱 srparasites senses follow range"),
        LYCANITES_INCONTROL(Feature.LYCANITES_INCONTROL, "恐怖生物额外属性保留 生命上限 血量 伤害 攻击力 Lycanites Mobs In Control incontrol"),
        NETHER_CLEANUP(Feature.NETHER_CLEANUP, "下界 地狱 结构 模板 世界 内存 清理 Unseen Nether Backport memory"),
        CARPET_CLEANUP(Feature.CARPET_CLEANUP, "内存 清理 退出世界 地毯 玩家 Forged Carpet memory leak"),
        THIRST_PAGE(THIRST, "口渴 补水 thirst hydration"),
        FISH_PAGE(FISHING_SETTINGS, "自动钓鱼 自动抛竿 收竿 fishing"),
        RARE("ceqol.tools.mobs.rareToggle", TOOLS, 7, "稀有生物 rare"),
        CHAMPION("ceqol.tools.mobs.champion", TOOLS, 7, "冠军 星级 champion"),
        BLIGHT("ceqol.tools.mobs.blightToggle", TOOLS, 7, "紫火 blight"),
        TOOL_PAGE(TOOLS, "实用工具 tools"),
        FEATURE_PAGE(FEATURES, "功能开关 switches feature settings"),
        COMPAT_PAGE(COMPATIBILITY, "兼容检查 接管 依赖 冲突 重复 compatibility diagnostics"),
        DROP_HIGHLIGHT("ceqol.tools.drops.title", TOOLS, 10, "重要掉落物高亮 重要物品 掉落提醒 快捷添加 搜索 地面 捡东西 找掉落物 战利品 附魔书 品质 锁定 提醒 发光 loot drops"),
        ITEM_LOCK("ceqol.tools.lock.title", TOOLS, 9, "物品保护锁 锁定名单 耐久预警 防损坏 智能存入 跟随 上锁 解锁 防误丢 防丢 防止丢东西 垃圾槽 重铸材料 快捷转移 RS TrashSlot Refined Storage item lock"),
        MOB_PERFORMANCE("ceqol.tools.mobs.performance", TOOLS, 7,
                "高亮性能 预设 均衡 标签避让 重叠 发光距离 发光数量 分类显示 方框颜色 标签优先级 视野优先 星级优先 glow range limit label overlap performance color priority");

        int toolButton() {
            switch (this) {
                case MOB_PERFORMANCE: return 62;
                case RARE: return 40;
                case CHAMPION: return 42;
                case BLIGHT: return 45;
                case PLAN_BOOKS: return 70;
                case ENCHANT_OFFERS: return 71;
                case AUTO_ROLL: return 72;
                case CAMERA: return 73;
                case QUICK_POINT: return 74;
                case CONTAINER_GLOW: case MUTE_SOUNDS: case ANVIL_LEVEL: return 20;
                default: return -1;
            }
        }

        final String titleKey;
        final int screen, control;
        final Feature feature;
        final String keywords;

        String source() {
            if (feature != null) return SettingLabel.source(feature);
            if (screen == TEMPERATURE || screen == THIRST) return "Simple Difficulty";
            ToolSwitch tool = CategoryDraft.tool(this);
            return tool == null ? "" : tool.source();
        }

        Entry(int screen, String keywords) {
            this(HOME + "entry." + screen, screen, -1, keywords);
        }

        Entry(String titleKey, int screen, int control, String keywords) {
            this(titleKey, screen, control, null, keywords);
        }

        Entry(Feature feature, String keywords) {
            this("ceqol.features." + feature.key, FEATURES, -1, feature, keywords);
        }

        Entry(String titleKey, int screen, int control, Feature feature, String keywords) {
            this.titleKey = titleKey;
            this.screen = screen;
            this.control = control;
            this.feature = feature;
            this.keywords = keywords;
        }
    }

    static final class Result {
        final Entry entry;
        final String title, location;
        private final String indexedText, normalizedTitle, source;

        static String origins(Entry e) {
            switch(e) {
                case XAERO_BIOMES: return "Xaero";
                case LYCANITES_DROPS: return "Lycanites Mobs";
                case LOOT_TABLE_DROPS: return "LootTweaker";
                case HEI_COMMENTS: return "HEI JEI";
                case HEI_PINYIN: return "HEI JEI JE Characters";
                default: return e.source();
            }
        }

        int rank(String query) {
            if(normalizedTitle.equals(query))return 0;
            if(source.equals(query))return 1;
            if(normalizedTitle.startsWith(query))return 2;
            if(normalizedTitle.contains(query))return 3;
            if(entry.toolButton()>=0 && entry.keywords.contains(query))return 4;
            return 5;
        }

        Result(Entry entry, Function<String, String> translate) {
            this.entry = entry;
            title = translate.apply(entry.titleKey);
            boolean overview = entry.titleKey.startsWith(HOME);
            Category group = Category.of(entry);
            String detail = translate.apply(HOME + (overview ? "detail." : "entry.") + entry.screen);
            location = group == null ? detail : translate.apply(group.key()) +
                    (entry.feature != null || entry.screen == TOOLS ? "" : " / " + detail);
            String sounds = entry.screen == TOOLS && entry.control >= 3 && entry.control <= 6
                    ? dev.rlcraftceaddons.ceqol.client.tools.SoundPreset.searchText(entry.control - 3, translate) : "";
            String help = entry.feature != null && Feature.SETTINGS_COMMENTS.enabled()
                    ? " " + translate.apply(entry.titleKey + ".help") : "";
            normalizedTitle = normalizedQuery(title);
            source = normalizedQuery(origins(entry));
            indexedText = normalize(title + " " + source + " " + location + " " + entry.keywords + sounds + help);
        }
    }

    static List<Result> index(Function<String, String> translate) {
        List<Result> results = new ArrayList<>();
        for (Entry entry : Entry.values()) results.add(new Result(entry, translate));
        return results;
    }

    static List<Result> find(List<Result> index, String query) {
        return findNormalized(index, normalizedQuery(query));
    }

    static List<Result> findNormalized(List<Result> index, String normalized) {
        List<Result> matches = new ArrayList<>();
        boolean bySource=normalized.startsWith("@");
        String term=bySource?normalized.substring(1).trim():normalized;
        if (term.isEmpty()) return matches;
        String[] words = SPACES.split(term);
        for (Result result : index) {
            boolean matched = true;
            for (String word : words) {
                if (bySource) {
                    if (!result.source.contains(word)) { matched=false; break; }
                } else if (!result.indexedText.contains(word)
                        && !dev.rlcraftceaddons.ceqol.client.tools.SearchSupport.settingsMatch(result.indexedText, word)) {
                    matched = false;
                    break;
                }
            }
            if (matched) matches.add(result);
        }
        matches.sort(java.util.Comparator.comparingInt(r -> r.rank(term)));
        return matches;
    }

    static String normalizedQuery(String query) {
        return SPACES.matcher(normalize(query)).replaceAll(" ").trim();
    }

    private static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
    }
}
