package dev.rlcraftceaddons.ceqol.client.tools;

import java.util.HashMap;
import java.util.Map;

/** Exact sound event IDs. Ambient groups deliberately exclude hurt, death and attack events. */
public enum SoundPreset {
    RAIN(0, "weather.rain weather.rain.above dsurround:rain"),
    THUNDER(0, "entity.lightning.thunder entity.lightning.impact dsurround:thunder"),
    WIND(0, "dsurround:wind dsurround:desert.wind"),
    BUGS(0, "dsurround:crickets dsurround:deep_crickets dsurround:bees dsurround:insectbuzz dsurround:insectcrawl dsurround:gnatt dsurround:grasshopper"),
    FROGS(0, "dsurround:frog dsurround:bullfrog quark:entity.frog.idle"),
    BIRDS(0, "dsurround:bird dsurround:woodpecker dsurround:raptor dsurround:crow dsurround:owl dsurround:loon dsurround:nightingale dsurround:seagulls"),
    CAVE(0, "ambient.cave dsurround:underground dsurround:monstergrowl dsurround:rockfall dsurround:bigrockfall"),
    WATER(0, "block.water.ambient dsurround:river dsurround:waterdrips dsurround:waterdrops dsurround:waterfall.0 dsurround:waterfall.1 dsurround:waterfall.2 dsurround:waterfall.3 dsurround:waterfall.4 dsurround:waterfall.5"),
    LAVA(0, "block.lava.ambient block.lava.pop"),
    FIRE(0, "block.fire.ambient"),

    PISTON(1, "block.piston.contract block.piston.extend"),
    DISPENSER(1, "block.dispenser.dispense block.dispenser.fail block.dispenser.launch"),
    DOOR(1, "block.iron_door.open block.iron_door.close block.wooden_door.open block.wooden_door.close block.iron_trapdoor.open block.iron_trapdoor.close block.wooden_trapdoor.open block.wooden_trapdoor.close block.fence_gate.open block.fence_gate.close"),
    CHEST(1, "block.chest.open block.chest.close block.enderchest.open block.enderchest.close block.shulker_box.open block.shulker_box.close"),
    PORTAL(1, "block.portal.ambient"),
    CART(1, "entity.minecart.inside entity.minecart.riding"),
    VILLAGER(1, "entity.villager.ambient entity.villager.trading entity.villager.no entity.villager.yes"),
    VILLAGE(1, "dsurround:village.rooster dsurround:village.dogbark"),
    FARM(1, "entity.cow.ambient entity.sheep.ambient entity.pig.ambient entity.chicken.ambient entity.chicken.egg lycanitesmobs:entity.maka.say"),
    PETS(1, "entity.cat.ambient entity.cat.purr entity.cat.purreow entity.wolf.ambient entity.wolf.pant entity.wolf.whine entity.wolf.howl"),

    TRUMPET(2, "trumpetskeleton:entity.trumpet_skeleton.ambient trumpetskeleton:entity.parrot.imitate.trumpet_skeleton trumpetskeleton:item.trumpet.use"),
    BATS(2, "entity.bat.ambient"),
    UNDEAD(2, "entity.zombie.ambient entity.zombie_villager.ambient entity.zombie_pig.ambient entity.skeleton.ambient entity.wither_skeleton.ambient"),
    GHAST(2, "entity.ghast.ambient entity.ghast.scream"),
    ROAR(2, "entity.enderdragon.growl iceandfire:firedragon_child_roar iceandfire:firedragon_teen_roar iceandfire:firedragon_adult_roar iceandfire:icedragon_child_roar iceandfire:icedragon_teen_roar iceandfire:icedragon_adult_roar iceandfire:lightningdragon_child_roar iceandfire:lightningdragon_teen_roar iceandfire:lightningdragon_adult_roar"),
    WINGS(2, "iceandfire:dragon_flight entity.enderdragon.flap"),
    SIREN(2, "iceandfire:siren_song"),
    BANSHEE(2, "lycanitesmobs:entity.banshee.say"),
    NYMPH(2, "lycanitesmobs:entity.nymph.say lycanitesmobs:entity.pixen.say"),
    MOUNTS(2, "entity.horse.ambient lycanitesmobs:entity.roc.say lycanitesmobs:entity.morock.say lycanitesmobs:entity.ventoraptor.say"),

    ITEM(3, "entity.item.pickup"),
    XP(3, "entity.experience_orb.pickup"),
    LEVEL(3, "entity.player.levelup"),
    ARMOR(3, "dsurround:armor.light_walk dsurround:armor.light_run dsurround:armor.medium_walk dsurround:armor.medium_run dsurround:armor.medium_foot dsurround:armor.crystal_walk dsurround:armor.crystal_run dsurround:armor.crystal_foot dsurround:armor.heavy_walk dsurround:armor.heavy_run dsurround:armor.heavy_foot dsurround:armor.slimey_walk dsurround:armor.slimey_run"),
    FOOD(3, "entity.generic.eat entity.player.burp"),
    BREATH(3, "dsurround:breathing dsurround:tummy"),
    HEARTBEAT(3, "firstaid:debuff.heartbeat enhancedvisuals:heartbeatin enhancedvisuals:heartbeatout dsurround:heartbeat moremod:heartbeat"),
    RINGING(3, "enhancedvisuals:ringing enhancedvisuals:ringing-short"),
    BLAST(3, "entity.generic.explode"),
    WITHER(3, "entity.wither.spawn");

    private static final Map<String,SoundPreset> BY_SOUND = new HashMap<>();
    static {
        for (SoundPreset preset : values()) {
            for (String id : preset.ids) {
                if (BY_SOUND.put(id, preset) != null) throw new IllegalStateException("Duplicate sound " + id);
            }
        }
    }
    final int group;
    final String[] ids;

    SoundPreset(int group, String names) {
        this.group = group;
        this.ids = names.split(" ");
        for (int i=0; i<ids.length; i++) {
            if (ids[i].indexOf(':') < 0) ids[i] = "minecraft:" + ids[i];
        }
    }

    static SoundPreset forId(String id) { return BY_SOUND.get(id); }

    public static String searchText(int group, java.util.function.Function<String, String> translate) {
        StringBuilder text = new StringBuilder();
        for (SoundPreset p : values()) if (p.group == group) {
            text.append(' ').append(translate.apply("ceqol.tools.sound." + p.name()));
        }
        return text.toString();
    }
}
