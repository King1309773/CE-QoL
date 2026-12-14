package smoke;

import codersafterdark.reskillable.api.ReskillableRegistries;
import codersafterdark.reskillable.api.data.PlayerData;
import codersafterdark.reskillable.api.data.PlayerDataHandler;
import codersafterdark.reskillable.api.data.PlayerSkillInfo;
import codersafterdark.reskillable.api.unlockable.Unlockable;
import com.charles445.simpledifficulty.api.SDCapabilities;
import com.charles445.simpledifficulty.api.thirst.IThirstCapability;
import dev.rlcraftceaddons.thirstpreview.PreviewMath;
import dev.rlcraftceaddons.thirstpreview.ThirstValueResolver;
import dev.rlcraftceaddons.thirstpreview.ThirstValues;
import dev.rlcraftceaddons.thirstpreview.client.ClientEvents;
import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.world.GameType;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;

@Mod(modid = "skillthirstsmoke", name = "CE QoL skill thirst smoke", version = "test",
        clientSideOnly = true, dependencies = "required-after:ceqol;required-after:reskillable")
public final class SkillThirstSmoke {
    private final Minecraft mc = Minecraft.getMinecraft();
    private final AtomicReference<Throwable> serverError = new AtomicReference<>();
    private final boolean expectScript = !Boolean.getBoolean("skillThirst.scriptAbsent");
    private ClientEvents preview;
    private int stage, ticks;
    private volatile int serverResult = -1;
    private volatile boolean unlocked;
    private AssertionError previewFailure;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        preview = new ClientEvents();
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || stage == 9) return;
        try {
            if (serverError.get() != null) throw new AssertionError("server fixture", serverError.get());
            if (++ticks > 600) throw new AssertionError("timeout at stage " + stage);
            step();
        } catch (Throwable e) {
            stage = 9;
            e.printStackTrace();
            System.out.println("SKILL_THIRST_SMOKE_FAILED");
            mc.shutdown();
        }
    }

    private void advance() {
        stage++;
        ticks = 0;
    }

    private void step() throws Exception {
        if (stage == 0 && (mc.currentScreen instanceof GuiMainMenu || mc.currentScreen != null
                && mc.currentScreen.getClass().getName().equals("lumien.custommainmenu.gui.GuiCustom")) && ticks > 12) {
            require(mc.gameSettings.getSoundLevel(SoundCategory.MASTER) == 0F, "isolated client was not muted");
            mc.gameSettings.pauseOnLostFocus = false;
            WorldSettings settings = new WorldSettings(874351L, GameType.SURVIVAL, false, false, WorldType.FLAT);
            settings.setGeneratorOptions("3;minecraft:bedrock;1;");
            advance();
            mc.launchIntegratedServer("skill-thirst-" + Long.toHexString(System.currentTimeMillis()),
                    "Skill thirst smoke", settings);
        } else if (stage == 1 && mc.player != null && mc.world != null && ticks > 45) {
            require(ThirstValueResolver.resolve(new ItemStack(Items.BREAD)) == null, "bread unexpectedly has base hydration");
            mc.player.setHeldItem(EnumHand.MAIN_HAND, new ItemStack(Items.BREAD));
            require(held() == null, "locked skill previews bread");
            mc.getIntegratedServer().addScheduledTask(() -> {
                try {
                    EntityPlayerMP player = mc.getIntegratedServer().getPlayerList().getPlayers().get(0);
                    Unlockable trait = ReskillableRegistries.UNLOCKABLES.getValue(new ResourceLocation("reskillable:green_thumb"));
                    require(trait != null, "skill missing");
                    PlayerData data = PlayerDataHandler.get(player);
                    PlayerSkillInfo farming = data.getSkillInfo(trait.getParentSkill());
                    require(!farming.isUnlocked(trait), "fixture skill already unlocked");
                    farming.unlock(trait, player);
                    data.saveAndSync();
                    player.getFoodStats().setFoodLevel(10);
                    player.setHeldItem(EnumHand.MAIN_HAND, new ItemStack(Items.BREAD, 2));
                    IThirstCapability thirst = SDCapabilities.getThirstData(player);
                    thirst.setThirstLevel(10);
                    thirst.setThirstExhaustion(0);
                    unlocked = true;
                } catch (Throwable failure) {
                    serverError.set(failure);
                }
            });
            advance();
        } else if (stage == 2 && unlocked && ticks > 32 && mc.player.getFoodStats().getFoodLevel() <= 10
                && mc.player.getHeldItemMainhand().getItem() == Items.BREAD) {
            try {
                ThirstValues bread = held();
                require(expectScript ? bread != null && bread.amount == 2 : bread == null,
                        "unlocked bread preview differs from pack behavior: " + (bread == null ? "absent" : bread.amount));
                if (expectScript) {
                    require(PreviewMath.restoredLevel(19, bread.amount) == 20, "preview went above full");
                    require(PreviewMath.restoredLevel(20, bread.amount) == 20, "preview changed a full bar");
                }
                ItemStack apple = new ItemStack(Items.APPLE);
                ThirstValues base = ThirstValueResolver.resolve(apple);
                require(base != null && base.amount > 0, "apple base hydration missing");
                ItemStack original = mc.player.getHeldItemMainhand();
                try {
                    mc.player.setHeldItem(EnumHand.MAIN_HAND, apple);
                    require(held().amount == base.amount + (expectScript ? 2 : 0), "apple preview did not retain base hydration");
                    require(ThirstValueResolver.resolve(apple).amount == base.amount, "base tooltip changed");
                    mc.player.setHeldItem(EnumHand.MAIN_HAND, new ItemStack(Items.POTIONITEM));
                    require(held() == null, "food skill applied to non-food");
                } finally {
                    mc.player.setHeldItem(EnumHand.MAIN_HAND, original);
                }
                System.out.println("SKILL_THIRST_PREVIEW_PASS locked=true bread=" + (bread == null ? 0 : bread.amount)
                        + " appleBase=" + base.amount + " fullBar=true");
            } catch (AssertionError failure) {
                previewFailure = failure;
            }
            mc.getIntegratedServer().addScheduledTask(() -> {
                try {
                    EntityPlayerMP player = mc.getIntegratedServer().getPlayerList().getPlayers().get(0);
                    require(player.getHeldItemMainhand().getItem() == Items.BREAD
                            && player.getHeldItemMainhand().getCount() == 2, "server bread missing");
                    require(player.canEat(false), "server cannot start eating");
                    Items.BREAD.onItemRightClick(player.world, player, EnumHand.MAIN_HAND);
                    require(player.isHandActive(), "bread right-click did not start eating");
                    // Finish the actual active stack on the server without synthesizing held mouse input.
                    Method finish = ReflectionHelper.findMethod(EntityLivingBase.class,
                            "onItemUseFinish", "func_71036_o");
                    finish.invoke(player);
                    require(player.getHeldItemMainhand().getCount() == 1, "server did not consume bread");
                    serverResult = SDCapabilities.getThirstData(player).getThirstLevel();
                } catch (Throwable failure) {
                    serverError.set(failure);
                }
            });
            advance();
        } else if (stage == 3 && serverResult >= 0) {
            require(serverResult == (expectScript ? 12 : 10), "server thirst after eating bread: " + serverResult);
            System.out.println("SKILL_THIRST_CONSUME_PASS thirst=10->" + serverResult);
            if (previewFailure != null) throw previewFailure;
            System.out.println("SKILL_THIRST_SMOKE_COMPLETE");
            stage = 9;
            mc.shutdown();
        }
    }

    private ThirstValues held() throws Exception {
        // Use the resolver shared by both actual HUD paths.
        Method tick = ClientEvents.class.getMethod("onClientTick", TickEvent.ClientTickEvent.class);
        tick.invoke(preview, new TickEvent.ClientTickEvent(TickEvent.Phase.END));
        Method method = ClientEvents.class.getDeclaredMethod("heldValues", Minecraft.class);
        method.setAccessible(true);
        return (ThirstValues) method.invoke(preview, mc);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
