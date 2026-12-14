package dev.rlcraftceaddons.ceqol.client.tools;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiEnchantment;
import net.minecraft.enchantment.*;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.inventory.ContainerEnchantment;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.client.config.GuiUtils;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import static dev.rlcraftceaddons.ceqol.client.tools.QuickActions.tr;

/** Only an integrated server can supply a complete offer. Never change its RNG or run a seed search. */
public final class EnchantOffers {
    private ContainerEnchantment container;
    private ItemStack stack=ItemStack.EMPTY;
    private int[] levels;
    private int masked, revision, retry;
    private List<List<EnchantmentData>> offers;
    private boolean drawing;

    @SubscribeEvent public void tick(TickEvent.ClientTickEvent e) {
        if (e.phase!=TickEvent.Phase.END) return;
        Minecraft mc=Minecraft.getMinecraft();
        if (!ToolSettings.live.actions.contains(ToolSettings.Action.PREVIEW)
                || !(mc.currentScreen instanceof GuiEnchantment) || mc.player==null
                || !(mc.player.openContainer instanceof ContainerEnchantment)) {
            if(container!=null) { container=null; stack=ItemStack.EMPTY; offers=null; revision++; }
            return;
        }
        ContainerEnchantment c=(ContainerEnchantment)mc.player.openContainer;
        ItemStack input=c.getSlot(0).getStack();
        if(c==container && c.xpSeed==masked && Arrays.equals(c.enchantLevels,levels)
                && ItemStack.areItemStacksEqual(input,stack) && (offers!=null || --retry>0)) return;
        container=c; stack=input.copy(); levels=c.enchantLevels.clone(); masked=c.xpSeed;
        offers=null; retry=20;
        int ticket=++revision;
        MinecraftServer server=mc.getIntegratedServer();
        if(input.isEmpty() || server==null || !mc.isSingleplayer()) return;
        UUID id=mc.player.getUniqueID();
        int window=c.windowId;
        ItemStack snapshot=stack;
        int[] expected=levels;
        server.addScheduledTask(()->{
            EntityPlayerMP player=server.getPlayerList().getPlayerByUUID(id);
            if(player==null || !(player.openContainer instanceof ContainerEnchantment)) return;
            ContainerEnchantment open=(ContainerEnchantment)player.openContainer;
            if(open.windowId!=window || !Arrays.equals(open.enchantLevels,expected)
                    || !ItemStack.areItemStacksEqual(snapshot,open.getSlot(0).getStack())) return;
            int seed=open.xpSeed;
            mc.addScheduledTask(()->{
                if(ticket!=revision || mc.player==null || mc.player.openContainer!=c || (short)(seed & -16)!=(short)masked) return;
                offers=calculate(snapshot,seed,expected);
            });
        });
    }

    static List<List<EnchantmentData>> calculate(ItemStack item,int seed,int[] levels) {
        List<List<EnchantmentData>> result=new ArrayList<>();
        for(int i=0;i<3;i++) {
            Random rng=new Random(seed+i);
            List<EnchantmentData> list=new ArrayList<>();
            if(levels[i]>0) {
                list.addAll(EnchantmentHelper.buildEnchantmentList(rng,item.copy(),levels[i],false));
                if(item.getItem()==Items.BOOK && list.size()>1) list.remove(rng.nextInt(list.size()));
            }
            result.add(list);
        }
        return result;
    }

    private int hovered(GuiEnchantment screen,int mouseX,int mouseY) {
        Minecraft mc=Minecraft.getMinecraft();
        if (container==null || mc.player==null || mc.player.openContainer!=container || stack.isEmpty()
                || !ItemStack.areItemStacksEqual(stack,container.getSlot(0).getStack())
                || !Arrays.equals(levels,container.enchantLevels) || masked!=container.xpSeed) return -1;
        int x=mouseX-screen.getGuiLeft()-60, y=mouseY-screen.getGuiTop()-14;
        return x<0 || x>=108 || y<0 || y>=57 || levels[y/19]<=0 ? -1 : y/19;
    }

    @SubscribeEvent public void suppressClue(net.minecraftforge.client.event.RenderTooltipEvent.Pre e) {
        if (drawing || container==null || !e.getStack().isEmpty() || !net.minecraft.client.gui.GuiScreen.isShiftKeyDown()) return;
        net.minecraft.client.gui.GuiScreen screen=Minecraft.getMinecraft().currentScreen;
        if (screen instanceof GuiEnchantment && hovered((GuiEnchantment)screen,e.getX(),e.getY())>=0)
            e.setCanceled(true);
    }

    @SubscribeEvent(priority=net.minecraftforge.fml.common.eventhandler.EventPriority.LOWEST)
    public void render(GuiScreenEvent.DrawScreenEvent.Post e) {
        if (container!=null && e.getGui() instanceof GuiEnchantment && net.minecraft.client.gui.GuiScreen.isShiftKeyDown())
            draw((GuiEnchantment)e.getGui(),e.getMouseX(),e.getMouseY());
    }

    private void draw(GuiEnchantment screen,int x,int y) {
        int row=hovered(screen,x,y);
        if(row<0) return;
        drawing=true;
        try {
            GuiUtils.drawHoveringText(describe(row),x,y,screen.width,screen.height,screen.width-20,Minecraft.getMinecraft().fontRenderer);
        } finally { drawing=false; }
    }

    private List<String> describe(int row) {
        Enchantment clue=Enchantment.getEnchantmentByID(container.enchantClue[row]);
        int lv=container.worldClue[row];
        List<String> lines=new ArrayList<>();
        lines.add("§e"+tr("offer",levels[row],row+1));
        if(offers!=null && clue!=null && offers.get(row).stream().anyMatch(d->d.enchantment==clue && d.enchantmentLevel==lv)) {
            for(EnchantmentData d:offers.get(row)) lines.add("§b"+d.enchantment.getTranslatedName(d.enchantmentLevel));
        } else {
            if(clue!=null) lines.add(clue.getTranslatedName(lv));
            lines.add("§7"+tr("onlyHint"));
        }
        return lines;
    }
}
