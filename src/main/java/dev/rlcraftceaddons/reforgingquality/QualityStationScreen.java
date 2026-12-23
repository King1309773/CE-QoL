package dev.rlcraftceaddons.reforgingquality;

import com.tmtravlr.qualitytools.reforging.GuiButtonReforgingStation;
import com.tmtravlr.qualitytools.reforging.GuiReforgingStation;
import com.tmtravlr.qualitytools.reforging.TileEntityReforgingStation;
import com.tmtravlr.qualitytools.config.QualityType;
import dev.rlcraftceaddons.ceqol.config.Feature;
import dev.rlcraftceaddons.ceqol.client.tools.ToolSettings;
import java.io.File;
import java.io.IOException;
import java.util.Map;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.ClickType;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.Loader;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/** Rearranges only the client view, retaining the original container and reforge packet handler. */
public final class QualityStationScreen extends GuiReforgingStation {
    private static final ResourceLocation TEXTURE=new ResourceLocation("qualitytools","textures/gui/container/reforging_station.png");
    private static final Logger LOG = LogManager.getLogger(QualityStationScreen.class);
    private static final int TARGET_NOTICE_TICKS = 40;
    private final TileEntityReforgingStation station;
    private final InventoryPlayer playerInventory;
    private final SavedReforgeTargets savedTargets = new SavedReforgeTargets(
            new File(Loader.instance().getConfigDir(), SavedReforgeTargets.FILE_NAME));
    private final QualityCandidatePreview preview = new QualityCandidatePreview(savedTargets);
    private final ReforgeTargetNotice targetNotice = new ReforgeTargetNotice();
    private final ReforgeTargetProtection protection = new ReforgeTargetProtection();
    private final SlotSnapshotCache<String> targetCache = new SlotSnapshotCache<>();
    private String confirmedTarget;
    private int targetTicks;
    private GuiButtonReforgingStation button;
    private int footerHeight;
    private int stationMouseButtons;
    private int previewMouseButtons;
    private final AutoRoll auto = new AutoRoll();
    private GuiButton autoButton;
    public int getFooterHeight() { return footerHeight; }

    QualityStationScreen(InventoryPlayer player, TileEntityReforgingStation station, Container original) {
        super(player,station);
        this.station=station;
        this.playerInventory=player;
        this.inventorySlots=original;
    }
    @Override public void initGui() {
        ySize=PanelLayout.stationHeight(height);
        // The pinned Quality Tools binary exposes its override under the runtime SRG name.
        super.func_73866_w_();
        // Keep buttons injected into the parent's initGui (including DebrisClient's real auto button).
        buttonList.removeIf(candidate -> candidate instanceof GuiButtonReforgingStation);
        button=new GuiButtonReforgingStation(0,14,40);
        buttonList.add(0,button);
        button.updatePos(guiLeft,guiTop);
        updateReforgeButton();
        for(int i=0;i<inventorySlots.inventorySlots.size();i++) {
            Slot slot=inventorySlots.getSlot(i);
            if(i<2) { slot.xPos=14;slot.yPos=i==0?20:60; }
            else {
                int index=i-2;
                slot.xPos=8+index%9*18;
                slot.yPos=index<27?ySize-82+index/9*18:ySize-24;
            }
        }
        if (ToolSettings.autoLimit()>0 && canPreview()) {
            // Never expose two auto buttons for one station. No changes to DebrisClient's settings.
            if (Loader.isModLoaded("debrisclient")) {
                try {
                    int id=Class.forName("com.github.debris.debrisclient.inventory.feat.AutoReforging")
                            .getField("BUTTON_ID").getInt(null);
                    buttonList.removeIf(b->b!=button && b.id==id);
                } catch (ReflectiveOperationException | LinkageError error) {
                    LOG.warn("Unknown DebrisClient reforge button",error);
                    positionExtraButtons();
                    preview.initInput(fontRenderer,width,height);
                    return;
                }
            }
            autoButton=addButton(new GuiButton(0x434552,0,0,116,16,auto.label()));
        }
        positionExtraButtons();
        preview.initInput(fontRenderer,width,height);
    }

