package dev.rlcraftceaddons.ceqol.compat.drops;

import dev.rlcraftceaddons.ceqol.config.Feature;
import java.io.File;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.client.settings.KeyConflictContext;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import org.lwjgl.input.Keyboard;

/** The input handler has no runtime dependency on a recipe viewer. */
public final class MobDropLookupShortcut {
    public static final String KEY = "key.ceqol.mob_drops";
    public static final String RECENT_KEY = "key.ceqol.recent_mob_drops";
    private static final RecentDropHistory HISTORY = new RecentDropHistory();
    enum LookupResult {
        OPENED(""), NO_PAGE("no_page"), UNAVAILABLE("unavailable");

        final String message;

        LookupResult(String message) { this.message = message; }
    }

    private static Function<EntityLivingBase, LookupResult> liveLookup;
    private static Function<RecentDropHistory.Entry, LookupResult> recentLookup;
    private static Function<RecentDropHistory.Entry, String> recentName;
    private static Predicate<RecentDropHistory.Entry> knownVariant;

    private final KeyBinding binding = new KeyBinding(
            KEY, KeyConflictContext.IN_GAME, Keyboard.KEY_NONE, "key.categories.ceqol");
    private final KeyBinding recentBinding = new KeyBinding(
            RECENT_KEY, KeyConflictContext.IN_GAME, Keyboard.KEY_NONE, "key.categories.ceqol");

    public static void register() {
        if (!Loader.isModLoaded("jei") || !Loader.isModLoaded("jeresources")) return;
        MobDropLookupShortcut shortcut = new MobDropLookupShortcut();
        ClientRegistry.registerKeyBinding(shortcut.binding);
        ClientRegistry.registerKeyBinding(shortcut.recentBinding);
        MinecraftForge.EVENT_BUS.register(shortcut);
    }

    static void install(Function<EntityLivingBase, LookupResult> live,
            Function<RecentDropHistory.Entry, LookupResult> recent, Function<RecentDropHistory.Entry, String> name,
            Predicate<RecentDropHistory.Entry> variantKnown) {
        liveLookup = live;
        recentLookup = recent;
        recentName = name;
        knownVariant = variantKnown;
    }

    static void remember(RecentDropHistory.Entry entry) {
        HISTORY.record(entry);
    }

    static LookupResult openRecent(RecentDropHistory.Entry entry) {
        return recentLookup == null || !Feature.MOB_DROP_LOOKUP_SHORTCUT.enabled()
                ? LookupResult.UNAVAILABLE : recentLookup.apply(entry);
    }

    static String recentName(RecentDropHistory.Entry entry) {
        if (recentName != null) return recentName.apply(entry);
        return entry.isVariant() ? entry.mob + " (" + entry.subspecies + ", " + entry.variant + ")" : entry.mob.toString();
    }

    static boolean isKnown(RecentDropHistory.Entry entry) {
        if (EntityList.getClass(entry.mob) == null) return false;
        return !entry.isVariant() || "lycanitesmobs".equals(entry.mob.getNamespace())
                && (knownVariant == null || knownVariant.test(entry));
    }

    @SubscribeEvent
    public void key(InputEvent.KeyInputEvent event) {
        handlePress();
    }

    @SubscribeEvent
    public void mouse(InputEvent.MouseInputEvent event) {
        handlePress();
    }

    private void handlePress() {
        boolean lookup = consumePresses(binding);
        boolean recent = consumePresses(recentBinding);
        if ((!lookup && !recent) || !Feature.MOB_DROP_LOOKUP_SHORTCUT.enabled()) return;

        Minecraft mc = Minecraft.getMinecraft();
        if (mc.currentScreen != null || mc.player == null || mc.world == null) return;
        if (recent) {
            File file = new File(Loader.instance().getConfigDir(), MobDropFavoritesStore.FILE_NAME);
            mc.displayGuiScreen(new RecentMobDropScreen(HISTORY.snapshot(), new MobDropFavoritesStore(file)));
            return;
        }
        RayTraceResult hit = mc.objectMouseOver;
        Entity target = hit != null && hit.typeOfHit == RayTraceResult.Type.ENTITY ? hit.entityHit : null;
        if (target instanceof EntityLivingBase && target != mc.player && target.world == mc.world
                && target.isEntityAlive()) {
            LookupResult result = liveLookup == null ? LookupResult.UNAVAILABLE : liveLookup.apply((EntityLivingBase) target);
            if (result != LookupResult.OPENED) showFeedback(mc, result.message);
        } else {
            showFeedback(mc, "no_target");
        }
    }

    private static boolean consumePresses(KeyBinding binding) {
        if (!binding.isPressed()) return false;
        while (binding.isPressed()) {
            // Multiple queued presses still represent one lookup.
        }
        return true;
    }

    private static void showFeedback(Minecraft mc, String key) {
        mc.ingameGUI.setOverlayMessage(new TextComponentTranslation("ceqol.mob_lookup." + key), false);
    }
}
