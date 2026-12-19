package smoke;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.*;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.item.ItemStack;
import net.minecraft.init.Items;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.fml.client.config.GuiUtils;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import dev.rlcraftceaddons.ceqol.CEQoL;
import dev.rlcraftceaddons.ceqol.client.*;
import dev.rlcraftceaddons.ceqol.config.ConfigFileStore;
import dev.rlcraftceaddons.ceqol.config.Feature;
import dev.rlcraftceaddons.ceqol.config.FeatureConfig;
import dev.rlcraftceaddons.ceqol.presets.*;
import dev.rlcraftceaddons.sdtemperaturehud.client.HudSettings;
import dev.rlcraftceaddons.sdtemperaturehud.client.TemperatureHudRenderer;
import dev.rlcraftceaddons.sdtemperaturehud.client.config.ThemeColorField;
import dev.rlcraftceaddons.sdtemperaturehud.client.layout.*;
import dev.rlcraftceaddons.sdtemperaturehud.config.HudConfig;
import dev.rlcraftceaddons.sdtemperaturehud.temperature.*;
import com.northwestwind.forgeautofish.AutoFishSettings;
import org.lwjgl.input.Keyboard;
@Mod(modid="ceqolsmoke", name="Isolated CE QoL Integration Smoke", version="test", clientSideOnly=true, dependencies="required-after:simpledifficulty;required-after:refinedstorage;after:ceqol")
public final class TooltipSmoke {
  private boolean opened;
  @Mod.EventHandler public void init(FMLInitializationEvent event) { MinecraftForge.EVENT_BUS.register(this); }
  @SubscribeEvent public void open(GuiOpenEvent event) { if (!opened && event.getGui() instanceof GuiMainMenu) { opened=true; event.setGui(Boolean.getBoolean("smoke.restartCheck")?new HudRestartScreen():new SmokeScreen()); } }
  @SubscribeEvent(priority=EventPriority.LOWEST) public void post(RenderTooltipEvent.PostText e) { System.out.println("SMOKE_POST case="+SmokeScreen.index+" stackEmpty="+e.getStack().isEmpty()+" rows="+e.getLines().size()+" height="+e.getHeight()+" xy="+e.getX()+","+e.getY()); }
  @SubscribeEvent public void renderTick(net.minecraftforge.fml.common.gameevent.TickEvent.RenderTickEvent event) { if(event.phase==net.minecraftforge.fml.common.gameevent.TickEvent.Phase.END) {GuiDrive.tick();HudChecks.tick();} }
  public static final class SmokeScreen extends GuiScreen {
    static int index; static final List<String> configComments=new ArrayList<String>();
    int frames; boolean assertionsDone;
    String[] names={"rs-icons-only-apple-footer", "rs-icons-only-melon-footer", "rs-icons-only-apple-no-footer", "rs-icons-only-melon-no-footer", "forge-list-only-icons-only-apple", "forge-list-only-icons-only-melon", "rs-icons-only-narrow-wrapped-apple", "rs-icons-only-narrow-wrapped-melon", "forge-icons-only-zero", "forge-icons-only-negative3", "forge-icons-only-large40"};
    public void drawScreen(int mx,int my,float partial) {
      try {
        if (Boolean.getBoolean("smoke.checkToolsOnly")) {
          mc.displayGuiScreen(new dev.rlcraftceaddons.ceqol.client.CEQoLConfigScreen(new GuiMainMenu()));
          GuiDrive.active=true; GuiDrive.stage=3; GuiDrive.frames=0;
          return;
        }
        if (!assertionsDone) { verifySingleMod(); verifyAutoFishBinding(); verifyLegacyConfigs(); verifyQualityConstructor(); verifyGeneratedVariants(); assertionsDone=true; }
        drawRect(0,0,width,height,0xff18232d);
        drawString(fontRenderer,"CE QoL: actual merged client integration smoke",16,16,0xffffff);
        drawString(fontRenderer,names[index],16,35,0x70d3ff);
        drawString(fontRenderer,"No world loaded | fake offline identity | vanilla food",16,height-22,0x9aabbc);
        ItemStack stack=new ItemStack(index>=8 ? new net.minecraft.item.Item[]{Items.BREAD,Items.CARROT,Items.POTATO}[index-8] : (index % 2)==0 ? Items.APPLE : Items.MELON);
        List<String> lines=new ArrayList<String>(stack.getTooltip(null,ITooltipFlag.TooltipFlags.NORMAL));
        int amount=index>=8 ? new int[]{0,-3,40}[index-8] : (index%2)==0 ? 1 : 3;
        Integer decoded=snapshot(lines);
        int pointsRows=pointsRows(lines,amount);
        if(decoded==null || decoded.intValue()!=amount || pointsRows!=0) throw new AssertionError("SMOKE_ICON_ASSERT case="+index+" expected="+amount+" decoded="+decoded+" pointsRows="+pointsRows);
        if(frames==0) System.out.println("SMOKE_ICON_PASS case="+index+" amount="+amount+" pointsRows="+pointsRows);
        if (index<4 || (index>=6 && index<8)) {
          java.lang.reflect.Method m=Class.forName("com.raoulvdberge.refinedstorage.util.RenderUtils").getMethod("drawTooltipWithSmallText",List.class,List.class,boolean.class,ItemStack.class,int.class,int.class,int.class,int.class,FontRenderer.class);
          m.invoke(null,lines,Arrays.asList("RS small footer one","RS small footer two"),index<2 || index>=6,stack,index>=6 ? 20 : 65,110,index>=6 ? (mc.gameSettings.language.equals("zh_cn")?128:44) : width,height,fontRenderer);
        } else { GuiUtils.drawHoveringText(ItemStack.EMPTY,new ArrayList<String>(lines),65,110,width,height,-1,fontRenderer); }
        if (++frames>=12) {
          org.lwjgl.opengl.GL11.glFinish();
          File out=new File(System.getProperty("smoke.captures"),names[index]+".png");
          ImageIO.write(ScreenShotHelper.createScreenshot(mc.displayWidth,mc.displayHeight,mc.getFramebuffer()),"png",out);
          System.out.println("SMOKE_CAPTURE "+names[index]+" "+out.getAbsolutePath()+" rows="+lines.size()+" worldNull="+(mc.world==null));
          frames=0; if (++index>=names.length) { System.out.println("SMOKE_TOOLTIPS_COMPLETE eleven cases"); GuiDrive.start(); }
        }
      } catch (Throwable error) { error.printStackTrace(); System.out.println("SMOKE_FAILED"); mc.shutdown(); }
    }
    private static void verifySingleMod() {
      java.util.Map<String,net.minecraftforge.fml.common.ModContainer> mods=net.minecraftforge.fml.common.Loader.instance().getIndexedModList();
      java.util.List<String> old=new java.util.ArrayList<String>();
      for(String id:new String[]{"reforgingquality","visualcontrols","sdtemperaturehud","thirstpreview","forgeautofish"}) if(mods.containsKey(id)) old.add(id);
      long count=net.minecraftforge.fml.common.Loader.instance().getModList().stream().filter(m -> "ceqol".equals(m.getModId())).count();
      if(count!=1 || !old.isEmpty()) throw new AssertionError("SMOKE_SINGLE_MOD_ASSERT ceqolCount="+count+" oldIds="+old);
      System.out.println("SMOKE_SINGLE_MOD_PASS ceqolCount="+count+" oldIds="+old);
      String gui=mods.get("ceqol").getGuiClassName();
      if(!"dev.rlcraftceaddons.ceqol.client.CEQoLGuiFactory".equals(gui))throw new AssertionError("Registered ceqol GUI factory mismatch: "+gui);
      System.out.println("SMOKE_REGISTERED_GUI_FACTORY_PASS "+gui);
    }
    private static void verifyAutoFishBinding() throws Exception {
      List<net.minecraft.client.settings.KeyBinding> found=new ArrayList<net.minecraft.client.settings.KeyBinding>();
      for(net.minecraft.client.settings.KeyBinding binding:Minecraft.getMinecraft().gameSettings.keyBindings) if("key.categories.forgeautofish".equals(binding.getKeyCategory())) found.add(binding);
      if(found.size()!=1) throw new AssertionError("SMOKE_AUTOFISH_BINDING_ASSERT count="+found.size()+" expected=1 standaloneMod="+net.minecraftforge.fml.common.Loader.isModLoaded("forgeautofish"));
      net.minecraft.client.settings.KeyBinding binding=found.get(0);
      String localized=I18n.format("key.forgeautofish.autofish");
      String legacy=new net.minecraft.util.text.TextComponentTranslation("key.forgeautofish.autofish").getFormattedText();
      if(binding.getKeyCodeDefault()!=43 || binding.getKeyCode()!=43 || !binding.getKeyDescription().equals(legacy) || !localized.equals(TextFormatting.getTextWithoutFormattingCodes(binding.getKeyDescription())) || localized.equals("key.forgeautofish.autofish")) throw new AssertionError("SMOKE_AUTOFISH_BINDING_ASSERT code="+binding.getKeyCode()+" default="+binding.getKeyCodeDefault()+" description="+binding.getKeyDescription()+" localized="+localized);
      System.out.println("SMOKE_AUTOFISH_BINDING_PASS count=1 default=43 current="+binding.getKeyCode()+" category="+binding.getKeyCategory()+" description="+localized);
      Object registered=Class.forName("com.northwestwind.forgeautofish.keybind.KeyBinds").getField("autofish").get(null);
      if(registered!=binding)throw new AssertionError("AutoFish static key does not match registered binding");
      Class<?> handlerClass=Class.forName("com.northwestwind.forgeautofish.handler.AutoFishHandler");
      java.lang.reflect.Field listenersField=net.minecraftforge.fml.common.eventhandler.EventBus.class.getDeclaredField("listeners");listenersField.setAccessible(true);
      Map<?,?> listeners=(Map<?,?>)listenersField.get(MinecraftForge.EVENT_BUS);int handlers=0;
      for(Object owner:listeners.keySet())if(owner!=null && owner.getClass()==handlerClass)handlers++;
      if(handlers!=1)throw new AssertionError("SMOKE_AUTOFISH_HANDLER_ASSERT registeredHandlers="+handlers);
      Object handler=handlerClass.getConstructor().newInstance();java.lang.reflect.Field enabled=handlerClass.getDeclaredField("autofishenabled");enabled.setAccessible(true);
      Minecraft mc=Minecraft.getMinecraft();if(mc.player!=null || mc.world!=null)throw new AssertionError("AutoFish probe must remain at menu");
      enabled.setBoolean(handler,true);handlerClass.getMethod("onKeyInput",net.minecraftforge.fml.common.gameevent.InputEvent.KeyInputEvent.class).invoke(handler,new net.minecraftforge.fml.common.gameevent.InputEvent.KeyInputEvent());
      net.minecraft.client.audio.ISound sound=net.minecraft.client.audio.PositionedSoundRecord.getMasterRecord(net.minecraft.init.SoundEvents.ENTITY_BOBBER_SPLASH,1.0F);
      net.minecraftforge.client.event.sound.PlaySoundEvent soundEvent=new net.minecraftforge.client.event.sound.PlaySoundEvent(null,sound);
      enabled.setBoolean(handler,true);handlerClass.getMethod("onSound",net.minecraftforge.client.event.sound.PlaySoundEvent.class).invoke(handler,soundEvent);
      if(soundEvent.getResultSound()!=sound)throw new AssertionError("AutoFish replaced the observed splash sound");
      for(net.minecraftforge.fml.common.gameevent.TickEvent.Phase phase:net.minecraftforge.fml.common.gameevent.TickEvent.Phase.values()) {
        enabled.setBoolean(handler,true);handlerClass.getMethod("onPlayerTick",net.minecraftforge.fml.common.gameevent.TickEvent.PlayerTickEvent.class).invoke(handler,new net.minecraftforge.fml.common.gameevent.TickEvent.PlayerTickEvent(phase,null));
      }
      System.out.println("SMOKE_AUTOFISH_HANDLER_PASS registeredHandlers=1 nullWorldKeySoundTickSafe=true soundUnchanged=true");
    }
    private static void verifyLegacyConfigs() throws Exception {
      Class<?> temp=Class.forName("dev.rlcraftceaddons.sdtemperaturehud.config.HudConfig");
      double scale=temp.getField("scale").getDouble(null);
      int alpha=temp.getField("backgroundAlpha").getInt(null);
      Class<?> thirst=Class.forName("dev.rlcraftceaddons.thirstpreview.ThirstPreviewConfig");
      boolean tooltip=thirst.getField("showTooltip").getBoolean(null);
      boolean hud=thirst.getField("showHud").getBoolean(null);
      boolean details=thirst.getField("showDetailsWithShift").getBoolean(null);
      if(Math.abs(scale-1.25)>0.00001 || alpha!=173 || !tooltip || hud || details) throw new AssertionError("SMOKE_CONFIG_ASSERT scale="+scale+" alpha="+alpha+" tooltip="+tooltip+" hud="+hud+" shiftGate="+details);
      System.out.println("SMOKE_CONFIG_PASS scale="+scale+" alpha="+alpha+" tooltip="+tooltip+" hud="+hud+" shiftGate="+details);
      for(String line:java.nio.file.Files.readAllLines(new File(Minecraft.getMinecraft().gameDir,"config/thirstpreview.cfg").toPath(),java.nio.charset.StandardCharsets.UTF_8)) if(line.trim().startsWith("#") && !line.trim().equals("# Configuration file")) configComments.add(line.trim());
      if(configComments.stream().noneMatch(line -> line.contains("Preview held"))) throw new AssertionError("No owned comment available after load to test save");
      System.out.println("SMOKE_CONFIG_COMMENTS_CAPTURE afterLoadCount="+configComments.size()+" comments="+configComments);
      thirst.getField("showDetailsWithShift").setBoolean(null,true);
    }
    private static void verifyQualityConstructor() throws Exception {
      Class<?> tileClass=Class.forName("com.tmtravlr.qualitytools.reforging.TileEntityReforgingStation");
      Object tile=tileClass.getConstructor().newInstance();
      net.minecraft.entity.player.InventoryPlayer inventory=new net.minecraft.entity.player.InventoryPlayer(null);
      net.minecraft.client.gui.inventory.GuiContainer original=(net.minecraft.client.gui.inventory.GuiContainer)Class.forName("com.tmtravlr.qualitytools.reforging.GuiReforgingStation").getConstructor(net.minecraft.entity.player.InventoryPlayer.class,tileClass).newInstance(inventory,tile);
      java.lang.reflect.Constructor<?> constructor=Class.forName("dev.rlcraftceaddons.reforgingquality.QualityStationScreen").getDeclaredConstructor(net.minecraft.entity.player.InventoryPlayer.class,tileClass,net.minecraft.inventory.Container.class);
      constructor.setAccessible(true);
      net.minecraft.client.gui.inventory.GuiContainer patched=(net.minecraft.client.gui.inventory.GuiContainer)constructor.newInstance(inventory,tile,original.inventorySlots);
      if(patched.inventorySlots!=original.inventorySlots || patched.inventorySlots.inventorySlots.size()!=38 || patched.inventorySlots.getSlot(0).inventory!=tile) throw new AssertionError("SMOKE_QUALITY_ASSERT");
      System.out.println("SMOKE_QUALITY_PASS actualQualityTools="+net.minecraftforge.fml.common.Loader.isModLoaded("qualitytools")+" retainedContainer=true slots="+patched.inventorySlots.inventorySlots.size()+" worldNull="+(Minecraft.getMinecraft().world==null)+" initNotCalled=true");
    }
    private static Integer snapshot(List<String> lines) throws Exception {
      return (Integer)Class.forName("dev.rlcraftceaddons.thirstpreview.client.TooltipHydrationSnapshot").getMethod("decode",List.class).invoke(null,lines);
    }
    private static int pointsRows(List<String> lines,int amount) {
      int points=0;
      String expected=I18n.format("thirstpreview.tooltip.points",Integer.toString(amount));
      for(String raw:lines) if(expected.equals(TextFormatting.getTextWithoutFormattingCodes(raw))) points++;
      return points;
    }
    private void verifyGeneratedVariants() throws Exception {
      java.lang.reflect.Field gate=Class.forName("dev.rlcraftceaddons.thirstpreview.ThirstPreviewConfig").getField("showDetailsWithShift");
      boolean original=gate.getBoolean(null);
      net.minecraft.item.Item[] foods={Items.APPLE,Items.MELON,Items.BREAD,Items.CARROT,Items.POTATO};
      int[] amounts={1,3,0,-3,40};
      String[] sats={"0.5","1.5","0.5","0.5","0.5"};
      String[] risks={"0","0","25","25","25"};
      try {
        if(GuiScreen.isShiftKeyDown()) throw new AssertionError("SMOKE physical Shift is down");
        for(int i=0;i<foods.length;i++) for(boolean details:new boolean[]{false,true}) {
          gate.setBoolean(null,!details);
          List<String> lines=new ArrayList<String>(new ItemStack(foods[i]).getTooltip(null,ITooltipFlag.TooltipFlags.NORMAL));
          Integer decoded=snapshot(lines);
          int markerRows=0,sat=0,risk=0,points=pointsRows(lines,amounts[i]);
          for(String raw:lines) {
            String line=TextFormatting.getTextWithoutFormattingCodes(raw);
            if(raw.contains("\u00a70\u00a71\u00a72\u00a73\u00a7b")) markerRows++;
            if(line.equals(I18n.format("thirstpreview.tooltip.saturation",sats[i]))) sat++;
            if(line.equals(I18n.format("thirstpreview.tooltip.dirty_chance",risks[i]))) risk++;
            if(line.contains("drops") || line.contains("补水：")) throw new AssertionError("SMOKE_VARIANT legacy drops/prefix row: "+line);
          }
          if(decoded==null || decoded.intValue()!=amounts[i] || markerRows!=1 || points!=0 || sat!=(details?1:0) || risk!=(details?1:0) || lines.size()!=(details?4:2)) throw new AssertionError("SMOKE_ICON_ASSERT amount="+amounts[i]+" details="+details+" decoded="+decoded+" markerRows="+markerRows+" pointsRows="+points+" saturationRows="+sat+" riskRows="+risk+" rows="+lines.size());
          System.out.println("SMOKE_VARIANT_PASS amount="+amounts[i]+" details="+details+" markerRows="+markerRows+" pointsRows="+points+" saturationRows="+sat+" riskRows="+risk+" rows="+lines.size());
        }
      } finally {gate.setBoolean(null,original);}
    }
    public boolean doesGuiPauseGame(){return false;}
  }
  public static final class GuiDrive {
    private static byte[] presetOptions;
    private static JsonObject expectedPresetUndo, afterManualColors;
    private static final String PRESET_COLOR="#115599", BEFORE_PRESET_COLOR="#335577";
    private static final String MANUAL_CHANGED_COLOR="#224466", MANUAL_UNCHANGED_COLOR="#446688";
    private static boolean active;
    private static int stage,frames;
    private static final int TEMP_BUTTON=1;
    static void start() { try { Class.forName("dev.rlcraftceaddons.thirstpreview.ThirstPreviewConfig").getField("showDetailsWithShift").setBoolean(null,false); } catch(Exception error){throw new RuntimeException(error);} active=true; stage=1;frames=0; Minecraft mc=Minecraft.getMinecraft(); mc.displayGuiScreen(new GuiControls(new GuiMainMenu(),mc.gameSettings)); }
    @SuppressWarnings("unchecked") static List<GuiButton> buttons(GuiScreen screen) throws Exception {
      java.lang.reflect.Field field=net.minecraftforge.fml.relauncher.ReflectionHelper.findField(GuiScreen.class,"buttonList","field_146292_n");
      field.setAccessible(true); return (List<GuiButton>)field.get(screen);
    }
    static void capture(String name) throws Exception {
      capture(name, 0, 0);
    }
    static void capture(String name, int x, int y) throws Exception {
      Minecraft mc=Minecraft.getMinecraft();if(mc.currentScreen!=null)mc.currentScreen.drawScreen(x,y,0);org.lwjgl.opengl.GL11.glFinish();
      File out=new File(System.getProperty("smoke.captures"),name+".png");
      ImageIO.write(ScreenShotHelper.createScreenshot(mc.displayWidth,mc.displayHeight,mc.getFramebuffer()),"png",out);
      System.out.println("SMOKE_GUI_CAPTURE "+name+" class="+mc.currentScreen.getClass().getName()+" worldNull="+(mc.world==null));
    }
    private static void action(GuiScreen screen,GuiButton button,List<GuiButton> buttons) throws Exception {
      net.minecraftforge.client.event.GuiScreenEvent.ActionPerformedEvent.Pre event=new net.minecraftforge.client.event.GuiScreenEvent.ActionPerformedEvent.Pre(screen,button,buttons);
      boolean canceled=MinecraftForge.EVENT_BUS.post(event);
      if(!canceled) {
        java.lang.reflect.Method method=null;
        for(Class<?> type=screen.getClass();type!=null && method==null;type=type.getSuperclass()) try{method=type.getDeclaredMethod("actionPerformed",GuiButton.class);}catch(NoSuchMethodException ignored){try{method=type.getDeclaredMethod("func_146284_a",GuiButton.class);}catch(NoSuchMethodException alsoIgnored){}}
        if(method==null) throw new AssertionError("No GUI action method"); method.setAccessible(true);method.invoke(screen,button);
      }
    }
    static void tick() {
      if(!active || ++frames<12) return;
      try {
        Minecraft mc=Minecraft.getMinecraft();GuiScreen screen=mc.currentScreen;
        if(stage==1) {
          if(!(screen instanceof GuiControls)) throw new AssertionError("Controls not shown");
          List<GuiButton> list=buttons(screen);GuiButton entry=null;
          for(GuiButton button:list) if(button.getClass().getName().equals("dev.rlcraftceaddons.visualcontrols.client.ControlsEntry$EntryButton")) { if(entry!=null)throw new AssertionError("Duplicate visual entry");entry=button; }
          if(entry==null)throw new AssertionError("Missing visual controls entry");
          capture("controls-entry");action(screen,entry,list);
          if(!mc.currentScreen.getClass().getName().equals("dev.rlcraftceaddons.visualcontrols.client.VisualControlsScreen"))throw new AssertionError("Entry did not open VisualControlsScreen");
          System.out.println("SMOKE_CONTROLS_ENTRY_PASS id="+entry.id);stage=2;
        } else if(stage==2) {
          java.lang.reflect.Field indexField=screen.getClass().getDeclaredField("index");indexField.setAccessible(true);Object oldIndex=indexField.get(screen);
          try {
            Class<?> indexClass=oldIndex.getClass();
            net.minecraft.client.settings.KeyBinding[] sample={new CountingBinding("smoke.one",19),new CountingBinding("smoke.two",20)};
            Object sampleIndex=indexClass.getConstructor(net.minecraft.client.settings.KeyBinding[].class,java.util.function.Function.class)
              .newInstance(sample,(java.util.function.Function<String,String>)(value->value));
            int count=CountingBinding.calls;if(count==0)throw new AssertionError("Conflict probe did not execute");
            indexField.set(screen,sampleIndex);java.lang.reflect.Method refresh=screen.getClass().getDeclaredMethod("refresh");refresh.setAccessible(true);
            for(int i=0;i<10;i++)refresh.invoke(screen);
            if(CountingBinding.calls!=count)throw new AssertionError("Filtering rebuilt conflict graph");
            System.out.println("SMOKE_SEARCH_PERFORMANCE_PASS repeatedFilters=10 conflictCalls=0");
          }finally{indexField.set(screen,oldIndex);java.lang.reflect.Method refresh=screen.getClass().getDeclaredMethod("refresh");refresh.setAccessible(true);refresh.invoke(screen);}
          for(String name:new String[]{"index","editor"}) {java.lang.reflect.Field field=screen.getClass().getDeclaredField(name);field.setAccessible(true);if(field.get(screen)==null)throw new AssertionError("Visual editor not initialized: "+name);}
          if (Boolean.getBoolean("smoke.expectConfigButtons")) assertStyledButtons(screen);
          capture("visual-controls-editor");
          net.minecraftforge.fml.client.IModGuiFactory factory=(net.minecraftforge.fml.client.IModGuiFactory)Class.forName("dev.rlcraftceaddons.ceqol.client.CEQoLGuiFactory").getConstructor().newInstance();
          factory.initialize(mc);if(!factory.hasConfigGui())throw new AssertionError("No ceqol config GUI");
          GuiScreen center=factory.createConfigGui(new GuiMainMenu());mc.displayGuiScreen(center);
          if(!center.getClass().getName().equals("dev.rlcraftceaddons.ceqol.client.CEQoLConfigScreen"))throw new AssertionError("Wrong ceqol config GUI");
          System.out.println("SMOKE_VISUAL_EDITOR_PASS initialized=true");stage=3;
        } else if(stage==3) {
          capture("ceqol-config-center");
          if (Boolean.getBoolean("smoke.checkToolsOnly")) {
            checkTools(mc,screen);
            querySettings(screen,"分类显示");
            click(screen,settingsResults(screen).get(0).id);
            if (!((Boolean)HudChecks.field(mc.currentScreen,"performance"))) throw new AssertionError("performance search");
            click(mc.currentScreen,68);
            if (!mc.currentScreen.getClass().getSimpleName().equals("MobDisplayScreen"))throw new AssertionError("category UI");
            System.out.println("SMOKE_COMPLETE type settings and tools");
            active=false;mc.shutdown();return;
          }
          if (Boolean.getBoolean("smoke.expectConfigHome")) {
            checkConfigHome(mc, screen);
            if (Boolean.getBoolean("smoke.expectSettingsOnboarding")) {
              checkSettingsOnboarding(mc, screen);
              if (Boolean.getBoolean("smoke.settingsOnboardingOnly")) {
                active = false;
                mc.shutdown();
                return;
              }
            }
            if (Boolean.getBoolean("smoke.expectPersonalBackup")) PersonalBackupSmoke.check(mc, screen);
            if (Boolean.getBoolean("smoke.expectSettingsSearch")) checkSettingsSearch(mc, screen);
            if (Boolean.getBoolean("smoke.expectFeatureSwitches")) {
              checkFeatureSwitches(mc, screen);
              verifyCategorySave(mc,screen);
            }
            click(screen,12);
          }
          openBySearch(screen,1);
          if(!mc.currentScreen.getClass().getName().equals("dev.rlcraftceaddons.sdtemperaturehud.client.config.GuiHudConfig"))throw new AssertionError("Temperature entry did not open GuiHudConfig: "+mc.currentScreen.getClass().getName());
          System.out.println("SMOKE_CONFIG_CENTER_PASS temperatureButton="+TEMP_BUTTON);stage=4;
        } else if(stage==4) {
          capture("temperature-config");
          if (Boolean.getBoolean("smoke.expectConfigButtons")) {
            assertStyledButtons(screen);
            click(screen, 302);
            assertStyledButtons(mc.currentScreen);
            click(mc.currentScreen, 2);
            if (mc.currentScreen != screen) throw new AssertionError("Map settings did not return to temperature settings");
            click(screen, 101);
            assertStyledButtons(screen);
            capture("temperature-appearance");
            checkStyledSlider(mc, screen);
            click(screen, 100);
            if (Boolean.getBoolean("smoke.expectNextSettings")) checkShortTemperature(mc, screen);
            System.out.println("SMOKE_CONFIG_WIDGETS_PASS slider=true disabledTab=true mapNavigation=true");
          }
          System.out.println("SMOKE_TEMPERATURE_CONFIG_PASS worldNull="+(mc.world==null));
          mc.displayGuiScreen((GuiScreen)Class.forName("dev.rlcraftceaddons.ceqol.client.CEQoLConfigScreen").getConstructor(GuiScreen.class).newInstance(new GuiMainMenu()));stage=5;
        } else if(stage==5) {
          openBySearch(screen,3);
          if(!mc.currentScreen.getClass().getName().equals("dev.rlcraftceaddons.ceqol.client.ThirstPreviewConfigScreen"))throw new AssertionError("Thirst panel not shown");
          System.out.println("SMOKE_THIRST_ENTRY_PASS id=3");stage=6;
        } else if(stage==6) {
          capture("thirst-toggle-panel");
          if (Boolean.getBoolean("smoke.expectConfigButtons")) {
            assertStyledButtons(screen);
            GuiButton toggle = buttons(screen).stream().filter(button -> button.id == 2).findFirst().get();
            toggle.drawButton(mc, toggle.x + 1, toggle.y + 1, 0);
            if (!toggle.isMouseOver()) throw new AssertionError("Settings control lost hover feedback");
          }
          Class<?> config=Class.forName("dev.rlcraftceaddons.thirstpreview.ThirstPreviewConfig");
          File file=new File(mc.gameDir,"config/thirstpreview.cfg");
          byte[] original=java.nio.file.Files.readAllBytes(file.toPath());
          long originalTime=file.lastModified();
          boolean originalHud=config.getField("showHud").getBoolean(null);
          GuiScreen parent=(GuiScreen)screen.getClass().getDeclaredConstructor(GuiScreen.class).newInstance(new GuiMainMenu());
          click(screen,2);
          if(config.getField("showHud").getBoolean(null)!=originalHud || !Arrays.equals(original,java.nio.file.Files.readAllBytes(file.toPath())) || originalTime!=file.lastModified())throw new AssertionError("Draft toggle modified live settings or disk");
          screen.setWorldAndResolution(mc,screen.width,screen.height);
          GuiButton hudButton=null;for(GuiButton b:buttons(screen))if(b.id==2)hudButton=b;
          if(hudButton==null || !hudButton.displayString.contains(I18n.format(!originalHud?"options.on":"options.off")))throw new AssertionError("Resize lost working copy");
          click(screen,4);
          if(config.getField("showHud").getBoolean(null)!=originalHud || !Arrays.equals(original,java.nio.file.Files.readAllBytes(file.toPath())))throw new AssertionError("Cancel changed settings");
          mc.displayGuiScreen(parent);screen=mc.currentScreen;click(screen,2);
          java.lang.reflect.Method escape=null;
          for(String name:new String[]{"keyTyped","func_73869_a"})try{escape=screen.getClass().getDeclaredMethod(name,char.class,int.class);break;}catch(NoSuchMethodException ignored){}
          if(escape==null)throw new AssertionError("Escape handler missing");escape.setAccessible(true);escape.invoke(screen,'\0',org.lwjgl.input.Keyboard.KEY_ESCAPE);
          if(config.getField("showHud").getBoolean(null)!=originalHud || !Arrays.equals(original,java.nio.file.Files.readAllBytes(file.toPath())))throw new AssertionError("Escape changed settings");
          for(boolean expected:new boolean[]{true,false}) {
            screen=(GuiScreen)Class.forName("dev.rlcraftceaddons.ceqol.client.ThirstPreviewConfigScreen").getConstructor(GuiScreen.class).newInstance(new GuiMainMenu());
            mc.displayGuiScreen(screen);click(screen,2);click(screen,0);
            if(config.getField("showHud").getBoolean(null)!=expected)throw new AssertionError("HUD toggle did not update in-memory setting");
            String saved=new String(java.nio.file.Files.readAllBytes(new File(mc.gameDir,"config/thirstpreview.cfg").toPath()),java.nio.charset.StandardCharsets.UTF_8);
            if(!saved.contains("B:showHud="+expected))throw new AssertionError("HUD toggle did not save legacy thirstpreview.cfg");
            if(!saved.contains("S:FixtureRetainedValue=preserve-this-fixture"))throw new AssertionError("Legacy config setting was lost");
            for(String prefix:new String[]{"# Show per-use hydration","# Preview held","# Show saturation"}) {
              if(SmokeScreen.configComments.stream().noneMatch(comment -> comment.startsWith(prefix)))throw new AssertionError("Missing owned comment after load: "+prefix);
              if(!saved.contains(prefix))throw new AssertionError("Owned config comment lost after save: "+prefix);
            }
          }
          long savedTime=file.lastModified();byte[] savedBytes=java.nio.file.Files.readAllBytes(file.toPath());
          screen=(GuiScreen)Class.forName("dev.rlcraftceaddons.ceqol.client.ThirstPreviewConfigScreen").getConstructor(GuiScreen.class).newInstance(new GuiMainMenu());
          mc.displayGuiScreen(screen);click(screen,0);
          if(savedTime!=file.lastModified() || !Arrays.equals(savedBytes,java.nio.file.Files.readAllBytes(file.toPath())))throw new AssertionError("Unchanged Save rewrote config");
          screen=(GuiScreen)Class.forName("dev.rlcraftceaddons.ceqol.client.ThirstPreviewConfigScreen").getConstructor(GuiScreen.class).newInstance(new GuiMainMenu());
          mc.displayGuiScreen(screen);click(screen,2);
          java.lang.reflect.Field remembered=config.getDeclaredField("configFile");remembered.setAccessible(true);Object prior=remembered.get(null);
          try {
            remembered.set(null,new File(mc.gameDir,"config"));click(screen,0);
            if(mc.currentScreen!=screen || config.getField("showHud").getBoolean(null)!=originalHud || !Arrays.equals(savedBytes,java.nio.file.Files.readAllBytes(file.toPath())))throw new AssertionError("Failed Save changed live settings, file or screen");
            screen.drawScreen(0,0,0);capture("hydration-save-failure");
          } finally {remembered.set(null,prior);}
          click(screen,0);
          if(config.getField("showHud").getBoolean(null)==originalHud || mc.currentScreen==screen)throw new AssertionError("Retry did not commit retained draft");
          byte[] backup=java.nio.file.Files.readAllBytes(new File(file+".bak").toPath());
          if(!Arrays.equals(backup,savedBytes))throw new AssertionError("Previous bytes were not backed up");
          System.out.println("SMOKE_SAVE_FAILURE_PASS retainedDraft=true runtimeUnchanged=true diskUnchanged=true retry=true backup=true");
          System.out.println("SMOKE_THIRST_DRAFT_PASS cancel=true escape=true resize=true save=true unchangedNoWrite=true");
          mc.displayGuiScreen((GuiScreen)Class.forName("dev.rlcraftceaddons.ceqol.client.CEQoLConfigScreen").getConstructor(GuiScreen.class).newInstance(new GuiMainMenu()));stage=7;
        } else if(stage==7) {
          openBySearch(screen,5);
          if(!mc.currentScreen.getClass().getName().equals("dev.rlcraftceaddons.visualcontrols.client.VisualControlsScreen"))throw new AssertionError("AutoFish entry did not open original VisualControlsScreen");
          System.out.println("SMOKE_AUTOFISH_ENTRY_PASS id=5");stage=8;
        } else if(stage==8) {
          java.lang.reflect.Field visibleField=screen.getClass().getDeclaredField("visible");visibleField.setAccessible(true);
          List<?> visible=(List<?>)visibleField.get(screen);
          Object binding=Class.forName("com.northwestwind.forgeautofish.keybind.KeyBinds").getField("autofish").get(null);
          int index=visible.indexOf(binding);java.lang.reflect.Field scrollField=screen.getClass().getDeclaredField("scroll");scrollField.setAccessible(true);int scroll=scrollField.getInt(screen);
          java.lang.reflect.Method page=screen.getClass().getDeclaredMethod("pageSize");page.setAccessible(true);int pageSize=((Integer)page.invoke(screen)).intValue();
          if(index<scroll || index>=scroll+pageSize)throw new AssertionError("AutoFish binding not visible in viewport: index="+index+" scroll="+scroll+" pageSize="+pageSize);
          java.lang.reflect.Field searchField=screen.getClass().getDeclaredField("search");searchField.setAccessible(true);GuiTextField search=(GuiTextField)searchField.get(screen);
          if(search==null || !I18n.format("key.categories.forgeautofish").equals(search.getText()) || visible.size()!=1 || visible.get(0)!=binding)throw new AssertionError("AutoFish category filter mismatch");
          capture("autofish-key-binding");System.out.println("SMOKE_AUTOFISH_VISIBLE_PASS index="+index+" scroll="+scroll+" totalFiltered="+visible.size()+" search="+(search==null?"<compact>":search.getText()));
          if (Boolean.getBoolean("smoke.expectNewControls")) KeyChangeSmoke.check(mc, screen);
          if (Boolean.getBoolean("smoke.expectKeyProfiles")) KeyProfileSmoke.check(mc, screen);
          mc.displayGuiScreen((GuiScreen)Class.forName("dev.rlcraftceaddons.ceqol.client.AutoFishConfigScreen").getConstructor(GuiScreen.class).newInstance(new GuiMainMenu()));stage=9;
        } else if(stage==9) {
          if (Boolean.getBoolean("smoke.expectConfigButtons")) assertStyledButtons(screen);
          capture("fishing-settings");
          for (int[] offset : new int[][]{{5, 13, 32}, {6, 14, 33}}) {
            String start = button(screen, offset[2]).displayString;
            click(screen, offset[0]);
            if (start.equals(button(screen, offset[2]).displayString)) throw new AssertionError("Offset did not increase");
            click(screen, offset[1]);
            if (!start.equals(button(screen, offset[2]).displayString)) throw new AssertionError("Offset did not reset");
          }
          Class<?> options=Class.forName("com.northwestwind.forgeautofish.AutoFishSettings");
          boolean initial=options.getField("showStatus").getBoolean(null);
          click(screen,1);click(screen,4);
          boolean expectReelLimit=Boolean.getBoolean("smoke.expectFishingReelLimit");
          if(expectReelLimit) {
            if(options.getField("confirmedReelLimit").getInt(null)!=0)throw new AssertionError("Fishing limit default is not off");
            click(screen,11);click(screen,11);
            if(options.getField("confirmedReelLimit").getInt(null)!=0)throw new AssertionError("Fishing limit changed before save");
          }
          click(screen,0);
          if(options.getField("showStatus").getBoolean(null)==initial || options.getField("durabilityReserve").getInt(null)!=11)throw new AssertionError("Fishing save failed");
          File cfg=new File(mc.gameDir,"config/ceqol.cfg");String content=new String(java.nio.file.Files.readAllBytes(cfg.toPath()),java.nio.charset.StandardCharsets.UTF_8);
          if(!content.contains("I:durabilityReserve=11"))throw new AssertionError("Fishing config not persisted");
          if(expectReelLimit) {
            if(options.getField("confirmedReelLimit").getInt(null)!=2 || !content.contains("I:confirmedReelLimit=2"))
              throw new AssertionError("Fishing reel limit did not persist");
            Class<?> handlerType=Class.forName("com.northwestwind.forgeautofish.handler.AutoFishHandler");
            Object handler=handlerType.newInstance();
            FishingStatusHud hud=FishingStatusHud.class.getConstructor(handlerType).newInstance(handler);
            java.lang.reflect.Method measure=FishingStatusHud.class.getDeclaredMethod("measureLive",String.class,int.class,double.class);
            measure.setAccessible(true);
            FishingStatusHud.Line initialLine=(FishingStatusHud.Line)measure.invoke(hud,"waiting_bite",512,1.0);
            if(!initialLine.text.contains("0/2") || initialLine!=measure.invoke(hud,"waiting_bite",512,1.0))
              throw new AssertionError("Fishing progress was missing or failed to reuse its measurement");
            Object stats=HudChecks.field(handler,"stats");
            java.lang.reflect.Method record=stats.getClass().getDeclaredMethod("recordReel");record.setAccessible(true);record.invoke(stats);
            FishingStatusHud.Line finishedLine=(FishingStatusHud.Line)measure.invoke(hud,"waiting_bite",512,1.0);
            if(!finishedLine.text.contains("1/2") || finishedLine==initialLine)
              throw new AssertionError("Fishing progress retained a stale count");
            FishingStatusHud.Line stoppedLine=(FishingStatusHud.Line)measure.invoke(hud,"reel_limit",512,1.0);
            if(stoppedLine.text.contains("1/2"))throw new AssertionError("Stop notice reused the current limit");
            System.out.println("SMOKE_FISHING_REEL_LIMIT_PASS staged=true persisted=true progress=true cache=true");
          }
          System.out.println("SMOKE_FISHING_CONFIG_PASS reserve=11 stagedSave=true");
          mc.displayGuiScreen(new FishingPresentation());stage=10;
        } else if(stage==10) {
          capture("fishing-status-presentation");
          mc.displayGuiScreen((GuiScreen)Class.forName("dev.rlcraftceaddons.ceqol.client.CEQoLConfigScreen").getConstructor(GuiScreen.class).newInstance(new GuiMainMenu()));stage=11;
        } else if(stage==11) {
          click(screen,7);if(!mc.currentScreen.getClass().getName().endsWith("PresetConfigScreen"))throw new AssertionError("Preset entry did not open");stage=12;
        } else if(stage==12) {
          if (Boolean.getBoolean("smoke.expectConfigButtons")) assertStyledButtons(screen);
          capture("presets-empty");presetOptions=java.nio.file.Files.readAllBytes(new File(mc.gameDir,"options.txt").toPath());
          HudConfig.layout.version=1;
          HudConfig.theme.useCustomColors=true;
          HudConfig.theme.severeCold=PRESET_COLOR;
          net.minecraftforge.common.config.ConfigManager.sync("ceqol",net.minecraftforge.common.config.Config.Type.INSTANCE);
          java.lang.reflect.Field field=screen.getClass().getDeclaredField("name");field.setAccessible(true);((GuiTextField)field.get(screen)).setText("测试布局");click(screen,4);
          java.nio.file.Path file=new File(mc.gameDir,"config/ceqol/presets/测试布局.json").toPath();
          if(!java.nio.file.Files.exists(file) || mc.currentScreen!=screen)throw new AssertionError("Preset save failed");
          Class<?> temp=Class.forName("dev.rlcraftceaddons.sdtemperaturehud.config.HudConfig");temp.getField("scale").setDouble(null,1.6);temp.getField("backgroundAlpha").setInt(null,99);
          HudConfig.layout.compactX=0.15;
          HudConfig.theme.severeCold=BEFORE_PRESET_COLOR;
          net.minecraftforge.common.config.ConfigManager.sync("ceqol",net.minecraftforge.common.config.Config.Type.INSTANCE);
          Class<?> thirst=Class.forName("dev.rlcraftceaddons.thirstpreview.ThirstPreviewConfig");thirst.getField("showTooltip").setBoolean(null,false);thirst.getMethod("save").invoke(null);
          Class.forName("dev.rlcraftceaddons.ceqol.config.AutoFishConfig").getMethod("apply",boolean.class,boolean.class,int.class,int.class,int.class).invoke(null,true,true,37,64,84);
          expectedPresetUndo=new PresetSchema().capture("all",false);
          click(screen,5);requirePresetPreview(mc.currentScreen);
          GuiScreen preview=mc.currentScreen;
          verifyPresetPreviewRows(preview);
          verifyPresetPreviewPages(preview);
          click(mc.currentScreen,1);
          assertPresetState(expectedPresetUndo,"Cancel preset changes preview");
          click(screen,5);requirePresetPreview(mc.currentScreen);stage=13;
        } else if(stage==13) {
          if (Boolean.getBoolean("smoke.expectConfigButtons")) assertStyledButtons(screen);
          capture("presets-apply-confirmation");click(screen,0);screen=mc.currentScreen;
          if(Math.abs(tempScale()-1.25)>0.0001 || HudConfig.backgroundAlpha!=173 || !thirstTooltip()
                  || fishingReserve()!=11 || !PRESET_COLOR.equals(HudConfig.theme.severeCold))
            throw new AssertionError("Preset values not applied");
          net.minecraftforge.common.config.ConfigManager.sync("ceqol",net.minecraftforge.common.config.Config.Type.INSTANCE);
          if(!readCfg("sdtemperaturehud.cfg").contains("D:Scale=1.25"))throw new AssertionError("Forge cache overwrote applied preset");
          capture("presets-selected");
          System.out.println("SMOKE_PRESET_DIFF_PASS localized=true changedOnly=true paging=true cancel=true confirmed=true");
          JsonObject expectedManualColors=new PresetSchema().capture("all",false);
          replacePresetColors(expectedManualColors);
          replacePresetColors(expectedPresetUndo);
          click(screen,0);GuiScreen center=mc.currentScreen;
          click(center,TEMP_BUTTON);editPresetColors(mc.currentScreen);
          if(mc.currentScreen!=center)throw new AssertionError("Temperature settings did not save");
          assertPresetState(expectedManualColors,"Manual color save");
          afterManualColors=expectedManualColors;
          click(center,7);click(mc.currentScreen,9);
          if(!(mc.currentScreen instanceof GuiYesNo))throw new AssertionError("Undo not confirmed");
          stage=14;
        } else if(stage==14) {
          capture("presets-field-undo-confirmation");
          click(screen,1);
          assertPresetState(afterManualColors,"Cancel ordinary preset undo");
          click(mc.currentScreen,9);GuiScreen undoPrompt=mc.currentScreen;
          if(!(undoPrompt instanceof GuiYesNo))throw new AssertionError("Undo confirmation did not reopen");
          click(undoPrompt,0);screen=mc.currentScreen;
          assertManualPresetColors();
          assertPresetState(expectedPresetUndo,"Ordinary preset undo");
          int fields=changedPresetFields(afterManualColors,expectedPresetUndo);
          verifyPresetUndoPrompt(undoPrompt,fields);
          net.minecraftforge.common.config.ConfigManager.sync("ceqol",net.minecraftforge.common.config.Config.Type.INSTANCE);
          assertPresetState(expectedPresetUndo,"Forge sync after ordinary preset undo");
          click(screen,9);GuiScreen redoPrompt=mc.currentScreen;
          verifyPresetUndoPrompt(redoPrompt,fields);
          capture("presets-field-redo-confirmation");
          click(redoPrompt,0);screen=mc.currentScreen;
          assertPresetState(afterManualColors,"Ordinary preset redo");
          click(screen,9);click(mc.currentScreen,0);screen=mc.currentScreen;
          assertPresetState(expectedPresetUndo,"Second ordinary preset undo");
          System.out.println("SMOKE_PRESET_FIELD_UNDO_PASS fields="+fields
                  +" manualChangedColor=true manualUntouchedColor=true disk=true sync=true cancel=true redo=true");
          java.lang.reflect.Field scope=screen.getClass().getDeclaredField("scope");scope.setAccessible(true);scope.setInt(screen,2);screen.setWorldAndResolution(mc,screen.width,screen.height);
          click(screen,8);requirePresetPreview(mc.currentScreen);click(mc.currentScreen,1);screen=mc.currentScreen;
          if(thirstTooltip())throw new AssertionError("Cancelled reset changed live settings");
          click(screen,8);requirePresetPreview(mc.currentScreen);click(mc.currentScreen,0);screen=mc.currentScreen;
          if(!thirstTooltip() || fishingReserve()!=37 || Math.abs(tempScale()-1.6)>0.0001)throw new AssertionError("Scoped defaults affected another module");
          if (Boolean.getBoolean("smoke.expectNextSettings")) click(screen,100);
          click(screen,6);
          java.nio.file.Path exported=new File(mc.gameDir,"config/ceqol/exports/测试布局.json").toPath();
          if(!java.nio.file.Files.exists(exported))throw new AssertionError("Export missing");
          java.nio.file.Path imports=new File(mc.gameDir,"config/ceqol/imports").toPath();java.nio.file.Files.createDirectories(imports);
          java.nio.file.Files.copy(exported,imports.resolve("朋友分享.json"),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
          click(screen,7);
          if (Boolean.getBoolean("smoke.expectNextSettings")) click(screen,100);
          click(screen,5);if(!(mc.currentScreen instanceof GuiYesNo))throw new AssertionError("Import overwrite not confirmed");stage=15;
        } else if(stage==15) {
          if (Boolean.getBoolean("smoke.expectConfigButtons")) assertStyledButtons(screen);
          capture("presets-import-overwrite");click(screen,0);screen=mc.currentScreen;
          if(!thirstTooltip() || fishingReserve()!=37 || Math.abs(tempScale()-1.6)>0.0001)throw new AssertionError("Import applied values without approval");
          click(screen,5);requirePresetPreview(mc.currentScreen);
          click(mc.currentScreen,1);screen=mc.currentScreen;
          if(!thirstTooltip() || fishingReserve()!=37 || Math.abs(tempScale()-1.6)>0.0001)throw new AssertionError("Cancelled imported preset changed values");
          if(!Arrays.equals(presetOptions,java.nio.file.Files.readAllBytes(new File(mc.gameDir,"options.txt").toPath())))throw new AssertionError("Presets changed key options");
          capture("presets-imported");
          if (Boolean.getBoolean("smoke.expectNextSettings")) checkPresetLibrary(mc, screen);
          if (Boolean.getBoolean("smoke.expectPresetHistory")) checkPresetHistory(mc, screen);
          System.out.println("SMOKE_PRESETS_PASS save=true apply=true cacheSurvivesSync=true undo=true scopedDefaults=true cancelledReset=true export=true importDoesNotApply=true keyOptionsUnchanged=true");
          active=false;HudChecks.start();
        }
        frames=0;
      }catch(Throwable error){error.printStackTrace();System.out.println("SMOKE_FAILED gui stage="+stage);active=false;Minecraft.getMinecraft().shutdown();}
    }
    private static void checkPresetLibrary(Minecraft mc, GuiScreen screen) throws Exception {
      PresetService presets = CEQoL.presets();
      presets.save(presets.capture("Baseline", "temperature"), false);
      click(screen,13);
      button(screen,100);
      button(screen,101);
      GuiTextField search = (GuiTextField)HudChecks.field(screen, "search");
      HudChecks.input(screen,"mouseClicked","func_73864_a",new Class[]{int.class,int.class,int.class},
        search.x + 4,search.y + 5,0);
      for (char character : "baseline".toCharArray()) {
        HudChecks.input(screen,"keyTyped","func_73869_a",new Class[]{char.class,int.class},character,0);
      }
      if (buttons(screen).stream().filter(control -> control.id >= 100 && control.visible).count() != 1) {
        throw new AssertionError("Case-insensitive preset search did not filter both entries");
      }
      capture("preset-library-search");
      click(screen,100);
      click(screen,15);
      GuiScreen rename = mc.currentScreen;
      for (char character : "Evening".toCharArray()) {
        HudChecks.input(rename,"keyTyped","func_73869_a",new Class[]{char.class,int.class},character,0);
      }
      click(rename,0);
      if (mc.currentScreen != screen || !presets.list("presets").contains("Evening")
          || presets.list("presets").contains("Baseline")) {
        throw new AssertionError("Rename did not commit the selected preset");
      }
      click(screen,16);
      if (!(mc.currentScreen instanceof GuiYesNo)) throw new AssertionError("Archive requires confirmation");
      click(mc.currentScreen,0);
      click(screen,12);
      click(screen,100);
      if (!presets.list("preset-archive").contains("Evening") || presets.list("presets").contains("Evening")) {
        throw new AssertionError("Archive did not move the selected preset");
      }
      click(screen,17);
      if (presets.list("preset-archive").contains("Evening") || !presets.list("presets").contains("Evening")) {
        throw new AssertionError("Archive restore did not restore the selected preset");
      }
      System.out.println("SMOKE_PRESET_LIBRARY_PASS caseInsensitiveSearch=true rename=true archive=true restore=true");
    }

    private static void checkPresetHistory(Minecraft mc, GuiScreen screen) throws Exception {
      PresetService presets = CEQoL.presets();
      JsonObject original = new PresetSchema().capture("all", false);
      int startingReserve = fishingReserve();
      for (int reserve : new int[]{21, 22}) {
        JsonObject plan = presets.capture("History " + reserve, "fishing");
        plan.getAsJsonObject("settings").getAsJsonObject("fishing").addProperty("durabilityReserve", reserve);
        presets.apply(plan);
      }
      click(screen, 18);
      GuiScreen history = mc.currentScreen;
      if (!history.getClass().getSimpleName().equals("PresetHistoryScreen")) throw new AssertionError("Missing history screen");
      click(history, 101);
      requirePresetPreview(mc.currentScreen);
      if (buttons(mc.currentScreen).stream().anyMatch(control -> control.id == 0 && control.enabled)) {
        throw new AssertionError("Older history step can be undone out of order");
      }
      click(mc.currentScreen, 1);
      if (fishingReserve() != 22) throw new AssertionError("Inspecting an older step changed settings");
      for (int expected : new int[]{21, startingReserve}) {
        click(mc.currentScreen, 100);
        GuiScreen preview = mc.currentScreen;
        requirePresetPreview(preview);
        String label = I18n.format("ceqol.presets.field.fishing.durabilityReserve");
        String expectedRow = I18n.format("ceqol.presets.preview.change", label, Integer.toString(fishingReserve()), Integer.toString(expected));
        boolean found = false;
        for (Object line : (List<?>)HudChecks.field(preview, "lines")) {
          if (expectedRow.equals(HudChecks.field(line, "text"))) found = true;
        }
        if (!found) throw new AssertionError("Missing history difference: " + expectedRow);
        if (expected == 21) capture("preset-history-preview");
        click(preview, 0);
        if (fishingReserve() != expected) throw new AssertionError("History undo did not restore " + expected);
      }
      assertPresetState(original, "Two successive history undos");
      click(mc.currentScreen, 0);
      if (mc.currentScreen != screen) throw new AssertionError("History did not return to preset library");
      System.out.println("SMOKE_PRESET_HISTORY_PASS steps=2 inspectOlder=true diff=true disk=true");
    }

    static List<String> historySnapshot() throws IOException {
      List<String> snapshot = new ArrayList<>();
      List<PresetService.HistoryEntry> entries = CEQoL.presets().history();
      if (entries.size() < 2 || entries.size() > 5) throw new AssertionError("Unexpected history size " + entries.size());
      for (PresetService.HistoryEntry entry : entries) {
        snapshot.add(entry.name() + " hud=" + entry.isHudLayout());
        for (PresetService.FieldChange diff : entry.changes()) {
          snapshot.add(diff.group + "." + diff.field + " " + diff.before + " -> " + diff.after);
        }
      }
      return snapshot;
    }

    private static void checkShortTemperature(Minecraft mc, GuiScreen screen) throws Exception {
      int oldWidth = screen.width, oldHeight = screen.height;
      try {
        screen.setWorldAndResolution(mc, 320, 210);
        click(screen, 102);
        GuiButton duration = button(screen, 704);
        if (duration.visible) throw new AssertionError("Duration overlaps the pinned temperature footer");
        if (!duration.enabled) click(screen, 702);
        for (int i = 0; i < 6 && !button(screen, 704).visible; i++) click(screen, 904);
        duration = button(screen, 704);
        GuiButton apply = button(screen, 1);
        if (!duration.visible || duration.y + duration.height > apply.y || apply.y != 183) {
          throw new AssertionError("Scrolling did not expose duration above the pinned footer");
        }
        net.minecraftforge.fml.client.config.GuiSlider slider = (net.minecraftforge.fml.client.config.GuiSlider)duration;
        if (!slider.mousePressed(mc, slider.x + slider.width - 4, slider.y + 3)) {
          throw new AssertionError("Visible duration slider could not be adjusted");
        }
        slider.mouseReleased(slider.x, slider.y);
        double value = slider.getValue();
        click(screen, 903);
        for (int i = 0; i < 6 && !button(screen, 704).visible; i++) click(screen, 904);
        if (value != 10 || ((net.minecraftforge.fml.client.config.GuiSlider)button(screen, 704)).getValue() != value) {
          throw new AssertionError("Scrolling lost the updated duration");
        }
        System.out.println("SMOKE_TEMPERATURE_SHORT_PASS pinnedFooter=true scroll=true sliderDraft=true");
      } finally {
        screen.setWorldAndResolution(mc, oldWidth, oldHeight);
      }
    }

    private static GuiButton button(GuiScreen screen, int id) throws Exception {
      return buttons(screen).stream().filter(control -> control.id == id).findFirst().get();
    }

    private static void checkStyledSlider(Minecraft mc, GuiScreen screen) throws Exception {
      GuiButton active = buttons(screen).stream().filter(button -> button.id == 101).findFirst().get();
      if (active.mousePressed(mc, active.x + 1, active.y + 1)) {
        throw new AssertionError("Active temperature tab became clickable");
      }
      net.minecraftforge.fml.client.config.GuiSlider slider = (net.minecraftforge.fml.client.config.GuiSlider)
        buttons(screen).stream().filter(button -> button.id == 400).findFirst().get();
      if (!slider.mousePressed(mc, slider.x + 4, slider.y + 4)) {
        throw new AssertionError("Temperature slider rejected a click");
      }
      slider.drawButton(mc, slider.x + slider.width - 4, slider.y + 4, 0);
      if (slider.getValue() != 2.0 || !slider.isMouseOver()) {
        throw new AssertionError("Temperature slider did not move to the maximum");
      }
      slider.mouseReleased(slider.x, slider.y);
      slider.drawButton(mc, slider.x, slider.y, 0);
      if (slider.getValue() != 2.0 || slider.dragging) {
        throw new AssertionError("Temperature slider continued moving after release");
      }
    }

    private static void assertStyledButtons(GuiScreen screen) throws Exception {
      List<GuiButton> controls = buttons(screen);
      if (controls.isEmpty()) throw new AssertionError("No settings controls to verify");
      for (GuiButton button : controls) {
        if (!button.getClass().getName().startsWith("dev.rlcraftceaddons.")) {
          throw new AssertionError("Settings control still uses the vanilla style: " + button.displayString);
        }
      }
    }

    private static void checkConfigHome(Minecraft mc, GuiScreen screen) throws Exception {
      int originalWidth = screen.width, originalHeight = screen.height;
      try {
        screen.setWorldAndResolution(mc, 320, 224);
        assertHomeButtons(screen,0,2,12,15,17,19,20,21,30,31,32,33,34,35,36,37);
        screen.setWorldAndResolution(mc,176,200);
        assertHomeButtons(screen,0,2,10,11,12,15,17,19,20,21,30,32,34,36);
        capture("categories-small");
        clickHomeTab(screen,11);
        assertHomeButtons(screen,0,2,10,11,12,15,17,19,20,21,31,33,35,37);
        clickHomeTab(screen,10);
        screen.setWorldAndResolution(mc, 128, 164);
        assertHomeButtons(screen, 0);
      } finally {
        screen.setWorldAndResolution(mc, originalWidth, originalHeight);
      }
      click(screen,21);
      if(!mc.currentScreen.getClass().getSimpleName().equals("SettingsChangesScreen")) throw new AssertionError("Missing compatibility report");
      List<?> report=(List<?>)HudChecks.field(mc.currentScreen,"content");
      if(report.size()!=42) throw new AssertionError("Compatibility coverage "+report.size());
      for(Object entry:report) if(HudChecks.field(entry,"text").toString().contains("ceqol."))
        throw new AssertionError("Missing translation in compatibility report");
      capture("compatibility-report");
      click(mc.currentScreen,1);
      querySettings(screen,"@Xaero");
      if(settingsResults(screen).size()!=2)throw new AssertionError("Expected only map integration results");
      capture("search-mod-filter");
      click(screen,12);
      checkCategories(mc,screen);
      System.out.println("SMOKE_CONFIG_HOME_PASS twoColumns=true narrowTabs=true tinyFallback=true localized=true");
    }

    private static void assertHomeButtons(GuiScreen screen, int... ids) throws Exception {
      List<GuiButton> controls = buttons(screen);
      int[] actual = controls.stream().mapToInt(button -> button.id).sorted().toArray();
      if (!Arrays.equals(actual, ids)) {
        throw new AssertionError("Unexpected config buttons: " + Arrays.toString(actual));
      }
      for (GuiButton button : controls) {
        if (button.x < 0 || button.y < 0 || button.x + button.width > screen.width
            || button.y + button.height > screen.height || button.displayString.startsWith("ceqol.")) {
          throw new AssertionError("Invalid bounds or localization for " + button.displayString);
        }
        for (GuiButton other : controls) {
          if (button.id < other.id && button.x < other.x + other.width && button.x + button.width > other.x
              && button.y < other.y + other.height && button.y + button.height > other.y) {
            throw new AssertionError("Overlapping config buttons " + button.id + " and " + other.id);
          }
        }
      }
    }

    private static void verifyCategorySave(Minecraft mc,GuiScreen home)throws Exception {
      click(home,12); // Exit search results before selecting the reforge category.
      EnumSet<Feature> before=FeatureConfig.get().saved();
      Class<?> type=Class.forName("dev.rlcraftceaddons.ceqol.client.tools.ToolSwitch");
      Object anvil=type.getField("ANVIL_LEVEL").get(null);
      boolean original=(boolean)type.getMethod("enabled").invoke(anvil);
      for(int i=0;i<2;i++){
        click(home,32);
        GuiScreen page=mc.currentScreen;
        click(page,10+Feature.QUALITY_TARGET_PROTECTION.ordinal());
        click(page,61);click(page,0);
        GuiScreen review=mc.currentScreen;
        click(review,0);
        if(mc.currentScreen!=home)throw new AssertionError("Category confirmation");
        if((boolean)type.getMethod("enabled").invoke(anvil)!=(i==0?!original:original))
          throw new AssertionError("Tool save");
        EnumSet<Feature> expected=before.clone();
        if(i==0 && !expected.remove(Feature.QUALITY_TARGET_PROTECTION))expected.add(Feature.QUALITY_TARGET_PROTECTION);
        if(!expected.equals(FeatureConfig.get().saved()))throw new AssertionError("Unrelated switch saved");
      }
      System.out.println("SMOKE_CATEGORY_SAVE_PASS mixedStores=true restored=true");
    }

    private static void checkCategories(Minecraft mc, GuiScreen home)throws Exception {
      java.util.Set<Feature> switches=EnumSet.noneOf(Feature.class);
      java.util.Set<Integer> tools=new java.util.HashSet<>();
      HudChecks.input(home,"keyTyped","func_73869_a",new Class[]{char.class,int.class},'\0',Keyboard.KEY_TAB);
      HudChecks.input(home,"keyTyped","func_73869_a",new Class[]{char.class,int.class},'\r',Keyboard.KEY_RETURN);
      for(int id=30;id<38;id++) {
        if(id!=30)click(home,id);
        GuiScreen page=mc.currentScreen;
        if(!page.getClass().getSimpleName().equals("CategoryScreen"))throw new AssertionError("Wrong category "+id);
        capture("category-"+id);
        if(id==30){
          click(page,buttons(page).stream().filter(b->b.id>=400&&b.id<600).findFirst().get().id);
          if(!mc.currentScreen.getClass().getSimpleName().equals("GuiHudConfig"))throw new AssertionError("HUD link");
          mc.displayGuiScreen(page);
        }
        if(id==31){
          int pin=buttons(page).stream().filter(b->b.id>=200&&b.id<400).findFirst().get().id;
          click(page,pin);click(page,1);click(home,20);
          capture("category-favorites");
          click(mc.currentScreen,pin); click(mc.currentScreen,1);click(home,id);page=mc.currentScreen;
          int first=10+Feature.EXTRA_TOOLTIPS.ordinal();
          click(page,first); click(page,4); button(page,first);
          click(page,4); click(page,5);
          if(button(page,0).enabled)throw new AssertionError("Reset did not restore defaults");
        }
        if(id==32){
          click(page,10+Feature.QUALITY_PANEL.ordinal());
          click(page,61);
          click(page,0);capture("category-review");
          if(!mc.currentScreen.getClass().getSimpleName().equals("SettingsChangesScreen"))
            throw new AssertionError("Missing category review");
          click(mc.currentScreen,1);click(page,5);
          if(button(page,0).enabled)throw new AssertionError("Mixed reset failed");
        }
        if(id==33){
          if (I18n.hasKey("ceqol.nav.source")) {
            GuiButton blight=button(page,65);
            int lx=(page.width-Math.min(404,page.width-16))/2+24;
            int sx=lx+mc.fontRenderer.getStringWidth(I18n.format("ceqol.tools.mobs.blightToggle"))+8;
            HudChecks.input(page,"mouseClicked","func_73864_a",new Class[]{int.class,int.class,int.class},sx,blight.y+8,0);
            if(!(mc.currentScreen instanceof CEQoLConfigScreen)||settingsResults(mc.currentScreen).size()!=1)
                throw new AssertionError("Source click did not open filtered search");
            click(mc.currentScreen,0);
            if(mc.currentScreen!=page)throw new AssertionError("Source filter lost parent");

            GuiButton point=button(page,70);
            capture("category-waypoint", point.x-4, point.y+4);
          }
          int key=buttons(page).stream().filter(b->b.id>=600).findFirst().get().id;
          click(page,key);
          if(!mc.currentScreen.getClass().getSimpleName().equals("ShortcutScreen"))throw new AssertionError("Key link");
          mc.displayGuiScreen(page);
        }
        page.setWorldAndResolution(mc,208,210);
        if(id==33)capture("category-small");
        for(int step=0;step<12;step++){
          for(GuiButton b:buttons(page)){
            if(b.id>=10 && b.id<60 && !switches.add(Feature.values()[b.id-10]))throw new AssertionError("Duplicate feature "+b.id);
            if(b.id>=60 && b.id<100 && !tools.add(b.id))throw new AssertionError("Duplicate tool "+b.id);
            if(b.x<0 || b.y<0 || b.x+b.width>208 || b.y+b.height>210 || b.displayString.startsWith("ceqol."))
              throw new AssertionError("Category layout "+id+" "+b.id);
          }
          if(buttons(page).stream().noneMatch(b->b.id==3&&b.enabled))break;
          click(page,3);
        }
        click(page,1);
      }
      if(switches.size()!=Feature.values().length||tools.size()!=11)throw new AssertionError("Missing switches "+switches+" "+tools);
      click(home,15);capture("category-backups");
      GuiScreen backup=mc.currentScreen;
      String[] pages={"PresetConfigScreen","PersonalBackupScreen","SharedSettingsScreen"};
      int link=0;
      for(GuiButton b:new java.util.ArrayList<>(buttons(backup)))if(b.id>=400 && b.id<600){
        click(backup,b.id);
        if(!mc.currentScreen.getClass().getSimpleName().equals(pages[link++]))throw new AssertionError("Backup route");
        mc.displayGuiScreen(backup);
      }
      if(link!=pages.length)throw new AssertionError("Backup links");
      click(backup,1);
      System.out.println("SMOKE_CATEGORIES_PASS features="+switches.size()+" tools="+tools.size()+" favorites=true review=true");
    }

    private static void checkShortcuts(Minecraft mc, GuiScreen home) throws Exception {
      if(!I18n.hasKey("ceqol.keys.title"))return;
      capture("shortcuts-home");
      querySettings(home,"改键");
      click(home,settingsResults(home).get(0).id);
      GuiScreen screen=mc.currentScreen;
      if(!screen.getClass().getSimpleName().equals("ShortcutScreen"))throw new AssertionError("Wrong search target");
      List<?> rows=(List<?>)HudChecks.field(screen,"rows");
      if(rows.size()!=8)throw new AssertionError("Wrong shortcut count "+rows.size());
      if(!I18n.hasKey("key.sdtemperaturehud.analysis") || !I18n.hasKey("key.categories.sdtemperaturehud"))
          throw new AssertionError("Temperature shortcut is not localized");
      net.minecraft.client.settings.KeyBinding key=(net.minecraft.client.settings.KeyBinding)HudChecks.field(rows.get(0),"binding");
      int old=key.getKeyCode();
      net.minecraft.client.renderer.GlStateManager.clear(org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT);
      capture("shortcuts-list");
      GuiButton first=button(screen,100);
      capture("shortcuts-tip",first.x+4,first.y+6);
      click(screen,100);
      HudChecks.input(screen,"keyTyped","func_73869_a",new Class[]{char.class,int.class},' ',Keyboard.KEY_SPACE);
      if(!button(mc.currentScreen,0).displayString.equals(I18n.format("ceqol.keys.share")))
          throw new AssertionError("No warning for Space");
      capture("shortcuts-share");
      click(mc.currentScreen,1);
      if(key.getKeyCode()!=old)throw new AssertionError("Cancel wrote binding");
      click(screen,100);
      HudChecks.input(screen,"mouseClicked","func_73864_a",new Class[]{int.class,int.class,int.class},1,1,4);
      click(mc.currentScreen,0);
      if(key.getKeyCode()!=-96)throw new AssertionError("Side button not saved");
      click(screen,1);
      if(key.getKeyCode()!=old)throw new AssertionError("Undo lost binding");
      int w=screen.width,h=screen.height;
      screen.setWorldAndResolution(mc,176,200);
      click(screen,3);
      if(!button(screen,2).enabled)throw new AssertionError("No second page");
      screen.setWorldAndResolution(mc,w,h);
      click(screen,0);
      click(home,12);
      System.out.println("SHORTCUT_SCREEN_PASS search=true conflict=true mouse=true undo=true paging=true");
    }

    private static void checkSettingsSearch(Minecraft mc, GuiScreen home) throws Exception {
      checkShortcuts(mc,home);
      String fishing = readCfg("ceqol.cfg"), thirst = readCfg("thirstpreview.cfg"), temp = readCfg("sdtemperaturehud.cfg");
      click(home, 4);
      requireSearchTarget(mc.currentScreen, "CategoryScreen", 10 + Feature.QUALITY_PANEL.ordinal());
      click(mc.currentScreen, 1);
      if (I18n.hasKey("ceqol.tools.title")) checkTools(mc,home);
      if(I18n.hasKey("ceqol.nav.source")){
        for(String mod : new String[]{"Champions","Scaling Health","Waystones"}){
          querySettings(home,mod);
          GuiButton result=settingsResults(home).get(0);
          if(!result.displayString.contains(mod)) throw new AssertionError("Source missing for "+mod+" in "+result.displayString);
          if(mod.equals("Waystones"))capture("settings-search-waystones");
          click(home,result.id);
          requireSearchTarget(mc.currentScreen,"ClientToolsScreen",mod.equals("Waystones")?14:13);
          GuiButton option=button(mc.currentScreen,mod.equals("Champions")?42:mod.equals("Scaling Health")?45:74);
          if(!((Boolean)HudChecks.field(option,"selected")))throw new AssertionError("Specific switch not highlighted "+mod);
          String key=option.id==42?"mobs.champion":option.id==45?"mobs.blightToggle":"POINT";
          String base=I18n.format("ceqol.tools."+key);
          String label=I18n.format("ceqol.nav.source",base,option.id==74?"Xaero / Waystones":mod);
          String expected=base.equals(mod)||mc.fontRenderer.getStringWidth(label)>option.width-26?base:label;
          if(!option.displayString.equals(expected))throw new AssertionError("Wrong label "+option.displayString);
          checkSource(mc.currentScreen,option.id,null,option.id==74?"Xaero's Minimap":mod);
          click(mc.currentScreen,1);
        }
        System.out.println("SMOKE_OPTION_SOURCES_PASS");
      }
      querySettings(home, "仅预警");
      click(home, settingsResults(home).get(0).id);
      requireSearchTarget(mc.currentScreen, "CategoryScreen", 10 + Feature.TEMPERATURE_WARNINGS_ONLY.ordinal());
      capture("hud-visibility-settings");
      click(mc.currentScreen, 1);
      querySettings(home, "仅持竿");
      click(home, settingsResults(home).get(0).id);
      requireSearchTarget(mc.currentScreen, "CategoryScreen", 10 + Feature.FISHING_ROD_ONLY.ordinal());
      click(mc.currentScreen, 1);
      querySettings(home, "搜狗");
      click(home, settingsResults(home).get(0).id);
      requireSearchTarget(mc.currentScreen, "CategoryScreen", 10 + Feature.FULLSCREEN_IME.ordinal());
      capture("fullscreen-ime-search");
      GuiButton ime = button(mc.currentScreen, 10 + Feature.FULLSCREEN_IME.ordinal());
      capture("fullscreen-ime-help", ime.x + 5, ime.y + 4);
      click(mc.currentScreen, 1);
      querySettings(home, "耐久");
      if (settingsResults(home).size() < 2
              || !settingsResults(home).get(0).displayString.equals(I18n.format("ceqol.presets.field.fishing.durabilityReserve"))) {
        throw new AssertionError("Durability search did not prioritize the rod reserve");
      }
      capture("settings-search-durability");
      HudChecks.input(home, "keyTyped", "func_73869_a", new Class[]{char.class, int.class}, '\r', Keyboard.KEY_RETURN);
      GuiScreen fishingPage = mc.currentScreen;
      requireSearchTarget(fishingPage, "AutoFishConfigScreen", 30);
      capture("settings-search-rod-target");
      click(fishingPage, 9);
      if (mc.currentScreen != home || !"耐久".equals(((GuiTextField) HudChecks.field(home, "search")).getText())
              || settingsResults(home).size() < 2) {
        throw new AssertionError("Returning from a setting lost its search results");
      }

      querySettings(home, "水滴");
      click(home, settingsResults(home).get(0).id);
      requireSearchTarget(mc.currentScreen, "ThirstPreviewConfigScreen", 1);
      click(mc.currentScreen, 4);
      querySettings(home, "重铸 概率");
      click(home, settingsResults(home).get(0).id);
      requireSearchTarget(mc.currentScreen, "CategoryScreen", 11);
      click(mc.currentScreen, 1);

      querySettings(home, "摘要");
      click(home, settingsResults(home).get(0).id);
      GuiScreen features = mc.currentScreen;
      features.setWorldAndResolution(mc, 208, 210);
      requireSearchTarget(features, "CategoryScreen", 17);
      click(features, 1);
      querySettings(home, "预警 闪烁");
      click(home, settingsResults(home).get(0).id);
      requireSearchTarget(mc.currentScreen, "GuiHudConfig", 700);
      click(mc.currentScreen, 3);

      querySettings(home, "装备温度");
      click(home, settingsResults(home).get(0).id);
      requireSearchTarget(mc.currentScreen, "CategoryScreen", 10 + Feature.TEMPERATURE_ITEM_TOOLTIP.ordinal());
      click(mc.currentScreen, 1);
      querySettings(home, "准星");
      click(home, settingsResults(home).get(0).id);
      requireSearchTarget(mc.currentScreen, "CategoryScreen", 10 + Feature.MOB_DROP_LOOKUP_SHORTCUT.ordinal());
      click(mc.currentScreen, 1);

      int width = home.width, height = home.height;
      home.setWorldAndResolution(mc, 208, 210);
      querySettings(home, "en_us".equals(mc.gameSettings.language) ? "fishing" : "钓鱼");
      if (!button(home, 14).enabled || settingsResults(home).size() != 4) throw new AssertionError("Missing result pagination");
      click(home, 14);
      if (settingsResults(home).isEmpty() || settingsResults(home).get(0).id <= 103) throw new AssertionError("Result page did not advance");
      home.setWorldAndResolution(mc, width, height);

      querySettings(home, "no-settings-match-739");
      if (!settingsResults(home).isEmpty()) throw new AssertionError("Unrelated query returned results");
      HudChecks.input(home, "keyTyped", "func_73869_a", new Class[]{char.class, int.class}, '\0', Keyboard.KEY_ESCAPE);
      if (mc.currentScreen != home || !((GuiTextField) HudChecks.field(home, "search")).getText().isEmpty()) {
        throw new AssertionError("Escape did not restore the configuration home");
      }
      if (!fishing.equals(readCfg("ceqol.cfg")) || !thirst.equals(readCfg("thirstpreview.cfg"))
              || !temp.equals(readCfg("sdtemperaturehud.cfg"))) throw new AssertionError("Search navigation saved settings");
      System.out.println("SMOKE_SETTINGS_SEARCH_PASS localized=true reforgeEntry=true ime=true pagination=true returnPreservesQuery=true noWrites=true");
    }

    private static List<GuiButton> settingsResults(GuiScreen home) throws Exception {
      List<GuiButton> rows = new ArrayList<>();
      for (GuiButton control : buttons(home)) if (control.id >= 100) rows.add(control);
      return rows;
    }

    private static void checkSource(GuiScreen tools,int id,String shot,String... sources) throws Exception {
      if(!I18n.hasKey("ceqol.tools.origin"))return;
      GuiButton b=button(tools,id);
      int x=b.x+b.width/2,y=b.y+8;
      // These screens are drawn repeatedly in one frame, without the normal frame clear.
      net.minecraft.client.renderer.GlStateManager.clear(org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT);
      if(shot!=null)capture(shot,x,y);
      else tools.drawScreen(x,y,0);
      java.lang.reflect.Method method=tools.getClass().getDeclaredMethod("hoveredTip",int.class,int.class,String.class);
      method.setAccessible(true);
      List<?> tip=(List<?>)method.invoke(tools,x,y,"");
      String text=tip.toString();
      if(!text.contains(I18n.format("ceqol.tools.origin","").trim()) || text.contains("ceqol.tools.") ||
          text.contains("\\n") || text.contains("Format error"))throw new AssertionError("Bad tip "+id+" "+text);
      for(String source:sources){
        String line=sources.length>1?"· "+source:I18n.format("ceqol.tools.origin",source);
        if(!text.contains(line) || text.indexOf(line)!=text.lastIndexOf(line))
          throw new AssertionError("Wrong source "+id+" "+text);
      }
      if(shot!=null)System.out.println("SOURCE_TIP "+shot+" "+text);
      if(id==23) {
        capture("aegis-idle",0,0);
        if(!((List<?>)method.invoke(tools,0,0,"")).isEmpty())throw new AssertionError("Sticky tip");
      }
    }

    @SuppressWarnings("unchecked")
    private static void checkRecentSources(Minecraft mc,GuiScreen home) throws Exception {
      java.lang.reflect.Field f=Class.forName("dev.rlcraftceaddons.ceqol.client.tools.ClientTools").getDeclaredField("recent");
      f.setAccessible(true);
      Deque<String> recent=(Deque<String>)f.get(null);
      synchronized(recent) {
        List<String> old=new ArrayList<>(recent);
        try {
          recent.clear();
          recent.add("lycanitesmobs:entity.aegis.say");
          recent.add("unknownfixture:ambient");
          click(home,18);
        } finally { recent.clear(); recent.addAll(old); }
      }
      GuiScreen tools=mc.currentScreen;
      click(tools,12);
      checkSource(tools,25,"recent-source","Lycanites Mobs");
      click(tools,26);
      checkSource(tools,25,null,"unknownfixture");
      click(tools,1);
    }

    private static void checkTools(Minecraft mc,GuiScreen home) throws Exception {
      File config = new File(mc.gameDir,"config/ceqol-tools.cfg");
      byte[] initial=contents(config);
      if(I18n.format("ceqol.tools.opacity").contains("Format error"))throw new AssertionError("Broken percent escape");
      click(home,18);
      GuiScreen tools=mc.currentScreen;
      requireSearchTarget(tools,"ClientToolsScreen",10);
      click(tools,20);
      click(tools,1);
      if(!Arrays.equals(initial,contents(config)))throw new AssertionError("Cancel wrote client tools");
      for(int i=0;i<3;i++){
        querySettings(home,new String[]{"容器高亮","铁砧等级","指定音效静音"}[i]);
        click(home,settingsResults(home).get(0).id);
        tools=mc.currentScreen;
        requireSearchTarget(tools,"ClientToolsScreen",10+i);
        checkSource(tools,20,i==1?"anvil-source":null,i==1?"Minecraft":"CE QoL");
        click(tools,20);
        if(i==2) {
          click(tools,23);
          checkSource(tools,22,null,"Minecraft");
          checkSource(tools,23,"aegis-source","Lycanites Mobs");
          if(I18n.hasKey("ceqol.tools.more")){
            click(tools,27);
            for(int group=0;group<4;group++){
              click(tools,30+group);
              requireSearchTarget(tools,"ClientToolsScreen",30+group);
              for(int pos=0;pos<10;pos++){
                String label=button(tools,100+group*10+pos).displayString;
                checkSource(tools,100+group*10+pos,null);
                if(label.startsWith("ceqol.") || label.contains("Format error"))throw new AssertionError(label);
              }
              if(group==0)checkSource(tools,104,"frogs-source","Dynamic Surroundings","Quark");
              if(group==3)checkSource(tools,136,"heartbeat-source","First Aid","Enhanced Visuals","Dynamic Surroundings","Jason's more rf bauble");
              click(tools,new int[]{101,116,124,137}[group]);
              capture("sound-presets-"+group);
            }
            click(tools,28);
          }
        }
        capture("client-tools-"+i);
        if(i==0){
          GuiTextField distance = (GuiTextField)((List<?>)HudChecks.field(tools,"fields")).get(1);
          distance.setText("999");
          click(tools,0);
          if(mc.currentScreen!=tools || !Arrays.equals(initial,contents(config)))throw new AssertionError("Invalid distance saved");
          distance.setText("55");
        }
        click(tools,0);
        if(mc.currentScreen!=home)throw new AssertionError("Tool settings not saved");
      }
      String saved=readCfg("ceqol-tools.cfg");
      if(I18n.hasKey("ceqol.tools.origin"))checkRecentSources(mc,home);
      if(!saved.contains("range=55") || !saved.contains("showCost=true") || !saved.contains("aegis=true"))
        throw new AssertionError("Missing saved client settings");
      if (I18n.hasKey("ceqol.tools.more")) {
        for(String key:new String[]{"THUNDER","VILLAGER","ROAR","RINGING"})
          if(!saved.contains(key))throw new AssertionError("Missing preset "+key);
        for(int g=0;g<4;g++){
          querySettings(home,new String[]{"打雷","村民","龙吼","耳鸣"}[g]);
          click(home,settingsResults(home).get(0).id);
          tools=mc.currentScreen;
          requireSearchTarget(tools,"ClientToolsScreen",30+g);
          click(tools,100+10*g);
          HudChecks.input(tools,"keyTyped","func_73869_a",new Class[]{char.class,int.class},(char)0,Keyboard.KEY_ESCAPE);
          click(tools,1);
          if(!saved.equals(readCfg("ceqol-tools.cfg")))throw new AssertionError("Cancellation wrote preset changes");
        }
        System.out.println("SOUND_PRESETS_PASS 40 labels, 4 groups, search, save and cancel");
      }
      if(I18n.hasKey("ceqol.tools.mobs")) {
        querySettings(home,"紫火");
        click(home,settingsResults(home).get(0).id);
        tools=mc.currentScreen;
        requireSearchTarget(tools,"ClientToolsScreen",13);
        for(int id:new int[]{40,42,45,44}) click(tools,id);
        capture("mob-highlights");
        if(I18n.hasKey("ceqol.tools.mobs.performance")) {
          click(tools,62);
          for (int id:new int[]{64,66,65}) click(tools,id);
          capture("highlight-performance");
          if (I18n.hasKey("ceqol.tools.mobs.byType")) {
            click(tools,68);
            GuiScreen display=mc.currentScreen;
            if(!display.getClass().getSimpleName().equals("MobDisplayScreen"))throw new AssertionError(display);
            click(display,11);
            click(display,22);
            click(display,23);
            GuiTextField rgb=(GuiTextField)HudChecks.field(display,"color");
            rgb.setText("GG1234");click(display,0);
            if(mc.currentScreen!=display)throw new AssertionError("invalid color accepted");
            capture("type-invalid");
            click(display,33);
            capture("type-display");
            click(display,0);
            if(mc.currentScreen!=tools)throw new AssertionError("lost performance screen");
            click(tools,68);display=mc.currentScreen;
            click(display,11);click(display,24);click(display,1);
            if(!saved.equals(readCfg("ceqol-tools.cfg")))throw new AssertionError("draft written early");
          }
          List<?> inputs=(List<?>)HudChecks.field(tools,"fields");
          GuiTextField radius=(GuiTextField)inputs.get(0), amount=(GuiTextField)inputs.get(1);
          if(!"32".equals(radius.getText())||!"12".equals(amount.getText()))throw new AssertionError("balanced limits");
          radius.setText("0");click(tools,0);
          if(mc.currentScreen!=tools)throw new AssertionError("saved zero radius");
          radius.setText("24");amount.setText("257");click(tools,63);
          if(!((Boolean)HudChecks.field(tools,"performance")))throw new AssertionError("accepted excessive count");
          amount.setText("7");click(tools,67);click(tools,63);
          click(tools,61);
        }
        checkSource(tools,42,"champion-source","Champions");
        checkSource(tools,45,null,"Scaling Health");
        checkSource(tools,61,"glow-source","CE QoL");
        if(I18n.hasKey("ceqol.tools.mobs.glow")) {
          click(tools,60);
          click(tools,61);
        }
        click(tools,41);
        click(tools,57);
        capture("mob-roster");
        for(int id=50;id<58;id++)checkSource(tools,id,null);
        checkSource(tools,50,null,"Defiled Lands");
        checkSource(tools,52,"pixie-source","Familiar Fauna","Ice and Fire");
        checkSource(tools,55,null,"Minecraft");
        GuiTextField extra = (GuiTextField)((List<?>)HudChecks.field(tools,"fields")).get(0);
        extra.setText("bad::id");
        click(tools,0);
        if(!saved.equals(readCfg("ceqol-tools.cfg")))throw new AssertionError("Invalid roster saved");
        extra.setText("minecraft:witch");
        click(tools,48);
        click(tools,12);
        click(tools,13);
        click(tools,0);
        saved=readCfg("ceqol-tools.cfg");
        if(I18n.hasKey("ceqol.tools.mobs.glow") && (!saved.contains("glow=true") || !saved.contains("boxes=false")))
          throw new AssertionError("Independent outline options not saved");
        if(I18n.hasKey("ceqol.tools.mobs.performance") &&
                (!saved.contains("glowRange=24")||!saved.contains("glowLimit=7")||!saved.contains("avoidOverlap=false")))
          throw new AssertionError("Missing glow settings");
        if(I18n.hasKey("ceqol.tools.mobs.byType")) {
          for(String s:new String[]{"championColor="+0xff5555,"championGlow=false","labelPriority=RARE"})
            if(!saved.contains(s))throw new AssertionError("missing "+s);
          System.out.println("MOB_DISPLAY_PASS validation apply cancel");
        }
        for(String k:new String[]{"rare=true","champion=true","blight=true","stars=4","SERPENT=true","minecraft:witch","range=55","THUNDER"})
          if(!saved.contains(k))throw new AssertionError("Missing "+k);
        click(home,18);
        tools=mc.currentScreen;
        click(tools,13);
        click(tools,43);
        click(tools,1);
        if(!saved.equals(readCfg("ceqol-tools.cfg")))throw new AssertionError("Cancel wrote stars");
        System.out.println("MOB_SETTINGS_PASS search tabs roster validation save cancel");
      }
      if(I18n.hasKey("ceqol.tools.actions")) {
        for(String query:new String[]{"附魔规划","附魔预览","自动重铸","灵魂出窍","快速添加地图路径点"}){
          querySettings(home,query);
          click(home,settingsResults(home).get(0).id);
          tools=mc.currentScreen;
          requireSearchTarget(tools,"ClientToolsScreen",14);
          if(query.equals("附魔规划")){
            for(int i=70;i<=74;i++) click(tools,i);
            if(I18n.hasKey("ceqol.keys.title")) {
              click(tools,83);
              if(!mc.currentScreen.getClass().getSimpleName().equals("ShortcutScreen"))throw new AssertionError("shortcut focus");
              click(mc.currentScreen,0);
              if(mc.currentScreen!=tools)throw new AssertionError("lost tools draft");
            }
            checkSource(tools,70,null,"Minecraft");
            checkSource(tools,71,null,"Minecraft");
            checkSource(tools,72,"reforge-source","Quality Tools");
            checkSource(tools,73,null,"CE QoL");
            checkSource(tools,74,"waypoint-source","Xaero's Minimap");
            GuiTextField limit=(GuiTextField)((List<?>)HudChecks.field(tools,"fields")).get(0);
            limit.setText("65"); click(tools,0);
            if(mc.currentScreen!=tools)throw new AssertionError("invalid roll limit");
            limit.setText("12");
            click(tools,12);click(tools,14);
            capture("actions");
            click(tools,0);
            for(String k:new String[]{"PLAN=true","PREVIEW=true","CAMERA=true","AUTO=true","POINT=true","attempts=12"})
              if(!readCfg("ceqol-tools.cfg").contains(k))throw new AssertionError(k);
          } else click(tools,1);
        }
        System.out.println("QUICK_SETTINGS_PASS");
      }
      System.out.println("SMOKE_TOOLS_PASS search=true cancel=true validation=true persistence=true");
    }

    private static void querySettings(GuiScreen home, String query) throws Exception {
      click(home, 12);
      GuiTextField field = (GuiTextField) HudChecks.field(home, "search");
      HudChecks.input(home, "mouseClicked", "func_73864_a", new Class[]{int.class, int.class, int.class},
              field.x + 5, field.y + 5, 0);
      for (char character : query.toCharArray()) {
        HudChecks.input(home, "keyTyped", "func_73869_a", new Class[]{char.class, int.class}, character, 0);
      }
    }

    private static void requireSearchTarget(GuiScreen screen, String name, int id) throws Exception {
      if (!name.equals(screen.getClass().getSimpleName())) throw new AssertionError("Expected " + name + ", got " + screen);
      GuiButton target = button(screen, id);
      if (!target.visible || !((Boolean) HudChecks.field(target, "selected"))) {
        throw new AssertionError("Search did not highlight visible setting " + id);
      }
    }

    private static void checkSettingsOnboarding(Minecraft mc, GuiScreen home) throws Exception {
      if (!I18n.hasKey("ceqol.config.home.guide.button")
              || !I18n.format("ceqol.config.home.guide.button").equals(button(home, 17).displayString)) {
        throw new AssertionError("Settings usage guide entry is missing");
      }
      click(home, 17);
      GuiScreen guide = mc.currentScreen;
      if (!guide.getClass().getSimpleName().equals("SettingsChangesScreen")) {
        throw new AssertionError("Settings guide did not open");
      }
      List<String> lines = reviewLines(guide);
      for (String topic : Arrays.asList("guide.3", "guide.4", "guide.6", "guide.drops", "guide.backups")) {
        if (!I18n.hasKey("ceqol.config.home." + topic)
                || !lines.contains(I18n.format("ceqol.config.home." + topic))) {
          throw new AssertionError("Settings guide is missing " + topic);
        }
      }
      capture("settings-usage-guide");
      click(guide, 1);
      if (mc.currentScreen != home) throw new AssertionError("Guide did not return to the settings home");

      click(home, 1);
      GuiScreen temperature = mc.currentScreen;
      checkGuidePage(mc, temperature, 905, "temperature-usage-guide");
      click(temperature, 302);
      GuiScreen map = mc.currentScreen;
      checkGuidePage(mc, map, 3, "map-temperature-usage-guide");
      click(map, 2);
      click(temperature, 3);

      click(home, 3);
      GuiScreen thirst = mc.currentScreen;
      capture("thirst-settings-onboarding");
      checkGuidePage(mc, thirst, 5, "thirst-usage-guide");
      click(thirst, 4);

      click(home, 6);
      GuiScreen fishing = mc.currentScreen;
      capture("fishing-settings-onboarding");
      checkGuidePage(mc, fishing, 12, "fishing-usage-guide");
      click(fishing, 9);

      click(home, 2);
      GuiScreen controls = mc.currentScreen;
      checkGuidePage(mc, controls, 8, "controls-usage-guide");
      click(controls, 7);
      GuiScreen profiles = mc.currentScreen;
      checkGuidePage(mc, profiles, 11, "key-profiles-usage-guide");
      click(profiles, 0);
      click(controls, 1);
      if (mc.currentScreen != home) throw new AssertionError("Guide navigation lost the settings home");
      System.out.println("SMOKE_SETTINGS_ONBOARDING_PASS home=true temperature=true map=true thirst=true "
              + "fishing=true controls=true profiles=true back=true");
    }

    private static void checkGuidePage(Minecraft mc, GuiScreen parent, int open, String image) throws Exception {
      click(parent, open);
      GuiScreen guide = mc.currentScreen;
      if (!guide.getClass().getSimpleName().equals("SettingsChangesScreen") || reviewLines(guide).isEmpty()) {
        throw new AssertionError("Missing usage guide for " + parent.getClass().getSimpleName());
      }
      capture(image);
      int width = guide.width, height = guide.height;
      try {
        guide.setWorldAndResolution(mc, 148, 90);
        if (((List<?>) HudChecks.field(guide, "lines")).isEmpty() || !button(guide, 3).visible) {
          throw new AssertionError("Very small guide lost its instructions or paging");
        }
        click(guide, 3);
        if ((Integer) HudChecks.field(guide, "page") != 1) throw new AssertionError("Guide could not page forward");
      } finally {
        guide.setWorldAndResolution(mc, width, height);
      }
      click(guide, 1);
      if (mc.currentScreen != parent) throw new AssertionError("Guide did not return to " + parent.getClass().getSimpleName());
    }

    private static byte[] contents(File file) throws java.io.IOException {
      return file.exists() ? java.nio.file.Files.readAllBytes(file.toPath()) : null;
    }

    private static void checkFeatureSwitches(Minecraft mc, GuiScreen home) throws Exception {
      File file = new File(mc.gameDir, "config/" + FeatureConfig.FILE_NAME);
      byte[] initial = contents(file);
      click(home, 9);
      GuiScreen page = mc.currentScreen;
      assertStyledButtons(page);
      if (!page.getClass().getSimpleName().equals("FeatureConfigScreen")) throw new AssertionError("Missing feature page");
      for (Feature feature : Feature.values()) {
        String key = "ceqol.features." + feature.key;
        if (!I18n.hasKey(key) || !I18n.hasKey(key + ".help") || feature.enabled() != feature.defaultEnabled) {
          throw new AssertionError("Missing description or default for " + feature.key);
        }
      }
      int width = page.width, height = page.height;
      page.setWorldAndResolution(mc, 208, 210);
      if (!button(page, 3).enabled) throw new AssertionError("Small feature window cannot page");
      EnumSet<Feature> visible = EnumSet.noneOf(Feature.class);
      while (true) {
        for (GuiButton item : buttons(page)) {
          if (item.id >= 10 && item.visible) visible.add(Feature.values()[item.id - 10]);
        }
        if (!button(page, 3).enabled) break;
        click(page, 3);
      }
      if (!visible.equals(EnumSet.allOf(Feature.class))) {
        throw new AssertionError("Some feature switches are inaccessible in a small window: " + visible);
      }
      click(page, 1);
      click(home, 9);
      page = mc.currentScreen;
      if (page.width != width || page.height != height) page.setWorldAndResolution(mc, width, height);
      click(page, 10);
      if (!Feature.QUALITY_PANEL.enabled() || !button(page, 0).enabled) throw new AssertionError("Unsaved toggle was applied");
      click(page, 1);
      if (mc.currentScreen != home || !Arrays.equals(initial, contents(file))) throw new AssertionError("Cancel unexpectedly wrote feature switches");
      click(home, 9);
      page = mc.currentScreen;
      if (Boolean.getBoolean("smoke.expectFeatureReview")) checkFeatureReview(mc, page, file);
      firstFeaturePage(page);
      capture("feature-switches-zh");
      while (true) {
        for (GuiButton item : new ArrayList<>(buttons(page))) {
          if (item.id >= 10 && item.visible && Feature.values()[item.id - 10].defaultEnabled) click(page, item.id);
        }
        GuiButton next = buttons(page).stream().filter(item -> item.id == 3 && item.enabled).findFirst().orElse(null);
        if (next == null) break;
        click(page, next.id);
      }
      capture("feature-switches-last-page");
      click(page, 0);
      if (Boolean.getBoolean("smoke.expectFeatureReview")) {
        GuiScreen review = mc.currentScreen;
        if (!Arrays.equals(initial, contents(file))) throw new AssertionError("Review wrote feature options");
        click(review, 0);
      }
      if (mc.currentScreen != home || !file.isFile()) throw new AssertionError("Feature settings were not saved");
      for (Feature feature : Feature.values()) {
        if (feature.enabled() != (feature.restart && feature.defaultEnabled)) throw new AssertionError("Incorrect effect timing: " + feature.key);
      }
      if (!FeatureConfig.get().saved().isEmpty()) throw new AssertionError("Disabled features were not persisted");
      Class<?> tileClass = Class.forName("com.tmtravlr.qualitytools.reforging.TileEntityReforgingStation");
      Object tile = tileClass.getConstructor().newInstance();
      GuiScreen station = (GuiScreen) Class.forName("com.tmtravlr.qualitytools.reforging.GuiReforgingStation")
              .getConstructor(net.minecraft.entity.player.InventoryPlayer.class, tileClass)
              .newInstance(new net.minecraft.entity.player.InventoryPlayer(null), tile);
      GuiOpenEvent opening = new GuiOpenEvent(station);
      new dev.rlcraftceaddons.reforgingquality.QualityPanel().open(opening);
      if (opening.getGui() != station) throw new AssertionError("Disabling both reforge options replaced the original station");
      if (Boolean.getBoolean("smoke.expectFeatureReview")) {
        click(home, 9);
        page = mc.currentScreen;
        // Outside zh_cn the language restriction takes precedence over restart status.
        requireFeatureState(page, Feature.CHINESE_TRANSLATIONS,
                "zh_cn".equals(mc.gameSettings.language) ? "RESTART_PENDING" : "CHINESE_ONLY");
        if (!Feature.CHINESE_TRANSLATIONS.enabled() || FeatureConfig.get().saved().contains(Feature.CHINESE_TRANSLATIONS)) {
          throw new AssertionError("Translation toggle must remain pending until restart");
        }
        requireFeatureState(page, Feature.FISHING_SUMMARY, "DISABLED");
        capture("feature-restart-pending");
        clickFeature(page, Feature.CHINESE_TRANSLATIONS);
        click(page, 0);
        GuiScreen review = mc.currentScreen;
        if (!reviewLines(review).contains(I18n.format("ceqol.features.review.cancel_restart"))) {
          throw new AssertionError("Reverting a pending change should not require restarting");
        }
        click(review, 1);
        click(page, 1);
        System.out.println("SMOKE_FEATURE_STATUS_PASS missingDependency=true activeState=true pendingRestart=true reviewCancelsRestart=true");
      }
      FeatureConfig.get().save(EnumSet.of(Feature.QUALITY_PANEL, Feature.QUALITY_PREVIEW,
              Feature.RS_QUALITY_TRANSFER, Feature.FISHING_SUMMARY,
              Feature.TEMPERATURE_ITEM_TOOLTIP, Feature.MOB_DROP_LOOKUP_SHORTCUT, Feature.QUALITY_TARGET_NOTICE));
      checkBookKey(mc);
      System.out.println("SMOKE_FEATURE_SWITCHES_PASS localized=" + Feature.values().length
              + " paged=true staged=true cancel=true save=true restartPending=true originalStation=true");
    }

    // Synthetic menu-only Forge player and local LWJGL 2 state. No OS input is sent.
    private static void checkBookKey(Minecraft mc) throws Exception {
      if(mc.player!=null || mc.world!=null)throw new AssertionError("Not at menu");
      EnumSet<Feature> original=FeatureConfig.get().saved(), edited=original.clone();
      edited.add(Feature.EXTRA_TOOLTIPS);
      java.lang.reflect.Field buffer=Keyboard.class.getDeclaredField("keyDownBuffer");
      buffer.setAccessible(true);
      java.nio.ByteBuffer keys=(java.nio.ByteBuffer)buffer.get(null);
      int code=mc.gameSettings.keyBindSneak.getKeyCode();
      byte old=keys.get(code);
      try {
        net.minecraft.client.network.NetHandlerPlayClient handler=new net.minecraft.client.network.NetHandlerPlayClient(
            mc,mc.currentScreen,new net.minecraft.network.NetworkManager(net.minecraft.network.EnumPacketDirection.CLIENTBOUND),
            mc.getSession().getProfile());
        net.minecraft.client.multiplayer.WorldClient sandbox=new net.minecraft.client.multiplayer.WorldClient(handler,
            new net.minecraft.world.WorldSettings(52L,net.minecraft.world.GameType.SURVIVAL,false,false,
            net.minecraft.world.WorldType.FLAT),0,net.minecraft.world.EnumDifficulty.NORMAL,mc.profiler);
        mc.player=new net.minecraft.client.entity.EntityPlayerSP(mc,sandbox,handler,
            new net.minecraft.stats.StatisticsManager(),new net.minecraft.stats.RecipeBook());
        ItemStack book=net.minecraft.item.ItemEnchantedBook.getEnchantedItemStack(
            new net.minecraft.enchantment.EnchantmentData(net.minecraft.init.Enchantments.SHARPNESS,3));
        book.setRepairCost(7);
        FeatureConfig.get().save(edited);
        for(int step=0;step<3;step++) {
          if(step==2)FeatureConfig.get().save(original);
          keys.put(code,(byte)(step==0?0:1));
          List<String> tip=book.getTooltip(mc.player,net.minecraft.client.util.ITooltipFlag.TooltipFlags.NORMAL);
          boolean match=tip.toString().contains(I18n.format("ceqol.extra.cost",3));
          if(match!=(step==1))throw new AssertionError("Extra tooltip step "+step+" "+tip);
          if(step==1 && !tip.toString().contains(I18n.format("ceqol.extra.work",7,3)))
            throw new AssertionError("Missing repair cost "+tip);
        }
        System.out.println("SMOKE_BOOK_KEY_PASS key="+code+" released=false held=true disabled=false");
      } finally {
        keys.put(code,old);
        mc.player=null;
        FeatureConfig.get().save(original);
      }
    }

    private static void firstFeaturePage(GuiScreen page) throws Exception {
      while (buttons(page).stream().anyMatch(item -> item.id == 2 && item.enabled)) click(page, 2);
    }

    private static void clickFeature(GuiScreen page, Feature feature) throws Exception {
      int id = 10 + feature.ordinal();
      firstFeaturePage(page);
      while (buttons(page).stream().noneMatch(item -> item.id == id && item.visible)) {
        if (buttons(page).stream().noneMatch(item -> item.id == 3 && item.enabled)) {
          throw new AssertionError("Cannot reach feature " + feature.key);
        }
        click(page, 3);
      }
      click(page, id);
    }

    private static void checkFeatureReview(Minecraft mc, GuiScreen page, File file) throws Exception {
      byte[] initial = contents(file);
      requireFeatureState(page, Feature.LOOT_TABLE_DROPS, "MISSING");
      requireFeatureState(page, Feature.FISHING_SUMMARY, "ENABLED");
      clickFeature(page, Feature.CHINESE_TRANSLATIONS);
      clickFeature(page, Feature.FISHING_SUMMARY);
      requireFeatureState(page, Feature.FISHING_SUMMARY, "ENABLED");
      click(page, 0);
      GuiScreen review = mc.currentScreen;
      if (!review.getClass().getSimpleName().equals("SettingsChangesScreen")) throw new AssertionError("Missing feature review");
      List<String> lines = reviewLines(review);
      String prefix = "ceqol.features.";
      String on = I18n.format("options.on"), off = I18n.format("options.off");
      List<String> expected = Arrays.asList(
          I18n.format(prefix + "review.change", I18n.format(prefix + "fishingSummary"), on, off),
          I18n.format(prefix + "live"),
          I18n.format(prefix + "review.change", I18n.format(prefix + "chineseTranslations"), on, off),
          I18n.format(prefix + "restart"));
      if (!expected.equals(lines) || !Arrays.equals(initial, contents(file)) || !Feature.FISHING_SUMMARY.enabled()) {
        throw new AssertionError("Review did not show the two staged changes and their timing: " + lines);
      }
      capture("feature-confirm-review");
      click(review, 1);
      if (mc.currentScreen != page || !button(page, 0).enabled || !Arrays.equals(initial, contents(file))) {
        throw new AssertionError("Returning from review lost the draft or saved it");
      }
      clickFeature(page, Feature.CHINESE_TRANSLATIONS);
      clickFeature(page, Feature.FISHING_SUMMARY);
      if (button(page, 0).enabled) throw new AssertionError("Reverted draft should have no changes");
      System.out.println("SMOKE_FEATURE_REVIEW_PASS changedOnly=true timings=true noWrite=true returnsToDraft=true");
    }

    private static List<String> reviewLines(GuiScreen review) throws Exception {
      List<String> text = new ArrayList<>();
      for (Object line : (List<?>) HudChecks.field(review, "content")) {
        text.add((String) HudChecks.field(line, "text"));
      }
      return text;
    }

    private static void requireFeatureState(GuiScreen page, Feature feature, String expected) throws Exception {
      Map<?, ?> states = (Map<?, ?>) HudChecks.field(page, "states");
      if (!expected.equals(((Enum<?>) states.get(feature)).name())) {
        throw new AssertionError("Unexpected state for " + feature.key + ": " + states.get(feature));
      }
    }

    private static void clickHomeTab(GuiScreen screen, int id) throws Exception {
      GuiButton button = buttons(screen).stream().filter(entry -> entry.id == id).findFirst().get();
      HudChecks.input(screen, "mouseClicked", "func_73864_a", new Class[]{int.class, int.class, int.class},
        button.x + button.width / 2, button.y + button.height / 2, 0);
    }

    static void openBySearch(GuiScreen screen,int id)throws Exception {
      String name=I18n.format(id==4 ? "ceqol.features.qualityPanel":"ceqol.config.home.entry."+id);
      querySettings(screen,name);
      String source=id==4?"Quality Tools":id==1||id==3?"Simple Difficulty":"";
      String annotated=source.isEmpty()||!I18n.hasKey("ceqol.nav.source")?name:I18n.format("ceqol.nav.source",name,source);
      for(int page=0;page<30;page++){
        for(GuiButton result:settingsResults(screen))if(result.displayString.equals(name)||result.displayString.equals(annotated)){
          click(screen,result.id);return;
        }
        if(buttons(screen).stream().noneMatch(b->b.id==14&&b.enabled)) break;
        click(screen,14);
      }
      throw new AssertionError("Missing search route "+name);
    }
    private static void click(GuiScreen screen,int id) throws Exception {
      if(screen instanceof CEQoLConfigScreen && (id==1 || id>=3 && id<=9 || id==18)){
        openBySearch(screen,id);return;
      }
      List<GuiButton> list=buttons(screen);for(GuiButton button:list)if(button.id==id){action(screen,button,list);return;}
      throw new AssertionError("Missing button "+id);
    }
    private static void requirePresetPreview(GuiScreen screen) {
      if(screen==null || !screen.getClass().getSimpleName().equals("PresetChangesScreen"))
        throw new AssertionError("Missing preset field changes preview");
    }
    private static void verifyPresetPreviewRows(GuiScreen screen)throws Exception {
      List<?> rendered=(List<?>)HudChecks.field(screen,"lines");
      List<String> rows=new ArrayList<>();
      for(Object line:rendered)rows.add((String)HudChecks.field(line,"text"));
      String field="ceqol.presets.field.";
      String row="ceqol.presets.preview.change";
      String scale=I18n.format(field+"temperature.scale");
      String reserve=I18n.format(field+"fishing.durabilityReserve");
      String tooltip=I18n.format(field+"hydration.showTooltip");
      if(scale.equals(field+"temperature.scale") || reserve.equals(field+"fishing.durabilityReserve")
              || tooltip.equals(field+"hydration.showTooltip")
              || !rows.contains(I18n.format(row,scale,"1.6","1.25"))
              || !rows.contains(I18n.format(row,reserve,"37","11"))
              || !rows.contains(I18n.format(row,tooltip,I18n.format("options.off"),I18n.format("options.on"))))
        throw new AssertionError("Preset fields or before/after values missing: "+rows);
      if(rows.stream().anyMatch(line->line.contains(I18n.format(field+"fishing.protectRod"))))
        throw new AssertionError("Unchanged protection setting present in preview");
    }
    private static void verifyPresetPreviewPages(GuiScreen screen)throws Exception {
      Minecraft mc=Minecraft.getMinecraft();
      int width=screen.width,height=screen.height;
      try {
        screen.setWorldAndResolution(mc,300,130);
        click(screen,3);
        if((Integer)HudChecks.field(screen,"page")!=1)throw new AssertionError("Preset preview could not page down");
        click(screen,2);
        if((Integer)HudChecks.field(screen,"page")!=0)throw new AssertionError("Preset preview could not page up");
      } finally {
        screen.setWorldAndResolution(mc,width,height);
      }
    }
    private static void editPresetColors(GuiScreen screen)throws Exception {
      click(screen,103);click(screen,201);
      @SuppressWarnings("unchecked")
      Map<ThemeColorField,GuiTextField> fields=(Map<ThemeColorField,GuiTextField>)HudChecks.field(screen,"colorFields");
      fields.get(ThemeColorField.SEVERE_COLD).setText(MANUAL_CHANGED_COLOR);
      fields.get(ThemeColorField.COLD).setText(MANUAL_UNCHANGED_COLOR);
      click(screen,2);
    }
    private static void replacePresetColors(JsonObject state) {
      JsonObject temperature=state.getAsJsonObject("temperature");
      temperature.addProperty("theme.severeCold",MANUAL_CHANGED_COLOR);
      temperature.addProperty("theme.cold",MANUAL_UNCHANGED_COLOR);
    }
    private static void assertManualPresetColors() {
      if(!MANUAL_CHANGED_COLOR.equals(HudConfig.theme.severeCold) || !MANUAL_UNCHANGED_COLOR.equals(HudConfig.theme.cold))
        throw new AssertionError("Ordinary preset undo lost newer manual colors: severeCold="+HudConfig.theme.severeCold
                +", cold="+HudConfig.theme.cold);
    }
    private static void assertPresetState(JsonObject expected,String operation)throws Exception {
      PresetSchema schema=new PresetSchema();
      JsonObject live=schema.capture("all",false);
      File configDir=new File(Minecraft.getMinecraft().gameDir,"config");
      for(String group:PresetSchema.GROUPS) {
        JsonObject values=expected.getAsJsonObject(group);
        for(Map.Entry<String,JsonElement> field:values.entrySet()) {
          JsonElement actual=live.getAsJsonObject(group).get(field.getKey());
          if(!field.getValue().equals(actual))throw new AssertionError(operation+" changed "+group+"."+field.getKey()
                  +" from expected "+field.getValue()+" to "+actual);
        }
        if(!schema.matches(ConfigFileStore.read(new File(configDir,schema.file(group))),group,values))
          throw new AssertionError(operation+" did not persist expected "+group+" settings");
      }
    }
    private static int changedPresetFields(JsonObject before,JsonObject after) {
      int count=0;
      for(String group:PresetSchema.GROUPS) {
        JsonObject values=after.getAsJsonObject(group);
        for(Map.Entry<String,JsonElement> field:before.getAsJsonObject(group).entrySet())
          if(!field.getValue().equals(values.get(field.getKey())))count++;
      }
      return count;
    }
    private static void verifyPresetUndoPrompt(GuiScreen screen,int fields) {
      if(!(screen instanceof GuiYesNo))throw new AssertionError("Ordinary preset undo or redo was not confirmed");
      GuiYesNo prompt=(GuiYesNo)screen;
      String key="ceqol.presets.undo",detailKey=key+"_detail";
      String title=net.minecraftforge.fml.relauncher.ReflectionHelper.getPrivateValue(GuiYesNo.class,
              prompt,"messageLine1","field_146351_f");
      String detail=net.minecraftforge.fml.relauncher.ReflectionHelper.getPrivateValue(GuiYesNo.class,
              prompt,"messageLine2","field_146354_r");
      if(!I18n.format(key).equals(title) || key.equals(title)
              || !I18n.format(detailKey,fields).equals(detail) || !detail.contains(Integer.toString(fields)))
        throw new AssertionError("Missing localized ordinary preset confirmation for "+fields+" fields: "+title+" / "+detail);
    }
    private static double tempScale()throws Exception {return Class.forName("dev.rlcraftceaddons.sdtemperaturehud.config.HudConfig").getField("scale").getDouble(null);}
    private static boolean thirstTooltip()throws Exception {return Class.forName("dev.rlcraftceaddons.thirstpreview.ThirstPreviewConfig").getField("showTooltip").getBoolean(null);}
    private static int fishingReserve()throws Exception {return Class.forName("com.northwestwind.forgeautofish.AutoFishSettings").getField("durabilityReserve").getInt(null);}
    private static String readCfg(String name)throws Exception {return new String(java.nio.file.Files.readAllBytes(new File(Minecraft.getMinecraft().gameDir,"config/"+name).toPath()),java.nio.charset.StandardCharsets.UTF_8);}
  }
  public static final class CountingBinding extends net.minecraft.client.settings.KeyBinding {
    static int calls;
    CountingBinding(String name,int code){super(name,code,"smoke.category");}
    @Override public boolean conflicts(net.minecraft.client.settings.KeyBinding other){calls++;return super.conflicts(other);}
  }
  public static final class HudChecks {
    private static boolean active;private static int frames,stage;private static GuiScreen parent;
    private static Map<String,byte[]> beforeFiles;private static com.google.gson.JsonObject beforeLive;
    private static com.google.gson.JsonObject beforeLayout, afterProtectionChange;
    static void start(){active=true;stage=0;frames=0;parent=new CEQoLConfigScreen(new GuiMainMenu());Minecraft.getMinecraft().displayGuiScreen(parent);}
    static Object field(Object target, String name) throws Exception {
      for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass()) {
        java.lang.reflect.Field field;
        try { field = type.getDeclaredField(name); }
        catch (NoSuchFieldException missing) { continue; }
        field.setAccessible(true);
        return field.get(target);
      }
      throw new NoSuchFieldException(name);
    }
    static HudEditorSession session(GuiScreen screen)throws Exception{return (HudEditorSession)field(screen,"session");}
    static void input(GuiScreen screen,String name,String srg,Class<?>[] types,Object...args)throws Exception {
      java.lang.reflect.Method m;try{m=screen.getClass().getDeclaredMethod(name,types);}catch(NoSuchMethodException e){m=screen.getClass().getDeclaredMethod(srg,types);}m.setAccessible(true);m.invoke(screen,args);
    }
    static HudBounds bounds(GuiScreen screen,int panel)throws Exception {
      java.lang.reflect.Method m=screen.getClass().getDeclaredMethod("boundsFor",int.class);m.setAccessible(true);HudBounds b=(HudBounds)m.invoke(screen,panel);
      return b;
    }
    static void drag(GuiScreen screen,int panel,int dx,int dy)throws Exception {
      HudBounds b=bounds(screen,panel);
      int x=b.getX()+5,y=b.getY()+Math.min(5,b.getHeight()/2);
      input(screen,"mouseClicked","func_73864_a",new Class[]{int.class,int.class,int.class},x,y,0);
      input(screen,"mouseClickMove","func_146273_a",new Class[]{int.class,int.class,int.class,long.class},x+dx,y+dy,0,100L);
      input(screen,"mouseReleased","func_146286_b",new Class[]{int.class,int.class,int.class},x+dx,y+dy,0);
    }
    static void selectPanel(GuiScreen screen,String panel)throws Exception {
      String key="ceqol.hud.panel."+panel;
      String label=I18n.format(key);
      for(GuiButton button:GuiDrive.buttons(screen)) {
        if(!label.equals(TextFormatting.getTextWithoutFormattingCodes(button.displayString)))continue;
        if(key.equals(label) || Minecraft.getMinecraft().fontRenderer.getStringWidth(button.displayString)>button.width-8)
          throw new AssertionError("Missing or clipped panel label "+panel);
        int x=button.x+button.width/2,y=button.y+button.height/2;
        input(screen,"mouseClicked","func_73864_a",new Class[]{int.class,int.class,int.class},x,y,0);
        input(screen,"mouseReleased","func_146286_b",new Class[]{int.class,int.class,int.class},x,y,0);
        return;
      }
      throw new AssertionError("Missing HUD panel selector "+panel);
    }
    static void nudge(GuiScreen screen,int panel,int key,int dx,int dy)throws Exception {
      HudBounds[] before={bounds(screen,0),bounds(screen,1),bounds(screen,2)};
      input(screen,"keyTyped","func_73869_a",new Class[]{char.class,int.class},'\0',key);
      for(int i=0;i<before.length;i++) {
        HudBounds old=before[i];
        HudBounds expected=i==panel?new HudBounds(old.getX()+dx,old.getY()+dy,old.getWidth(),old.getHeight()):old;
        if(!expected.equals(bounds(screen,i)))
          throw new AssertionError("Arrow affected wrong panel, snapped, or moved the wrong distance: "+i+" expected="+expected+" actual="+bounds(screen,i));
      }
    }
    static void historyKey(GuiScreen screen,int key,boolean repeat)throws Exception {
      java.lang.reflect.Field bufferField=Keyboard.class.getDeclaredField("keyDownBuffer");
      java.lang.reflect.Field eventField=Keyboard.class.getDeclaredField("current_event");
      bufferField.setAccessible(true);
      eventField.setAccessible(true);
      java.nio.ByteBuffer down=(java.nio.ByteBuffer)bufferField.get(null);
      Object event=eventField.get(null);
      java.lang.reflect.Field repeatField=event.getClass().getDeclaredField("repeat");
      repeatField.setAccessible(true);
      byte previousControl=down.get(Keyboard.KEY_LCONTROL);
      boolean previousRepeat=repeatField.getBoolean(event);
      try {
        down.put(Keyboard.KEY_LCONTROL,(byte)1);
        repeatField.setBoolean(event,repeat);
        input(screen,"keyTyped","func_73869_a",new Class[]{char.class,int.class},'\0',key);
      } finally {
        down.put(Keyboard.KEY_LCONTROL,previousControl);
        repeatField.setBoolean(event,previousRepeat);
      }
    }
    static void checkDraftHistory(GuiScreen screen)throws Exception {
      HudEditorSession draft=session(screen);
      HudLayoutState initial=draft.temperature().state(HudPanel.COMPACT);
      HudLayoutState analysis=draft.temperature().state(HudPanel.ANALYSIS);
      FishingHudLayout fishing=draft.fishing();
      drag(screen,0,45,-25);
      HudLayoutState moved=draft.temperature().state(HudPanel.COMPACT);
      if(initial.equals(moved))throw new AssertionError("Fixture compact drag did not move");
      selectPanel(screen,"fishing");
      input(screen,"scaleSelected","scaleSelected",new Class[]{int.class},120);
      FishingHudLayout scaled=draft.fishing();
      if(scaled.equals(fishing))throw new AssertionError("Fixture wheel did not scale");
      historyKey(screen,Keyboard.KEY_Z,true);
      if(!scaled.equals(draft.fishing()))throw new AssertionError("Held undo repeated");
      input(screen,"keyTyped","func_73869_a",new Class[]{char.class,int.class},'\0',Keyboard.KEY_R);
      if(draft.fishing().scale()!=1)throw new AssertionError("Fixture reset did not reset scale");
      historyKey(screen,Keyboard.KEY_Z,false);
      if(!scaled.equals(draft.fishing()))throw new AssertionError("Undo did not restore pre-reset scale");
      historyKey(screen,Keyboard.KEY_Z,false);
      if(!fishing.equals(draft.fishing()) || !moved.equals(draft.temperature().state(HudPanel.COMPACT)))
        throw new AssertionError("Wheel undo changed another panel or failed to restore scale");
      historyKey(screen,Keyboard.KEY_Y,false);
      if(!scaled.equals(draft.fishing()))throw new AssertionError("Redo did not rescale");
      historyKey(screen,Keyboard.KEY_Z,false);
      nudge(screen,2,Keyboard.KEY_RIGHT,1,0);
      FishingHudLayout nudged=draft.fishing();
      historyKey(screen,Keyboard.KEY_Y,false);
      if(!nudged.equals(draft.fishing()))throw new AssertionError("New edit retained the redo branch");
      historyKey(screen,Keyboard.KEY_Z,false);
      historyKey(screen,Keyboard.KEY_Z,false);
      if(!initial.equals(draft.temperature().state(HudPanel.COMPACT)) || !fishing.equals(draft.fishing()))
        throw new AssertionError("Draft history did not return to its starting layouts");

      HudBounds b=bounds(screen,0);
      int x=b.getX()+5,y=b.getY()+Math.min(5,b.getHeight()/2);
      input(screen,"mouseClicked","func_73864_a",new Class[]{int.class,int.class,int.class},x,y,0);
      input(screen,"mouseClickMove","func_146273_a",new Class[]{int.class,int.class,int.class,long.class},x+30,y-15,0,100L);
      input(screen,"mouseClickMove","func_146273_a",new Class[]{int.class,int.class,int.class,long.class},x+45,y-25,0,200L);
      HudLayoutState resized=draft.temperature().state(HudPanel.COMPACT);
      if(initial.equals(resized))throw new AssertionError("Fixture partial drag did not move");
      int width=screen.width,height=screen.height;
      Minecraft mc=Minecraft.getMinecraft();
      screen.setWorldAndResolution(mc,256,174);
      historyKey(screen,Keyboard.KEY_Z,false);
      if(session(screen)!=draft || !initial.equals(draft.temperature().state(HudPanel.COMPACT)))
        throw new AssertionError("Resize split or lost the in-flight gesture");
      historyKey(screen,Keyboard.KEY_Y,false);
      if(!resized.equals(draft.temperature().state(HudPanel.COMPACT)))
        throw new AssertionError("Redo did not restore the exact moved layout");
      screen.setWorldAndResolution(mc,width,height);
      historyKey(screen,Keyboard.KEY_Z,false);
      input(screen,"mouseClicked","func_73864_a",new Class[]{int.class,int.class,int.class},x,y,0);
      input(screen,"mouseClickMove","func_146273_a",new Class[]{int.class,int.class,int.class,long.class},x,y,0,100L);
      input(screen,"mouseReleased","func_146286_b",new Class[]{int.class,int.class,int.class},x,y,0);
      historyKey(screen,Keyboard.KEY_Y,false);
      if(!resized.equals(draft.temperature().state(HudPanel.COMPACT)))
        throw new AssertionError("Click without movement cleared the redo branch");
      historyKey(screen,Keyboard.KEY_Z,false);
      if(!initial.equals(draft.temperature().state(HudPanel.COMPACT)) ||
          !analysis.equals(draft.temperature().state(HudPanel.ANALYSIS)) || !fishing.equals(draft.fishing()))
        throw new AssertionError("Undo did not preserve all untouched layouts");
      unchanged();
      System.out.println("SMOKE_HUD_DRAFT_HISTORY_PASS keyShortcuts=true multiFrameDrag=true tinyResize=true wheel=true reset=true nudge=true repeatIgnored=true branched=true noOpKeepsRedo=true filesUnchanged=true");
    }
    static void checkNamedSelection(GuiScreen screen)throws Exception {
      HudEditorSession draft=session(screen);
      Minecraft mc=Minecraft.getMinecraft();
      int width=screen.width,height=screen.height;
      HudLayoutState initialCompact=draft.temperature().state(HudPanel.COMPACT);
      HudLayoutState initialAnalysis=draft.temperature().state(HudPanel.ANALYSIS);
      FishingHudLayout fish=draft.fishing();
      screen.setWorldAndResolution(mc,280,180);
      selectPanel(screen,"analysis");
      selectPanel(screen,"compact");
      selectPanel(screen,"fishing");
      if(session(screen)!=draft || !initialCompact.equals(draft.temperature().state(HudPanel.COMPACT))
          || !initialAnalysis.equals(draft.temperature().state(HudPanel.ANALYSIS)) || !fish.equals(draft.fishing()))
        throw new AssertionError("Selector or minimum-size resize changed layout");
      screen.setWorldAndResolution(mc,width,height);
      FishingStatusHud.Line line=FishingStatusHud.measure("waiting_bite",screen.width);
      int fontHeight=mc.fontRenderer.FONT_HEIGHT;
      int y=screen.height/2;
      draft.fishing(fish.moveTo(4,y,screen.width,screen.height,line.width,fontHeight));
      for(HudPanel panel:HudPanel.values()) {
        int panelWidth=(Integer)field(screen,panel==HudPanel.COMPACT?"cw":"aw");
        int panelHeight=(Integer)field(screen,panel==HudPanel.COMPACT?"ch":"ah");
        HudBounds box=draft.temperature().bounds(panel,screen.width,screen.height,panelWidth,panelHeight);
        draft.temperature().select(panel);
        draft.temperature().beginDrag(box.getX(),box.getY(),screen.width,screen.height,panelWidth,panelHeight);
        draft.temperature().dragTo(4,y,screen.width,screen.height,panelWidth,panelHeight);
        draft.temperature().endDrag();
      }
      for(int panel=0;panel<3;panel++) {
        HudBounds box=bounds(screen,panel);
        if(box.getX()!=4 || box.getY()!=y)throw new AssertionError("Fixture panels did not overlap");
      }
      selectPanel(screen,"fishing");
      HudBounds original=bounds(screen,2), otherA=bounds(screen,0), otherB=bounds(screen,1);
      GuiDrive.capture("hud-avoid-before");
      GuiDrive.click(screen,6);
      if((Boolean)field(screen,"guides"))throw new AssertionError("Guides still enabled");
      GuiDrive.click(screen,6);
      GuiDrive.click(screen,7);
      HudBounds result=bounds(screen,2);
      if(!otherA.equals(bounds(screen,0)) || !otherB.equals(bounds(screen,1)))throw new AssertionError("Unselected panels moved");
      List<HudBounds> blocked=new ArrayList<>(Arrays.asList(otherA,otherB));
      for(Object area:(List<?>)field(screen,"references"))blocked.add((HudBounds)field(area,"bounds"));
      for(HudBounds b:blocked) {
        if(result.getX()<b.getX()+b.getWidth() && b.getX()<result.getX()+result.getWidth() &&
           result.getY()<b.getY()+b.getHeight() && b.getY()<result.getY()+result.getHeight())
          throw new AssertionError("Avoidance left an overlap: "+b);
      }
      GuiDrive.capture("hud-avoid-moved");
      GuiDrive.click(screen,8);
      GuiDrive.capture("hud-avoid-guide");
      input(screen,"keyTyped","func_73869_a",new Class[]{char.class,int.class},(char)0,Keyboard.KEY_ESCAPE);
      if(mc.currentScreen!=screen || draft.isClosed() || !result.equals(bounds(screen,2)))throw new AssertionError("Help lost the layout draft");
      historyKey(screen,Keyboard.KEY_Z,false);
      if(!original.equals(bounds(screen,2)))throw new AssertionError("Cannot undo avoidance");
      historyKey(screen,Keyboard.KEY_Y,false);
      if(!result.equals(bounds(screen,2)))throw new AssertionError("Cannot redo avoidance");
      historyKey(screen,Keyboard.KEY_Z,false);
      unchanged();
      System.out.println("SMOKE_HUD_AVOIDANCE_PASS otherPanelsUnchanged=true undo=true redo=true help=true");
      selectPanel(screen,"analysis");
      nudge(screen,1,Keyboard.KEY_RIGHT,1,0);
      selectPanel(screen,"compact");
      nudge(screen,0,Keyboard.KEY_DOWN,0,1);
      selectPanel(screen,"fishing");
      nudge(screen,2,Keyboard.KEY_UP,0,-1);
      GuiDrive.capture("hud-named-selection");
      for(int i=0;i<4;i++)nudge(screen,2,Keyboard.KEY_LEFT,i<3?-1:0,0);
      selectPanel(screen,"compact");
      HudBounds compact=bounds(screen,0);
      for(int i=0;i<compact.getY();i++)nudge(screen,0,Keyboard.KEY_UP,0,-1);
      nudge(screen,0,Keyboard.KEY_UP,0,0);
      unchanged();
      System.out.println("SMOKE_HUD_NAMED_SELECTION_PASS overlappedPanels=true onePixel=true noSnap=true fishingEdge=true temperatureEdge=true minimumSize=true");
    }
    static Map<String,byte[]> files()throws Exception {
      Map<String,byte[]> result=new HashMap<>();for(String name:new String[]{"config/sdtemperaturehud.cfg","config/ceqol.cfg","config/thirstpreview.cfg","options.txt"}) {
        java.nio.file.Path p=new File(Minecraft.getMinecraft().gameDir,name).toPath();result.put(name,java.nio.file.Files.exists(p)?java.nio.file.Files.readAllBytes(p):null);
      }return result;
    }
    static void unchanged()throws Exception {Map<String,byte[]> now=files();for(String key:beforeFiles.keySet())if(!Arrays.equals(beforeFiles.get(key),now.get(key)))throw new AssertionError("Draft wrote "+key);if(!beforeLive.equals(new PresetSchema().capture("all",false)))throw new AssertionError("Draft changed live settings");}
    static void captureBaseline()throws Exception{beforeFiles=files();beforeLive=new PresetSchema().capture("all",false);}
    static void tick(){if(!active || ++frames<12)return;frames=0;Minecraft mc=Minecraft.getMinecraft();GuiScreen screen=mc.currentScreen;
      try {
        if(stage==0){GuiDrive.capture("hud-main-entry");GuiDrive.click(screen,8);if(!(mc.currentScreen instanceof UnifiedHudEditor))throw new AssertionError("Unified editor not opened");stage=1;}
        else if(stage==1){
          if (Boolean.getBoolean("smoke.expectConfigButtons")) GuiDrive.assertStyledButtons(screen);
          GuiDrive.capture("hud-unified-initial");captureBaseline();HudEditorSession draft=session(screen);HudLayoutState initial=draft.temperature().state(HudPanel.COMPACT);
          if(Boolean.getBoolean("smoke.expectDraftHistory"))checkDraftHistory(screen);
          drag(screen,0,45,-25);if(initial.equals(draft.temperature().state(HudPanel.COMPACT)))throw new AssertionError("Compact mouse drag did not move");
          drag(screen,1,-45,-20);drag(screen,2,70,-35);if(draft.fishing().x()==AutoFishSettings.hudX)throw new AssertionError("Fishing drag did not move");
          unchanged();GuiDrive.capture("hud-unified-draft");int oldW=screen.width,oldH=screen.height;
          HudLayoutState moved=draft.temperature().state(HudPanel.COMPACT);FishingHudLayout fish=draft.fishing();screen.setWorldAndResolution(mc,oldW+40,oldH+20);
          if(session(screen)!=draft || !moved.equals(draft.temperature().state(HudPanel.COMPACT)) || !fish.equals(draft.fishing()))throw new AssertionError("Resize discarded draft");
          screen.setWorldAndResolution(mc,oldW,oldH);
          checkNamedSelection(screen);
          input(screen,"keyTyped","func_73869_a",new Class[]{char.class,int.class},'\0',Keyboard.KEY_ESCAPE);
          unchanged();if(!draft.isClosed() || mc.currentScreen!=parent)throw new AssertionError("Esc did not discard to parent");
          System.out.println("SMOKE_HUD_CANCEL_RESIZE_PASS mouseDrag=true configUnchanged=true resizeDraftRetained=true escDiscards=true");
          HudConfig.layout.version=0;net.minecraftforge.common.config.ConfigManager.sync("ceqol",net.minecraftforge.common.config.Config.Type.INSTANCE);HudSettings.refreshFromConfig();
          GuiDrive.click(parent,8);stage=2;
        }else if(stage==2){
          captureBaseline();HudEditorSession draft=session(screen);drag(screen,0,55,-25);drag(screen,1,-55,-35);drag(screen,2,85,-45);
          selectPanel(screen,"compact");nudge(screen,0,Keyboard.KEY_RIGHT,1,0);
          selectPanel(screen,"analysis");nudge(screen,1,Keyboard.KEY_DOWN,0,1);
          selectPanel(screen,"fishing");nudge(screen,2,Keyboard.KEY_LEFT,-1,0);
          if (Boolean.getBoolean("smoke.expectNextSettings")) {
            HudBounds beforeScale = bounds(screen,2);
            double oldScale = draft.fishing().scale();
            for (int i = 0; i < 10; i++) {
              input(screen,"scaleSelected","scaleSelected",new Class[]{int.class},120);
            }
            if (Math.abs(draft.fishing().scale() - oldScale - .5) > .001
                || bounds(screen,2).getHeight() <= beforeScale.getHeight()) {
              throw new AssertionError("Fishing did not scale with the selected HUD panel");
            }
            unchanged();
            GuiDrive.capture("hud-fishing-scale");
            System.out.println("SMOKE_FISHING_SCALE_PASS scale=" + draft.fishing().scale() + " draftOnly=true");
          }
          beforeLayout=beforeLive;
          Map<HudPanel,HudLayoutState> expected=draft.temperature().validatedStates(screen.width,screen.height,(Integer)field(screen,"cw"),(Integer)field(screen,"ch"),(Integer)field(screen,"aw"),(Integer)field(screen,"ah"));FishingHudLayout fish=draft.fishing();
          java.lang.reflect.Field serviceField=CEQoL.class.getDeclaredField("presetService");serviceField.setAccessible(true);Object actualService=serviceField.get(null);
          java.nio.file.Path blocked=new File(mc.gameDir,"hud-save-blocked").toPath();java.nio.file.Files.createDirectories(blocked.resolve("ceqol.cfg"));
          try{serviceField.set(null,new PresetService(blocked,()->{}));GuiDrive.click(screen,0);}finally{serviceField.set(null,actualService);}
          if(mc.currentScreen!=screen || draft.isClosed() || !fish.equals(draft.fishing()) || !(Boolean)field(screen,"failed"))throw new AssertionError("Failed save lost editor/draft");unchanged();GuiDrive.capture("hud-save-failure-draft");
          GuiDrive.click(screen,0);if(mc.currentScreen!=parent || !draft.isClosed())throw new AssertionError("Retry did not save/close");
          if(HudConfig.layout.version!=1 || Math.abs(HudConfig.layout.compactX-expected.get(HudPanel.COMPACT).getNormalizedX())>.00001 || Math.abs(HudConfig.layout.analysisX-expected.get(HudPanel.ANALYSIS).getNormalizedX())>.00001 || AutoFishSettings.hudX!=fish.x() || AutoFishSettings.hudBottom!=fish.bottom() || AutoFishSettings.hudScale!=fish.scale())throw new AssertionError("Saved layout mismatch");
          com.google.gson.JsonObject saved=new PresetSchema().capture("all",false);net.minecraftforge.common.config.ConfigManager.sync("ceqol",net.minecraftforge.common.config.Config.Type.INSTANCE);if(!saved.equals(new PresetSchema().capture("all",false)))throw new AssertionError("Normal sync lost layout");
          if(!Arrays.equals(beforeFiles.get("options.txt"),files().get("options.txt")) || !Arrays.equals(beforeFiles.get("config/thirstpreview.cfg"),files().get("config/thirstpreview.cfg")))throw new AssertionError("HUD save changed unrelated files");
          java.nio.file.Files.write(new File(mc.gameDir,"hud-expected.json").toPath(),saved.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
          System.out.println("SMOKE_HUD_SAVE_PASS legacyBothMigrated=true saveRetry=true cacheSurvivesSync=true unrelatedSettingsPreserved=true");
          GuiDrive.click(parent,8);stage=3;
        }else if(stage==3){
          GuiDrive.capture("hud-unified-saved");captureBaseline();HudEditorSession draft=session(screen);drag(screen,2,30,-10);
          MinecraftForge.EVENT_BUS.post(new GuiOpenEvent(new GuiMainMenu()));if(!draft.isClosed())throw new AssertionError("Replacement did not discard");unchanged();mc.displayGuiScreen(parent);
          checkCaches(mc);System.out.println("SMOKE_HUD_LIFECYCLE_PASS replacementDiscards=true");
          int reserve=AutoFishSettings.durabilityReserve;
          GuiDrive.click(parent,6);GuiScreen fishing=mc.currentScreen;
          GuiDrive.click(fishing,4);GuiDrive.click(fishing,0);
          if(mc.currentScreen!=parent || AutoFishSettings.durabilityReserve!=reserve+1)
            throw new AssertionError("Independent rod protection setting did not save");
          afterProtectionChange=new PresetSchema().capture("all",false);
          GuiDrive.click(parent,7);GuiDrive.click(mc.currentScreen,9);
          if(!(mc.currentScreen instanceof GuiYesNo))throw new AssertionError("Layout undo not confirmed");
          stage=4;
        }else if(stage==4){
          verifyUndoPrompt(screen);
          GuiDrive.capture("hud-layout-undo-confirm");
          GuiDrive.click(screen,1);
          if(!afterProtectionChange.equals(new PresetSchema().capture("all",false)))
            throw new AssertionError("Cancelled layout undo changed a setting");
          GuiDrive.click(mc.currentScreen,9);GuiDrive.click(mc.currentScreen,0);
          com.google.gson.JsonObject expectedUndo=new com.google.gson.JsonParser()
                  .parse(beforeLayout.toString()).getAsJsonObject();
          expectedUndo.getAsJsonObject("fishing").add("durabilityReserve",
                  afterProtectionChange.getAsJsonObject("fishing").get("durabilityReserve"));
          if(!expectedUndo.equals(new PresetSchema().capture("all",false)))
            throw new AssertionError("Layout undo did not restore layout while preserving new protection setting");
          net.minecraftforge.common.config.ConfigManager.sync("ceqol",net.minecraftforge.common.config.Config.Type.INSTANCE);
          if(!expectedUndo.equals(new PresetSchema().capture("all",false)))
            throw new AssertionError("Forge sync changed restored settings");
          GuiDrive.click(mc.currentScreen,9);
          if(!(mc.currentScreen instanceof GuiYesNo))throw new AssertionError("Layout redo not confirmed");
          stage=5;
        }else if(stage==5){
          verifyUndoPrompt(screen);
          GuiDrive.capture("hud-layout-redo-confirm");
          GuiDrive.click(screen,0);
          if(!afterProtectionChange.equals(new PresetSchema().capture("all",false)))
            throw new AssertionError("Layout redo did not restore edited positions");
          GuiDrive.assertManualPresetColors();
          java.nio.file.Files.write(new File(mc.gameDir,"hud-expected.json").toPath(),
                  afterProtectionChange.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
          System.out.println("SMOKE_HUD_UNDO_PASS confirmed=true cancelPreserved=true legacyRestored=true newerProtectionPreserved=true redo=true");
          if (Boolean.getBoolean("smoke.expectPresetHistory")) {
            java.nio.file.Files.write(new File(mc.gameDir, "history-expected.txt").toPath(),
                    GuiDrive.historySnapshot(), java.nio.charset.StandardCharsets.UTF_8);
          }
          System.out.println("SMOKE_COMPLETE HUD undo and existing client integration");active=false;mc.shutdown();
        }
      }catch(Throwable failure){failure.printStackTrace();System.out.println("SMOKE_FAILED HUD stage="+stage);active=false;mc.shutdown();}
    }
    static void verifyUndoPrompt(GuiScreen screen) {
      String prefix="ceqol.presets.undo_layout";
      String title=net.minecraftforge.fml.relauncher.ReflectionHelper.getPrivateValue(GuiYesNo.class,
              (GuiYesNo)screen,"messageLine1","field_146351_f");
      String detail=net.minecraftforge.fml.relauncher.ReflectionHelper.getPrivateValue(GuiYesNo.class,
              (GuiYesNo)screen,"messageLine2","field_146354_r");
      if(!I18n.format(prefix).equals(title) || title.equals(prefix))throw new AssertionError("Missing localized HUD undo title");
      for(String panel:new String[]{"compact","analysis","fishing"}){
        String label=I18n.format(prefix+"_"+panel,"_").split("_",2)[0];
        if(!detail.contains(label))throw new AssertionError("HUD undo prompt omitted "+panel);
      }
      if(!detail.contains(I18n.format(prefix+"_legacy")))throw new AssertionError("HUD undo prompt omitted legacy migration");
    }
    static void checkCaches(Minecraft mc)throws Exception {
      TemperatureHudRenderer renderer=new TemperatureHudRenderer(mc);HudSettings settings=HudSettings.current();TemperatureBreakdown b=new TemperatureBreakdown(11,1,-1,2,0,13);
      Object compact=renderer.measureCompact(TemperatureSnapshot.withTarget(11,13),settings),analysis=renderer.measureAnalysis(b,settings);
      for(int i=0;i<120;i++){if(compact!=renderer.measureCompact(TemperatureSnapshot.withTarget(11,13),settings) || analysis!=renderer.measureAnalysis(new TemperatureBreakdown(11,1,-1,2,0,13),settings))throw new AssertionError("Repeated measurements not cached");}
      if(compact==renderer.measureCompact(TemperatureSnapshot.withTarget(12,13),settings))throw new AssertionError("Changed temperature stale");
      Object fish=FishingStatusHud.measure("waiting_bite",512);for(int i=0;i<120;i++)if(fish!=FishingStatusHud.measure("waiting_bite",512))throw new AssertionError("Fishing text not cached");
      if(fish==FishingStatusHud.measure("recasting",512) || fish==FishingStatusHud.measure("waiting_bite",400))throw new AssertionError("Fishing state/width stale");
      Object context=HudRenderContext.current(mc);boolean unicode=mc.fontRenderer.getUnicodeFlag(),bidi=mc.fontRenderer.getBidiFlag();mc.fontRenderer.setUnicodeFlag(!unicode);if(context==HudRenderContext.current(mc))throw new AssertionError("Unicode stale");mc.fontRenderer.setUnicodeFlag(unicode);
      context=HudRenderContext.current(mc);mc.fontRenderer.setBidiFlag(!bidi);if(context==HudRenderContext.current(mc))throw new AssertionError("Bidi stale");mc.fontRenderer.setBidiFlag(bidi);
      net.minecraft.client.resources.Language language=mc.getLanguageManager().getCurrentLanguage();context=HudRenderContext.current(mc);for(net.minecraft.client.resources.Language candidate:mc.getLanguageManager().getLanguages())if(candidate.getLanguageCode().equals(language.getLanguageCode().equals("en_us")?"zh_cn":"en_us")){mc.getLanguageManager().setCurrentLanguage(candidate);break;}if(context==HudRenderContext.current(mc))throw new AssertionError("Language stale");mc.getLanguageManager().setCurrentLanguage(language);
      context=HudRenderContext.current(mc);Object previous=renderer.measureCompact(TemperatureSnapshot.withTarget(11,13),settings);mc.refreshResources();if(context==HudRenderContext.current(mc) || previous==renderer.measureCompact(TemperatureSnapshot.withTarget(11,13),settings))throw new AssertionError("Resource reload stale");
      System.out.println("SMOKE_HUD_CACHE_PASS equalSamples120=true fishing120=true stateWidth=true unicode=true bidi=true language=true realReload=true");
    }
  }
  public static final class HudRestartScreen extends GuiScreen {
    private int frames;public void drawScreen(int x,int y,float partial){try{
      com.google.gson.JsonObject expected=new com.google.gson.JsonParser().parse(new String(java.nio.file.Files.readAllBytes(new File(mc.gameDir,"hud-expected.json").toPath()),java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
      if(!expected.equals(new PresetSchema().capture("all",false)))throw new AssertionError("HUD layout did not survive restart");
      GuiDrive.assertManualPresetColors();
      if (frames == 0 && Boolean.getBoolean("smoke.expectKeyProfiles")) KeyProfileSmoke.checkRestart(mc);
      if (frames == 0 && Boolean.getBoolean("smoke.expectFeatureSwitches")) {
        for (Feature feature : Feature.values()) {
          if (feature.enabled() != (!feature.restart && feature.defaultEnabled)) {
            throw new AssertionError("Feature setting lost on restart: " + feature.key);
          }
        }
        if (I18n.hasKey("item.elementalend.earth_eye.tooltip") || !I18n.hasKey("ceqol.features.title")) {
          throw new AssertionError("Disabling supplements did not preserve CE QoL's own language");
        }
        System.out.println("SMOKE_FEATURE_RESTART_PASS saved=true supplementalTranslationsAbsent=true");
      }
      if (frames == 0 && Boolean.getBoolean("smoke.expectPresetHistory")) {
        if (!GuiDrive.historySnapshot().equals(java.nio.file.Files.readAllLines(
                new File(mc.gameDir, "history-expected.txt").toPath(), java.nio.charset.StandardCharsets.UTF_8))) {
          throw new AssertionError("Preset history changed during restart");
        }
        System.out.println("SMOKE_PRESET_HISTORY_RESTART_PASS orderedEntriesAndFieldChanges=true");
      }
      drawDefaultBackground();drawCenteredString(fontRenderer,"HUD layouts persisted after restart: PASS",width/2,height/2,0x77FF99);
      if(++frames==12){GuiDrive.capture("hud-restart-persistence");System.out.println("SMOKE_HUD_RESTART_PASS exactAllSettings=true");System.out.println("SMOKE_COMPLETE HUD restart persistence");mc.shutdown();}
    }catch(Throwable failure){failure.printStackTrace();System.out.println("SMOKE_FAILED HUD restart");mc.shutdown();}}
  }
  public static final class RestartScreen extends GuiScreen {
    int frames;
    public void drawScreen(int x,int y,float ticks) {
      try {
        if(Math.abs(GuiDrive.tempScale()-1.6)>0.0001 || !GuiDrive.thirstTooltip() || GuiDrive.fishingReserve()!=37)throw new AssertionError("Restart lost applied or undone values");
        Class<?> temp=Class.forName("dev.rlcraftceaddons.sdtemperaturehud.config.HudConfig");Object layout=temp.getField("layout").get(null);
        if(layout.getClass().getField("version").getInt(layout)!=1 || Math.abs(layout.getClass().getField("compactX").getDouble(layout)-0.15)>0.0001)throw new AssertionError("Restart lost layout position");
        drawDefaultBackground();drawCenteredString(fontRenderer,"Preset persistence after restart: PASS",width/2,height/2,0x77ff99);
        if(++frames==12){GuiDrive.capture("presets-restart-state");System.out.println("SMOKE_PRESET_RESTART_PASS scale=1.6 compactX=0.15 layoutVersion=1 hydration=true reserve=37");System.out.println("SMOKE_COMPLETE ceqol 1.3.0 restart persistence");mc.shutdown();}
      }catch(Throwable e){e.printStackTrace();System.out.println("SMOKE_FAILED restart");mc.shutdown();}
    }
  }
  public static final class FishingPresentation extends GuiScreen {
    public void drawScreen(int mx,int my,float ticks) {
      drawDefaultBackground();drawCenteredString(fontRenderer,"Fishing status presentation (no world)",width/2,15,0xffffff);
      try {
        Class<?> options=Class.forName("com.northwestwind.forgeautofish.AutoFishSettings");
        java.lang.reflect.Field x=options.getField("hudX"),bottom=options.getField("hudBottom");int oldX=x.getInt(null),oldBottom=bottom.getInt(null);
        try {int y=45;for(String state:new String[]{"manual_cast","waiting_bite","recasting","waiting_hook","no_rod","manual_reset","low_durability"}) {
          x.setInt(null,20);bottom.setInt(null,height-y);
          Class.forName("dev.rlcraftceaddons.ceqol.client.FishingStatusHud").getMethod("draw",String.class,int.class,int.class).invoke(null,state,width,height);y+=30;
        }}finally{x.setInt(null,oldX);bottom.setInt(null,oldBottom);}
      }catch(Exception failure){throw new RuntimeException(failure);}
    }
  }
}
