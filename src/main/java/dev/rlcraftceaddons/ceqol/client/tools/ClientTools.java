package dev.rlcraftceaddons.ceqol.client.tools;

import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiRepair;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.resources.I18n;
import net.minecraft.inventory.ContainerRepair;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.GuiContainerEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

public final class ClientTools {
    private static final Deque<String> recent = new ArrayDeque<>();
    static final Owner BLUE = new Owner("bluesclient", "com.blue.bluesclient.config.BCConfig", "TileEntityEsp");
    static final Owner DEBRIS = new Owner("debrisclient", "com.github.debris.debrisclient.config.DCConfig", "AnvilLevelView");

    public static void register() {
        MinecraftForge.EVENT_BUS.register(new ClientTools());
        MinecraftForge.EVENT_BUS.register(new ClientNotices());
        ItemLocks.register();
        DropShortcut.register();
        DropCatalogCache.INSTANCE.register();
        MinecraftForge.EVENT_BUS.register(DropCatalogCache.INSTANCE);
        ContainerHighlights containers = new ContainerHighlights();
        SpawnerAlerts spawners = new SpawnerAlerts();
        MinecraftForge.EVENT_BUS.register(containers);
        MinecraftForge.EVENT_BUS.register(new TileScans(containers,spawners));
        PerformanceMonitor.register();
        MinecraftForge.EVENT_BUS.register(new MobHighlights());
        MinecraftForge.EVENT_BUS.register(new QuickActions());
        dev.rlcraftceaddons.ceqol.compat.client.OfferLedger.observeWhen(
                ()->ToolSettings.live.actions.contains(ToolSettings.Action.PREVIEW));
        MinecraftForge.EVENT_BUS.register(new EnchantOffers());
        MinecraftForge.EVENT_BUS.register(new ExtraTooltips());
        MinecraftForge.EVENT_BUS.register(spawners);
        MinecraftForge.EVENT_BUS.register(new LongTooltips());
        MinecraftForge.EVENT_BUS.register(new BaubleReroll());
    }

    // The original switches can change mid-game, including via a MaLiLib hotkey.
    static final class Owner {
        private final String mod, type, field;
        private Object option;
        private Method getter;
        private boolean checked;

        Owner(String mod, String type, String field) {
            this.mod = mod; this.type = type; this.field = field;
        }

        boolean active() { return !Boolean.FALSE.equals(probe()); }

        // Read the installed client's actual display name only when building a report.
        String setting() {
            Boolean value=probe();
            if (Boolean.FALSE.equals(value)) return "";
            if (value==null) return I18n.format("ceqol.nav.unreadable",field);
            try {
                Object label=option.getClass().getMethod("getName").invoke(option);
                if (label instanceof String && !((String)label).trim().isEmpty()) return (String)label;
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) { }
            return field;
        }

        Boolean probe() {
            if (!Loader.isModLoaded(mod)) return false;
            try {
                if (!checked) {
                    checked = true;
                    option = Class.forName(type).getField(field).get(null);
                    getter = option.getClass().getMethod("getBooleanValue");
                }
                return getter == null ? null : (Boolean)getter.invoke(option);
            } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                // With an unknown build, give the installed client priority.
                getter = null;
                return null;
            }
        }
    }

    // Vanilla paints the red 'Too Expensive!' label before this event. Only replace
    // that label. Do not change creative mode, slot contents, or the server's level cap.
    @SubscribeEvent
    public void drawCost(GuiContainerEvent.DrawForeground event) {
        GuiContainer gui = event.getGuiContainer();
        if (!ToolSettings.live.anvil || !(gui instanceof GuiRepair)
                || !(gui.inventorySlots instanceof ContainerRepair)) return;
        Minecraft mc = Minecraft.getMinecraft();
        ContainerRepair anvil = (ContainerRepair) gui.inventorySlots;
        int cost = anvil.maximumCost;
        if (cost < 40 || mc.player == null || mc.player.capabilities.isCreativeMode || DEBRIS.active()) return;
        FontRenderer font = mc.fontRenderer;
        boolean possible = anvil.getSlot(2).getHasStack();
        String text = possible ? I18n.format("container.repair.cost", cost)
                : I18n.format("ceqol.tools.capped", cost);
        int right = gui.getXSize() - 8;
        if (font.getStringWidth(text) > right - 10) text = I18n.format("ceqol.tools.short", cost);
        int left = right - Math.max(font.getStringWidth(I18n.format("container.repair.expensive")),
                font.getStringWidth(text)) - 3;
        Gui.drawRect(Math.max(5, left), 65, right + 2, 78, 0xff3b3b3b);
        font.drawStringWithShadow(text, right - font.getStringWidth(text), 67,
                possible && anvil.getSlot(2).canTakeStack(mc.player) ? 0x80ff20 : 0xff6060);
    }

    // Leave earlier event consumers (notably bite detection) and already-muted sounds alone.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onSound(PlaySoundEvent event) {
        ToolSettings settings = ToolSettings.live;
        if (!settings.mute) return;
        ISound sound = event.getResultSound();
        if (sound == null || event.getSound() instanceof SoundSample) return;
        ResourceLocation id = sound.getSoundLocation();
        if (id == null) return;
        String full = id.toString();
        synchronized (recent) {
            if (!full.equals(recent.peekFirst())) {
                recent.remove(full);
                recent.addFirst(full);
                if (recent.size() > 24) recent.removeLast();
            }
        }
        if (settings.muted(full, id.getPath())) event.setResultSound(VolumeSound.scale(sound, settings.soundVolume));
    }

    static String[] recentSounds() {
        synchronized (recent) { return recent.toArray(new String[0]); }
    }
}
