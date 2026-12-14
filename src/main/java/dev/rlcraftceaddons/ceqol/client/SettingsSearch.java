package dev.rlcraftceaddons.ceqol.client;

import dev.rlcraftceaddons.ceqol.config.Feature;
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
        MOB_DROP_SHORTCUT(Feature.MOB_DROP_LOOKUP_SHORTCUT, "准星 怪物 掉落 快捷键 HEI JEI JER crosshair mob drop shortcut"),
        FULLSCREEN_IME(Feature.FULLSCREEN_IME, "全屏 输入法 候选框 候选词 中文 拼音 搜狗 微软 IME Sogou fullscreen candidates"),
        TEMP_ALERTS_ONLY(Feature.TEMPERATURE_WARNINGS_ONLY, "HUD 情景显示 温度简栏 体温 仅预警 高温 低温 隐藏 temperature warnings only"),
        FISHING_ROD_ONLY(Feature.FISHING_ROD_ONLY, "HUD 情景显示 钓鱼状态 仅持竿 隐藏 手持鱼竿 fishing rod only"),
        CONTROLS_PAGE(CONTROLS, "按键 快捷键 键位 方案 备份 key bindings controls profiles backup"),
        FISHING_KEY(AUTO_FISH, "钓鱼快捷键 启停键 AutoFish key"),
        PRESET_LIBRARY(PRESETS, "预设 导入 导出 撤销 历史 presets import export undo history"),
        PERSONAL_BACKUP(BACKUP, "备份与迁移 个人设置备份 整合包 换包 迁移 恢复 键位 导出 personal settings backup migrate restore export"),
        HELPER_SETTINGS(SHARED_SETTINGS, "辅助模组 配置 共享 设置 迁移 地图 导出辅助模组配置 导出其他模组的配置 "
                + "蓝客户端 BluesClient DebrisClient FirstAid InventoryHUD Xaero SpartanHUDBaubles export backup migration"),
        HUD_LAYOUT(HUD_EDITOR, "HUD 位置 布局 缩放 避让 遮挡 重叠 参考区 小地图 计分板 死亡榜 layout scale position avoid overlap"),
        TEMPERATURE_PAGE(TEMPERATURE, "温度 体温 温度设置 temperature HUD"),
        PLAN_BOOKS("ceqol.tools.PLAN", TOOLS, 8, "附魔规划 铁砧 附魔书 合并顺序 enchant plan books"),
        ENCHANT_OFFERS("ceqol.tools.PREVIEW", TOOLS, 8, "附魔预览 附魔台 enchant preview"),
        AUTO_ROLL("ceqol.tools.AUTO", TOOLS, 8, "自动重铸 次数 上限 auto reforge"),
        CAMERA("ceqol.tools.CAMERA", TOOLS, 8, "灵魂出窍 自由视角 freecam camera"),
        QUICK_POINT("ceqol.tools.POINT", TOOLS, 8, "快速添加地图路径点 坐标 标记 xaero waypoint"),
        MOB_HIGHLIGHT("ceqol.tools.mobs", TOOLS, 7, "稀有生物 冠军 星级 紫火 高亮 方框 发光 轮廓 出现提醒 金色书卷龙 宝箱怪 石精灵 海蟒 图书管理员 blight champion rare mob alert boxes glow outline"),
        CONTAINER_GLOW("ceqol.tools.containers", TOOLS, 0, "容器高亮 箱子 描边 已打开 距离 颜色 BluesClient chest container highlight"),
        ANVIL_LEVEL("ceqol.tools.anvil", TOOLS, 1, "铁砧等级 昂贵 费用 经验 40级 DebrisClient anvil cost"),
        MUTE_SOUNDS("ceqol.tools.sounds", TOOLS, 2, "指定音效静音 声音 铁砧 宙斯盾 DebrisClient mute sound aegis"),
        SOUND_ENV("ceqol.tools.category.0", TOOLS, 3, "静音 更多音效 雨声 下雨 打雷 雷声 闪电 风声 蟋蟀 虫鸣 蛙鸣 鸟叫 鸟鸣 流水 滴水 瀑布 洞穴 雷暴 岩浆 火焰 "
                + "rain thunder wind cave insects birds frogs lava fire water mute sounds"),
        SOUND_BASE("ceqol.tools.category.1", TOOLS, 4, "静音 更多音效 活塞 发射器 投掷器 开关门 村民 哼哼 箱子 传送门 矿车 畜牧 牛羊猪鸡 猫叫 狗叫 红石 "
                + "piston dispenser door villager chest portal minecart animals cats dogs mute sounds"),
        SOUND_MOBS("ceqol.tools.category.2", TOOLS, 5, "静音 更多音效 骷髅小号 小号骷髅 蝙蝠 僵尸 恶魂 龙吼 龙叫 龙翼 拍翅膀 振翅 翅膀 咆哮 飞行 塞壬 女妖 精灵 皮克森 坐骑 "
                + "trumpet skeleton bats zombie ghast dragon roar wings siren banshee nymph pixen mount mute sounds"),
        SOUND_PLAYER("ceqol.tools.category.3", TOOLS, 6, "静音 更多音效 低血量 物品拾取 经验球 捡东西 吃东西 进食 升级 护甲 盔甲 喘气 饥饿 轰鸣 爆炸 心跳 耳鸣 凋灵 "
                + "heartbeat pickup xp level up armor eating breathing ringing explosion wither mute sounds"),
        FEATURE_PAGE(FEATURES, "功能开关 switches feature settings");

        final String titleKey;
        final int screen, control;
        final Feature feature;
        final String keywords;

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
        private final String indexedText;

        Result(Entry entry, Function<String, String> translate) {
            this.entry = entry;
            title = translate.apply(entry.titleKey);
            boolean overview = entry.titleKey.startsWith(HOME);
            location = translate.apply(HOME + (overview ? "detail." : "entry.") + entry.screen);
            String sounds = entry.screen == TOOLS && entry.control >= 3 && entry.control <= 6
                    ? dev.rlcraftceaddons.ceqol.client.tools.SoundPreset.searchText(entry.control - 3, translate) : "";
            indexedText = normalize(title + " " + location + " " + entry.keywords + sounds);
        }
    }

    static List<Result> index(Function<String, String> translate) {
        List<Result> results = new ArrayList<>();
        for (Entry entry : Entry.values()) results.add(new Result(entry, translate));
        return results;
    }

    static List<Result> find(List<Result> index, String query) {
        String normalized = normalizedQuery(query);
        List<Result> matches = new ArrayList<>();
        if (normalized.isEmpty()) return matches;
        String[] words = SPACES.split(normalized);
        for (Result result : index) {
            boolean matched = true;
            for (String word : words) {
                if (!result.indexedText.contains(word)) {
                    matched = false;
                    break;
                }
            }
            if (matched) matches.add(result);
        }
        return matches;
    }

    static String normalizedQuery(String query) {
        return SPACES.matcher(normalize(query)).replaceAll(" ").trim();
    }

    private static String normalize(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
    }
}