    @Override public void updateScreen() {
        super.updateScreen();
        preview.tick();
        if (protection.waiting()) {
            protection.tick(inventorySlots.getSlot(1).getStack());
            updateReforgeButton();
        }
        refreshProtection();
        if(autoButton!=null) {
            auto.tick();
            autoButton.displayString=QualityCandidatePreview.ellipsize(fontRenderer,auto.label(),autoButton.width-6);
            autoButton.enabled=auto.running || (!protection.waiting() && !overlayOpen());
        }
        if (targetTicks > 0) targetTicks--;
        if (canShowTargetNotice()) {
            ItemStack equipment = inventorySlots.getSlot(0).getStack();
            if (targetTicks > 0 && !confirmedTarget.equals(ReforgeTargetNotice.qualityId(equipment))) targetTicks = 0;
            observeTargetResult(equipment, inventorySlots.getSlot(1).getStack());
        } else {
            clearTargetNotice();
        }
    }

    @Override public void onGuiClosed() {
        auto.stop("idle");
        preview.close();
        clearTargetNotice();
        protection.cancel();
        super.onGuiClosed();
    }

    private boolean canShowTargetNotice() {
        return Feature.QUALITY_TARGET_NOTICE.enabled() && mc.isSingleplayer();
    }

    private boolean canProtectTarget() {
        return Feature.QUALITY_TARGET_PROTECTION.enabled() && mc.isSingleplayer();
    }

    private void updateReforgeButton() {
        button.enabled = !protection.waiting() && station.func_174887_a_(0) > 0 && !auto.running;
    }

    private String savedTarget(ItemStack equipment) {
        return targetCache.get(equipment, SavedReforgeTargets.revision(), () -> {
            String quality = ReforgeTargetNotice.qualityId(equipment);
            if (quality.isEmpty()) return null;
            Map.Entry<String, QualityType> pool = QualityCandidates.matchingPool(equipment);
            if (pool == null) return null;
            try {
                return savedTargets.load(pool.getKey()).contains(quality) ? quality : null;
            } catch (IOException failure) {
                LOG.warn("Could not read saved reforge targets", failure);
                return null;
            }
        });
    }

    private void refreshProtection() {
        if (!protection.isOpen()) return;
        ItemStack equipment = inventorySlots.getSlot(0).getStack();
        if (!canProtectTarget() || station.func_174887_a_(0) <= 0 || savedTarget(equipment) == null) {
            protection.cancel();
        } else {
            protection.validate(equipment, inventorySlots.getSlot(1).getStack());
        }
    }

    private void clearTargetNotice() {
        targetNotice.cancel();
        confirmedTarget = null;
        targetTicks = 0;
    }

    private void observeTargetResult(ItemStack equipment, ItemStack material) {
        String result = targetNotice.poll(equipment, material);
        if (result != null) {
            confirmedTarget = result.equals(savedTarget(equipment)) ? result : null;
            targetTicks = confirmedTarget == null ? 0 : TARGET_NOTICE_TICKS;
        }
    }

    @Override protected void actionPerformed(GuiButton control) throws IOException {
        if (control==autoButton && autoButton!=null) {
            auto.click();
            autoButton.displayString=auto.label();
            return;
        }
        if (auto.running) return;
        auto.armed=false;
        if (control != button) {
            super.func_146284_a(control);
            return;
        }
        if (!control.enabled || protection.isOpen() || protection.waiting()) return;
        if (canProtectTarget()) {
            ItemStack equipment = inventorySlots.getSlot(0).getStack();
            if (savedTarget(equipment) != null) {
                protection.arm(equipment, inventorySlots.getSlot(1).getStack());
                return;
            }
        }
        reforge();
    }

    private void reforge() throws IOException {
        if (!button.enabled || protection.waiting()) return;
        ItemStack material = inventorySlots.getSlot(1).getStack();
        if (dev.rlcraftceaddons.ceqol.client.tools.ItemLocks.material(material)) return;
        if ((canProtectTarget() || autoButton!=null) && !protection.beginRequest(material)) return;
        if (canShowTargetNotice()) {
            ItemStack equipment = inventorySlots.getSlot(0).getStack();
            // If the previous packet arrived between GUI ticks, read it before tracking the next click.
            observeTargetResult(equipment, material);
            targetNotice.request(equipment, material);
        }
        super.func_146284_a(button);
        // The parent requires an enabled button while sending the original packet.
        if (protection.waiting()) button.enabled = false;
    }

