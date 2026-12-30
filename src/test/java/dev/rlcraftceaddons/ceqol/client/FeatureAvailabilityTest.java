package dev.rlcraftceaddons.ceqol.client;

import dev.rlcraftceaddons.ceqol.config.Feature;
import org.junit.Test;
import static dev.rlcraftceaddons.ceqol.client.FeatureAvailability.State.*;
import static org.junit.Assert.*;

public class FeatureAvailabilityTest {
    @Test public void pierceIsOptInAndServerControlled() {
        Feature f=Feature.LYCANITES_PIERCE;
        assertFalse(f.defaultEnabled);
        assertFalse(f.restart);
        assertEquals("Lycanites Mobs",FeatureAvailability.missing(f,id->false));
        assertEquals("",FeatureAvailability.missing(f,"lycanitesmobs"::equals));
        assertEquals(SERVER_CONTROLLED,FeatureAvailability.resolve(f,false,false,false,true,true,false));
    }

    @Test public void infernalFixRequiresBothModsAndServer() {
        Feature f=Feature.LYCANITES_INFERNAL;
        assertFalse(f.defaultEnabled);
        assertFalse(f.restart);
        assertEquals("Infernal Mobs",FeatureAvailability.missing(f,"lycanitesmobs"::equals));
        assertEquals("Lycanites Mobs",FeatureAvailability.missing(f,"infernalmobs"::equals));
        assertEquals("",FeatureAvailability.missing(f,id->id.equals("lycanitesmobs") || id.equals("infernalmobs")));
        assertEquals(SERVER_CONTROLLED,FeatureAvailability.resolve(f,false,false,false,true,true,false));
    }

    @Test public void additionalFixesAreIndependent() {
        for (Feature f : new Feature[]{Feature.SENSES_FIX,Feature.LYCANITES_INCONTROL}) {
            assertFalse(f.defaultEnabled);
            assertFalse(f.restart);
            assertEquals(SERVER_CONTROLLED,FeatureAvailability.resolve(f,false,false,false,true,true,false));
        }
        assertEquals("",FeatureAvailability.missing(Feature.SENSES_FIX,"srparasites"::equals));
        assertEquals("In Control!",FeatureAvailability.missing(Feature.LYCANITES_INCONTROL,"lycanitesmobs"::equals));
        assertEquals("Lycanites Mobs",FeatureAvailability.missing(Feature.LYCANITES_INCONTROL,"incontrol"::equals));
        assertEquals("",FeatureAvailability.missing(Feature.LYCANITES_INCONTROL,id->!id.equals("champions")));
    }

    @Test public void rageFixIsIndependentOfChampionMods() {
        Feature f=Feature.RAGE_FIX;
        assertFalse(f.defaultEnabled);
        assertFalse(f.restart);
        assertEquals("Scape and Run: Parasites",FeatureAvailability.missing(f,"champions"::equals));
        assertEquals("",FeatureAvailability.missing(f,"srparasites"::equals));
        assertEquals(SERVER_CONTROLLED,FeatureAvailability.resolve(f,false,false,false,true,true,false));
    }

    @Test public void championStatsAreOptInAndServerControlled() {
        Feature f=Feature.LYCANITES_CHAMPIONS;
        assertFalse(f.defaultEnabled);
        assertFalse(f.restart);
        assertEquals("Champions",FeatureAvailability.missing(f,"lycanitesmobs"::equals));
        assertEquals("Lycanites Mobs",FeatureAvailability.missing(f,"champions"::equals));
        assertEquals("",FeatureAvailability.missing(f,id->true));
        assertEquals(SERVER_CONTROLLED,FeatureAvailability.resolve(f,false,false,false,true,true,false));
    }