    @Override protected void handleMouseClick(Slot slot, int slotId, int mouseButton, ClickType type) {
        if (auto.running) return;
        auto.armed=false;
        // A predicted inventory move must not be mistaken for server consumption.
        if (protection.waiting() && (slotId == 0 || slotId == 1 || type == ClickType.QUICK_MOVE
                || type == ClickType.QUICK_CRAFT || type == ClickType.PICKUP_ALL)) return;
        clearTargetNotice();
        protection.cancel();
        super.handleMouseClick(slot, slotId, mouseButton, type);
    }
    private void positionExtraButtons() {
        footerHeight=0;
        int leftY=84;
        int right=guiLeft+xSize-12, cursor=right;
        int bottom=guiTop+ySize-104, rowHeight=0;
        for(GuiButton extra:buttonList) {
            if(extra==button)continue;
            if(extra.width<=30 && leftY+extra.height<=ySize-98) {
                extra.x=guiLeft+8;
                extra.y=guiTop+leftY;
                leftY+=extra.height+4;
            } else {
                extra.width=Math.min(extra.width,118);
                if(cursor-extra.width<guiLeft+46 && rowHeight>0) {
                    bottom-=rowHeight+4;cursor=right;rowHeight=0;
                }
                extra.x=cursor-extra.width;
                extra.y=bottom-extra.height;
                cursor=extra.x-4;
                rowHeight=Math.max(rowHeight,extra.height);
                footerHeight=Math.max(footerHeight,guiTop+ySize-100-extra.y+4);
            }
        }
    }
    @Override protected void drawGuiContainerForegroundLayer(int mouseX,int mouseY) {
        String title=station.getDisplayName().getUnformattedText();
        if (canPreview()) {
            String label=I18n.format("reforgingquality.preview.toggle");
            int toggleRight=xSize-6;
            int toggleLeft=toggleLeft(label);
            int titleRight=toggleLeft-4;
            title=QualityCandidatePreview.ellipsize(fontRenderer,title,titleRight-6);
            fontRenderer.drawString(title,6+(titleRight-6-fontRenderer.getStringWidth(title))/2,6,0x404040);
            QualityCandidatePreview.drawControl(fontRenderer,label,toggleLeft,3,toggleRight,17,
                    toggleContains(mouseX,mouseY,label));
        } else {
            fontRenderer.drawString(title,(xSize-fontRenderer.getStringWidth(title))/2,6,0x404040);
        }
        String inventoryName = playerInventory.getDisplayName().getUnformattedText();
        int invX = ySize < 190 ? 42 : 8;
        int invY = ySize - 94;
        fontRenderer.drawString(inventoryName, invX, invY, 0x404040);
        String target = canShowTargetNotice() ? savedTarget(inventorySlots.getSlot(0).getStack()) : null;
        if (target != null) {
            int first = invX + fontRenderer.getStringWidth(inventoryName) + 6;
            String key = targetTicks > 0 && target.equals(confirmedTarget)
                    ? "reforgingquality.target_hit" : "reforgingquality.target_current";
            String label = QualityCandidatePreview.ellipsize(fontRenderer,
                    I18n.format(key, I18n.format(target)), xSize - first - 8);
            if (!label.isEmpty()) {
                int start = xSize - 8 - fontRenderer.getStringWidth(label);
                Gui.drawRect(start - 2, invY - 2, xSize - 6, invY + fontRenderer.FONT_HEIGHT + 1, 0xFFE4E9CC);
                fontRenderer.drawString(label, start, invY, 0x30520F);
            }
        }
    }

    private int toggleLeft(String label) {
        return xSize-6-Math.min(74,fontRenderer.getStringWidth(label)+10);
    }

    private boolean toggleContains(int x,int y,String label) {
        return x>=guiLeft+toggleLeft(label) && x<guiLeft+xSize-6 && y>=guiTop+3 && y<guiTop+17;
    }

    @Override public void drawScreen(int mouseX,int mouseY,float partialTicks) {
        // Keep the pinned Quality Tools draw override, including its original tooltip handling.
        boolean open=overlayOpen();
        super.func_73863_a(open?-1000:mouseX,open?-1000:mouseY,partialTicks);
        if (!open && protection.delayed() && button.isMouseOver()) {
            drawHoveringText(I18n.format("reforgingquality.awaiting_result"), mouseX, mouseY);
        }
    }

    void drawStationOverlay(int mouseX,int mouseY) {
        if (!overlayOpen() && autoButton!=null && autoButton.isMouseOver()) {
            drawHoveringText(fontRenderer.listFormattedStringToWidth(auto.hint(),Math.min(200,width-24)),mouseX,mouseY);
        }
        if (!overlayOpen()) return;
        GlStateManager.disableLighting();
        GlStateManager.disableDepth();
        try {
            if (protection.isOpen()) {
                drawProtectionPrompt(mouseX, mouseY);
            } else {
                refreshPreview();
                preview.draw(fontRenderer,width,height,mouseX,mouseY,mc.player==null?Float.NaN:mc.player.getLuck());
            }
        } finally {
            GlStateManager.enableDepth();
            GlStateManager.enableLighting();
            GlStateManager.color(1,1,1,1);
        }
    }

    private boolean overlayOpen() {
        return preview.isOpen() || protection.isOpen();
    }

    private void drawProtectionPrompt(int mouseX, int mouseY) {
        int center = width / 2;
        int half = promptHalfWidth();
        int top = height / 2 - 35;
        Gui.drawRect(0, 0, width, height, 0x90000000);
        Gui.drawRect(center - half, top, center + half, top + 72, 0xFF555555);
        Gui.drawRect(center - half + 1, top + 1, center + half - 1, top + 71, 0xFFDDDDDD);
        String target = savedTarget(inventorySlots.getSlot(0).getStack());
        if (target != null) {
            String title = I18n.format("reforgingquality.target_current", I18n.format(target));
            drawPromptLine(title, top + 9, half * 2 - 16);
        }
        drawPromptLine(I18n.format("reforgingquality.protection.warning"), top + 24, half * 2 - 16);
        int buttonY = height / 2 + 11;
        QualityCandidatePreview.drawControl(fontRenderer, I18n.format("gui.cancel"),
                center - half + 8, buttonY, center - 3, buttonY + 18,
                overProtectionButton(mouseX, mouseY, false));
        QualityCandidatePreview.drawControl(fontRenderer, I18n.format("reforgingquality.protection.continue"),
                center + 3, buttonY, center + half - 8, buttonY + 18,
                overProtectionButton(mouseX, mouseY, true));
    }

    private int promptHalfWidth() {
        return Math.max(1, Math.min(124, (width - 12) / 2));
    }

    private void drawPromptLine(String text, int y, int maxWidth) {
        String label = QualityCandidatePreview.ellipsize(fontRenderer, text, maxWidth);
        fontRenderer.drawString(label, (width - fontRenderer.getStringWidth(label)) / 2, y, 0x404040);
    }

    private boolean overProtectionButton(int x, int y, boolean proceed) {
        int center = width / 2;
        int half = promptHalfWidth();
        int buttonY = height / 2 + 11;
        int left = proceed ? center + 3 : center - half + 8;
        int right = proceed ? center + half - 8 : center - 3;
        return x >= left && x < right && y >= buttonY && y < buttonY + 18;
    }

    private void refreshPreview() {
        preview.refresh(inventorySlots.getSlot(0).getStack(),mc.gameSettings.language);
    }

    @Override protected void mouseClicked(int x,int y,int mouseButton) throws IOException {
        if (auto.running && (mouseButton!=0 || !autoButton.mousePressed(mc,x,y))) {
            mouseHandled=true;
            return;
        }
        if (auto.armed && !autoButton.mousePressed(mc,x,y)) auto.armed=false;
        int mask=1<<mouseButton;
        if (protection.isOpen()) {
            previewMouseButtons|=mask;
            mouseHandled=true;
            if (mouseButton != 0) return;
            refreshProtection();
            if (overProtectionButton(x, y, false)) {
                protection.cancel();
            } else if (overProtectionButton(x, y, true)
                    && protection.confirm(inventorySlots.getSlot(0).getStack(), inventorySlots.getSlot(1).getStack())) {
                reforge();
            }
        } else if (preview.isOpen()) {
            previewMouseButtons|=mask;
            mouseHandled=true;
            if (mouseButton==0) {
                refreshPreview();
                preview.click(fontRenderer,width,height,x,y);
            }
        } else if (mouseButton==0 && canPreview()
                && toggleContains(x,y,I18n.format("reforgingquality.preview.toggle"))) {
            previewMouseButtons|=mask;
            mouseHandled=true;
            // Let an existing inventory gesture release before opening the overlay.
            if (stationMouseButtons==0) preview.open();
        } else {
            stationMouseButtons|=mask;
            super.mouseClicked(x,y,mouseButton);
        }
    }