    @Test public void ghostBlockFixUsesOnlyIntegratedServer() {
        Feature f=Feature.MINING_RESYNC;
        assertTrue(f.defaultEnabled);
        assertFalse(f.restart);
        assertEquals(ENABLED,FeatureAvailability.resolve(f,true,true,false,false,true,false));
        assertEquals(SINGLEPLAYER,FeatureAvailability.resolve(f,true,true,false,true,true,false));
    }
    @Test public void netherCleanupRequiresTheExactSupportedRelease() {
        assertEquals("Unseen’s Nether Backport", FeatureAvailability.netherIssue(null));
        assertEquals("", FeatureAvailability.netherIssue("0.0.6"));
        assertEquals("0.0.7 → 0.0.6", FeatureAvailability.netherIssue("0.0.7"));
        assertFalse(FeatureAvailability.netherIssue("0.0.6-beta").isEmpty());
    }

    @Test public void aimingShortcutUsesTheRecipeBrowserAndVisibleMobCategory() {
        Feature shortcut = Feature.MOB_DROP_LOOKUP_SHORTCUT;
        assertEquals("HEI / JEI", FeatureAvailability.missing(shortcut, id -> false));
        assertEquals("JER", FeatureAvailability.missing(shortcut, "jei"::equals));
        assertEquals("", FeatureAvailability.missing(shortcut, id -> true));
        assertEquals(JER_HIDDEN, FeatureAvailability.resolve(shortcut,
                true, true, false, true, true, true));
        assertEquals(ENABLED, FeatureAvailability.resolve(shortcut,
                true, true, false, true, true, false));
    }

    @Test public void dependencyMessageNamesTheActualMissingMod() {
        assertEquals("HEI / JEI", FeatureAvailability.missing(Feature.LYCANITES_DROPS, id -> false));
        assertEquals("LootTweaker", FeatureAvailability.missing(Feature.LOOT_TABLE_DROPS,
                id -> !id.equals("loottweaker")));
        assertEquals("", FeatureAvailability.missing(Feature.LOOT_TABLE_DROPS, id -> true));
    }

    @Test public void cleanupIsLocalAndRequiresOnlyItsOwnMod() {
        assertEquals("Raids Backport", FeatureAvailability.missing(Feature.RAIDS_CLEANUP, "forgedcarpet"::equals));
        assertEquals("Forged Carpet", FeatureAvailability.missing(Feature.CARPET_CLEANUP, "raids"::equals));
        assertEquals("", FeatureAvailability.missing(Feature.RAIDS_CLEANUP, "raids"::equals));
        assertEquals("", FeatureAvailability.missing(Feature.CARPET_CLEANUP, "forgedcarpet"::equals));
        for (Feature f : new Feature[]{Feature.RAIDS_CLEANUP, Feature.CARPET_CLEANUP})
            assertEquals(SINGLEPLAYER, FeatureAvailability.resolve(f,true,true,false,true,true,false));
    }

    @Test public void distinguishesPendingRestartFromEffectiveEnablement() {
        assertEquals(RESTART_PENDING, FeatureAvailability.resolve(Feature.CHINESE_TRANSLATIONS,
                true, false, false, false, true, false));
        assertEquals(DISABLED, FeatureAvailability.resolve(Feature.CHINESE_TRANSLATIONS,
                false, false, false, false, true, false));
        assertEquals(ENABLED, FeatureAvailability.resolve(Feature.CHINESE_TRANSLATIONS,
                true, true, false, false, true, false));
    }

    @Test public void showsRuntimeRestrictionsWithTheRelevantReason() {
        assertEquals(MISSING, FeatureAvailability.resolve(Feature.LOOT_TABLE_DROPS,
                true, true, true, false, true, false));
        assertEquals(JER_HIDDEN, FeatureAvailability.resolve(Feature.LOOT_TABLE_DROPS,
                true, true, false, false, true, true));
        assertEquals(SERVER_CONTROLLED, FeatureAvailability.resolve(Feature.RS_QUALITY_TRANSFER,
                false, false, false, true, true, false));
        assertEquals(SINGLEPLAYER, FeatureAvailability.resolve(Feature.QUALITY_PREVIEW,
                true, true, false, true, true, false));
        assertEquals(CHINESE_ONLY, FeatureAvailability.resolve(Feature.CHINESE_TRANSLATIONS,
                true, true, false, false, false, false));
    }
}