    /** One click arms a bounded batch. The second click confirms the same inputs and target set. */
    private final class AutoRoll {
        private final java.util.Set<String> wanted=new java.util.LinkedHashSet<>();
        private boolean armed,running,pending;
        private int count,limit,cooldown,age;
        private long revision;
        private ItemStack initial,material;
        private String state="idle";

        String label() {
            return I18n.format("ceqol.tools.roll."+(running?"stop":armed?"confirm":state),count,limit);
        }

        String hint() {
            if (armed || running) {
                java.util.List<String> names=new java.util.ArrayList<>();
                for(String id:wanted) names.add(I18n.format(id));
                return I18n.format("ceqol.tools.roll.goal",String.join(", ",names),limit);
            }
            return I18n.format("ceqol.tools.roll.tip",ToolSettings.autoLimit());
        }

        void stop(String reason) {
            running=armed=pending=false;
            state=reason;
            if(button!=null && autoButton!=null) updateReforgeButton();
        }

        void click() {
            if(running) { stop("stopped"); return; }
            if(protection.waiting() || overlayOpen() || !canPreview() || ToolSettings.autoLimit()==0) return;
            ItemStack item=inventorySlots.getSlot(0).getStack(), mat=inventorySlots.getSlot(1).getStack();
            if(item.isEmpty() || mat.isEmpty() || !button.enabled || !playerInventory.getItemStack().isEmpty()) {
                stop("inputs"); return;
            }
            if(!armed) {
                QualityCandidates candidates=QualityCandidates.read(item);
                wanted.clear();
                try {
                    if(candidates.poolId!=null) wanted.addAll(savedTargets.load(candidates.poolId));
                } catch(IOException ex) { LOG.warn("Cannot load automatic reforge targets",ex); }
                java.util.Set<String> available=new java.util.HashSet<>();
                for(QualityInfo q:candidates.entries) if(q.source!=null) available.add(q.source.name);
                wanted.retainAll(available);
                if(wanted.isEmpty()) { stop("noGoal"); return; }
                if(wanted.contains(ReforgeTargetNotice.qualityId(item))) { stop("already"); return; }
                initial=item.copy();
                material=mat.copy();
                revision=SavedReforgeTargets.revision();
                limit=Math.min(ToolSettings.autoLimit(),mat.getCount());
                count=age=0;
                armed=true;
                return;
            }
            if(!unchanged(item,mat)) { stop("changed"); return; }
            armed=false;
            running=true;
            cooldown=2;
            updateReforgeButton();
        }

        private boolean unchanged(ItemStack item,ItemStack mat) {
            return revision==SavedReforgeTargets.revision() && ItemStack.areItemStacksEqual(initial,item)
                    && ItemStack.areItemStacksEqual(material,mat);
        }

        void tick() {
            if(!running && !armed) return;
            ItemStack item=inventorySlots.getSlot(0).getStack(),mat=inventorySlots.getSlot(1).getStack();
            if(armed) {
                if(++age>160 || !unchanged(item,mat)) stop("idle");
                return;
            }
            if(mc.currentScreen!=QualityStationScreen.this || mc.player==null || !mc.player.isEntityAlive()
                    || mc.player.openContainer!=inventorySlots || !canPreview() || ToolSettings.autoLimit()==0
                    || !playerInventory.getItemStack().isEmpty() || revision!=SavedReforgeTargets.revision()
                    || !ReforgeTargetNotice.sameEquipment(initial,item)) { stop("changed"); return; }
            if(protection.waiting()) {
                if(protection.delayed()) stop("timeout");
                return;
            }
            if(pending) {
                ItemStack expected=material.copy();
                expected.shrink(1);
                if(!ItemStack.areItemStacksEqual(expected,mat)) { stop("changed"); return; }
                count++;
                pending=false;
                cooldown=4;
                initial=item.copy();
                material=mat.copy();
            }
            if(wanted.contains(ReforgeTargetNotice.qualityId(item))) { stop("hit"); return; }
            if(count>=limit) { stop("limit"); return; }
            if(!unchanged(item,mat)) { stop("changed"); return; }
            if(--cooldown>0) return;
            if(mat.isEmpty() || station.func_174887_a_(0)<=0) { stop("inputs"); return; }
            try {
                button.enabled=true;
                reforge();
                pending=protection.waiting();
                if(!pending) stop("stopped");
            } catch(IOException ex) {
                LOG.warn("Could not request reforge",ex);
                stop("stopped");
            } finally { updateReforgeButton(); }
        }
    }

    private boolean canPreview() {
        return Feature.QUALITY_PREVIEW.enabled() && mc.isSingleplayer();
    }

    @Override protected void mouseReleased(int x,int y,int mouseButton) {
        int mask=1<<mouseButton;
        stationMouseButtons&=~mask;
        if (overlayOpen() || (previewMouseButtons&mask)!=0) {
            previewMouseButtons&=~mask;
            mouseHandled=true;
        } else {
            super.mouseReleased(x,y,mouseButton);
        }
    }

    @Override protected void mouseClickMove(int x,int y,int mouseButton,long elapsed) {
        if (overlayOpen() || (previewMouseButtons&(1<<mouseButton))!=0) {
            mouseHandled=true;
        } else {
            super.mouseClickMove(x,y,mouseButton,elapsed);
        }
    }

    @Override public void handleInput() throws IOException {
        // HEI handles mouse events in Forge's Pre event. Consume the modal's input before
        // that dispatch, then resume Forge's original event loop when the station is active.
        if (Mouse.isCreated()) {
            while ((overlayOpen() || previewMouseButtons!=0) && Mouse.next()) handleMouseInput();
        }
        if (Keyboard.isCreated()) {
            while (overlayOpen() && Keyboard.next()) handleKeyboardInput();
        }
        if (!overlayOpen()) super.handleInput();
    }

    @Override public void handleMouseInput() throws IOException {
        boolean open=overlayOpen();
        super.handleMouseInput();
        if (!open && !overlayOpen()) return;

        // Forge's Post event would otherwise deliver this input to other container controls.
        mouseHandled=true;
        int wheel=Mouse.getEventDWheel();
        if (wheel!=0 && preview.isOpen()) {
            int x=Mouse.getEventX()*width/mc.displayWidth;
            int y=height-Mouse.getEventY()*height/mc.displayHeight-1;
            refreshPreview();
            preview.scroll(fontRenderer,width,height,x,y,wheel);
        }
    }

    @Override public void handleKeyboardInput() throws IOException {
        if (!overlayOpen()) {
            super.handleKeyboardInput();
            return;
        }
        keyHandled=true;
        int key = Keyboard.getEventKey();
        char character = Keyboard.getEventCharacter();
        if (Keyboard.getEventKeyState() || (key == Keyboard.KEY_NONE && character >= ' ')) keyTyped(character,key);
    }

    @Override protected void keyTyped(char character,int key) throws IOException {
        if (auto.running) {
            if(key==Keyboard.KEY_ESCAPE || key==mc.gameSettings.keyBindInventory.getKeyCode()) auto.stop("stopped");
            keyHandled=true;
            return;
        }
        auto.armed=false;
        if (protection.isOpen()) {
            keyHandled=true;
            if (key==Keyboard.KEY_ESCAPE) protection.cancel();
            return;
        }
        if (!preview.isOpen()) {
            super.keyTyped(character,key);
            return;
        }
        keyHandled=true;
        if (key==Keyboard.KEY_ESCAPE) {
            preview.back();
            return;
        }
        refreshPreview();
        if (preview.typeInput(character,key)) return;
        if (key==Keyboard.KEY_UP || key==Keyboard.KEY_DOWN) {
            preview.step(key==Keyboard.KEY_UP?-1:1);
        } else if (key==Keyboard.KEY_SPACE) {
            preview.toggleSelectedTarget();
        }
    }
    @Override protected void drawGuiContainerBackgroundLayer(float partialTicks,int mouseX,int mouseY) {
        int x=guiLeft,y=guiTop;
        Gui.drawRect(x,y,x+xSize,y+ySize,0xFF161616);
        Gui.drawRect(x+1,y+1,x+xSize-1,y+ySize-1,0xFF555555);
        Gui.drawRect(x+2,y+2,x+xSize-2,y+ySize-2,0xFFC6C6C6);
        Gui.drawRect(x+2,y+2,x+xSize-2,y+3,0xFFFFFFFF);
        Gui.drawRect(x+2,y+2,x+3,y+ySize-2,0xFFFFFFFF);
        GlStateManager.color(1,1,1,1);
        mc.getTextureManager().bindTexture(TEXTURE);
        for(Slot slot:inventorySlots.inventorySlots) {
            drawTexturedModalRect(x+slot.xPos-1,y+slot.yPos-1,7,83,18,18);
        }
        updateReforgeButton();
        button.updatePos(x,y);
    }
}
