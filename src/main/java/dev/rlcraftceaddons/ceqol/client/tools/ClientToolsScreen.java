package dev.rlcraftceaddons.ceqol.client.tools;

import dev.rlcraftceaddons.ceqol.client.ConfigButton;
import dev.rlcraftceaddons.ceqol.client.SettingLabel;
import java.io.IOException;
import java.util.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.fml.common.Loader;
import org.lwjgl.input.Keyboard;

/** All tabs edit one draft. Import and Cancel never write to either client. */
public final class ClientToolsScreen extends GuiScreen {
    private static final String[] KEYS = {"containers", "anvil", "sounds", "mobs", "actions"};
    private static final ToolSettings.Action[] ACTIONS = ToolSettings.Action.values();
    private static final MobOptions.Rare[] RARES = MobOptions.Rare.values();
    private boolean roster, performance;
    private String glowDistance, glowCount;
    private static final MobOptions.Style[] STYLES = MobOptions.Style.values();
    private static final SoundPreset[] PRESETS = SoundPreset.values();
    private int group = -1;
    private final GuiScreen parent;
    private final ToolSwitch focus;
    private int searchButton=-1;
    private ToolSettings draft = ToolSettings.live.copy();
    private final List<GuiTextField> fields = new ArrayList<>();
    private final String[] history = ClientTools.recentSounds();
    private String[] recent = history;
    private String filter = "";
    private SoundSample sample;
    private int sampleTicks;

    static String[] matches(String[] history, String query) {
        String term = query.trim().toLowerCase(Locale.ROOT);
        if (term.isEmpty()) return history;
        return Arrays.stream(history).filter(id -> id.contains(term)).toArray(String[]::new);
    }

    private void stopSample() {
        if (sample != null) mc.getSoundHandler().stopSound(sample);
        sample = null;
        sampleTicks = 0;
    }
    private int tab, index, x, top, span, row, footer;
    private boolean small, repeat, captured;
    private String message;
    private String pendingList, distance, opacity, color;

    public ClientToolsScreen(GuiScreen parent, int tab) {
        this(parent,tab,null);
    }

    public ClientToolsScreen(GuiScreen parent, int tab, ToolSwitch focus) {
        this.focus=focus;
        this.parent = parent;
        this.tab = tab == 8 ? 4 : tab == 7 ? 3 : Math.max(0, Math.min(tab, 2));
        if (tab >= 3 && tab <= 6) group = tab - 3;
    }

    private String basicTitle;
    ClientToolsScreen(GuiScreen parent,int tab,ToolSwitch focus,ToolSettings draft,String title) {
        this(parent,tab,focus);
        this.draft=draft;
        this.basicTitle=title;
    }

    public ClientToolsScreen highlightOption(int id) {
        searchButton=id;
        performance = tab == 3 && id == 62;
        return this;
    }

    private String tr(String key, Object... args) { return I18n.format("ceqol.tools." + key, args); }
    private int y(int i) { return top + 46 + row * (focus==ToolSwitch.AUTO_ROLL?0:i); }

    @Override public void initGui() {
        if (!captured) {
            repeat = Keyboard.areRepeatEventsEnabled();
            Keyboard.enableRepeatEvents(true);
            captured = true;
        }
        remember();
        small = width < 258 || height < 200;
        span = Math.min(348, width - 16);
        row = Math.min(26, (height - 94) / 5);
        int lines=focus==ToolSwitch.AUTO_ROLL?1:5;
        top = Math.max(0, (height - 94 - row * lines) / 2);
        x = (width - span) / 2;
        footer = top + 66 + row * lines;
        rebuild();
    }

    private ConfigButton button(int id, int left, int y, int width, String label) {
        return addButton(new ConfigButton(id, left, y, width, 18, label));
    }

    private String option(int width, String key, String source) {
        // ConfigButton reserves 18 pixels for the toggle and 8 for padding.
        return SettingLabel.inline(fontRenderer, width - 26, tr(key), source);
    }

    private void field(String text, int left, int y, int width, int limit) {
        GuiTextField f = new GuiTextField(fields.size(), fontRenderer, left + 1, y + 1, width - 2, 16);
        f.setMaxStringLength(Math.max(limit, text.length()));
        f.setText(text);
        f.setCursorPositionZero();
        fields.add(f);
    }

    private void remember() {
        if (fields.isEmpty()) return;
        if (performance) {
            glowDistance = fields.get(0).getText();
            glowCount = fields.get(1).getText();
            return;
        }
        pendingList = fields.get(0).getText();
        if (tab == 0) {
            distance = fields.get(1).getText();
            opacity = fields.get(2).getText();
            color = fields.get(3).getText();
        }
    }

    private void rebuild() {
        buttonList.clear();
        fields.clear();
        if (small) {
            button(1, Math.max(0, width / 2 - 44), Math.max(0, height - 22), 88, I18n.format("gui.cancel"));
            return;
        }
        if (group >= 0) { buildPresets(); return; }
        if (performance) { buildPerformance(); return; }
        if (roster) { buildRoster(); return; }
        int third = (span - 8) / 3, half = (span - 4) / 2;
        int tabWidth = (span+4)/KEYS.length-4;
        if (focus==null) for (int i = 0; i < KEYS.length; ++i) button(10+i,x+i*(tabWidth+4),top+21,tabWidth,tr(KEYS[i])).selected(tab == i);
        if(basicTitle!=null) button(90,x+span-86,top+20,86,I18n.format("ceqol.nav.basic"));
        if (tab < 3) button(2, x, footer, third, tr("import"));
        if (tab == 3) button(62, x, footer, third, tr("mobs.performance"));
        int saveWidth=tab==4?half:third;
        button(0, x+span-2*saveWidth-4, footer, saveWidth, I18n.format("ceqol.config.save")).primary();
        button(1, x+span-saveWidth, footer, saveWidth, I18n.format("gui.cancel"));
        if (tab == 4) {
            for (ToolSettings.Action a : ACTIONS) {
                if (focus!=null && a!=ToolSettings.Action.AUTO) continue;
                int i = a.ordinal();
                String source = a == ToolSettings.Action.POINT ? ToolSwitch.QUICK_POINT.source()
                        : a == ToolSettings.Action.AUTO ? ToolSwitch.AUTO_ROLL.source() : "";
                button(70+i,x,y(i),half,option(half, a.name(), source));
                if (QuickActions.key(a)!=null)
                    button(80+i,x+half+4,y(i),half,tr("bind",QuickActions.key(a).getKeyCode()==0
                            ? tr("unbound") : QuickActions.key(a).getDisplayName()));
            }
            field(pendingList==null ? Integer.toString(draft.attempts) : pendingList,x+span-32,y(2),32,2);
            labels();
            return;
        }
        if (tab == 3) {
            button(40, x, y(0), half, tr("mobs.rareToggle"));
            button(41, x+half+4, y(0), half, tr("mobs.list",draft.mobs.selected.size()+draft.mobs.extra.size()));
            button(42, x, y(1), half, option(half, "mobs.champion", ToolSwitch.CHAMPION.source()));
            button(43, x+half+4, y(1), 20, "-");
            button(44, x+span-20, y(1), 20, "+");
            button(45, x, y(2), half, option(half, "mobs.blightToggle", ToolSwitch.BLIGHT.source()));
            if (focus!=null) ConfigButton.highlight(buttonList,focus==ToolSwitch.RARE?40:focus==ToolSwitch.CHAMPION?42:45);
            button(46, x+half+4, y(2), half, tr("mobs.notify"));
            button(47, x, y(3), half, tr("mobs.labels"));
            button(60, x, y(4), half, tr("mobs.boxes"));
            button(61, x+half+4, y(4), half, tr("mobs.glow"));
            field(pendingList == null ? Integer.toString(draft.mobs.range) : pendingList,x+span-38,y(3),38,3);
            labels();
            return;
        }
        button(20, x+span-58, y(0), 58, "");
        if (tab == 0) {
            button(21, x+span-58, y(1), 58, "");
            field(pendingList == null ? String.join(", ", draft.blocks) : pendingList, x, y(4), span, 8192);
            field(distance == null ? Integer.toString(draft.range) : distance, x+half-40, y(2), 40, 3);
            field(opacity == null ? Integer.toString(draft.opacity) : opacity, x+span-40, y(2), 40, 3);
            field(color == null ? String.format(Locale.ROOT,"%06X",draft.color) : color, x+span-68, y(3), 68, 6);
        } else if (tab == 2) {
            button(22, x, y(1), third, "");
            button(23, x+third+4, y(1), third, "");
            button(27, x+2*(third+4), y(1), third, tr("more",draft.presets.size()));
            field(pendingList == null ? String.join(", ", draft.sounds) : pendingList, x, y(3), span, 8192);
            button(29,x+span-151,y(0),89,"");
            if (history.length > 0) {
                field(filter,x+span/2,y(2),span/2,128);
                button(24, x, y(4), 18, "<");
                button(25, x+22, y(4), span-94, "");
                button(26, x+span-68, y(4), 18, ">");
                button(34,x+span-46,y(4),46,tr("listen"));
            }
        }
        labels();
    }

    private void buildRoster() {
        int half = (span-4)/2;
        for (int i=0; i<RARES.length; i++)
            button(50+i,x+(i%2)*(half+4),y(i/2),half,
                    option(half, "mobs."+RARES[i].name(), ToolTips.rareSource(RARES[i])));
        field(pendingList == null ? String.join(", ",draft.mobs.extra) : pendingList,x,y(4),span,8192);
        button(48,x,footer,half,tr("mobs.back"));
        button(0,x+half+4,footer,half,I18n.format("ceqol.config.save")).primary();
        labels();
    }

    private void buildPresets() {
        int fourth = (span-12)/4, half = (span-4)/2;
        button(20, x+span-58, top, 58, "");
        for (int i=0; i<4; i++) {
            button(30+i,x+i*(fourth+4),top+21,fourth,tr("category."+i)).selected(group==i);
        }
        int i=0;
        for (SoundPreset p : PRESETS) {
            if (p.group != group) continue;
            button(100+p.ordinal(),x+(i%2)*(half+4),y(i/2),half,
                    option(half, "sound."+p.name(), ToolTips.singleSource(p.ids)));
            i++;
        }
        button(28, x, footer, half, tr("back"));
        button(0, x+half+4, footer, half, I18n.format("ceqol.config.save")).primary();
        labels();
    }

    private void buildPerformance() {
        int third = (span - 8) / 3, half = (span - 4) / 2;
        for (int i = 0; i < STYLES.length; i++)
            button(64+i,x+i*(third+4),y(0),third,tr("mobs.style"+i));
        button(60,x,y(1),half,tr("mobs.boxes"));
        button(61,x+half+4,y(1),half,tr("mobs.glow"));
        button(47,x,y(2),half,tr("mobs.labels"));
        button(67,x+half+4,y(2),half,tr("mobs.avoidOverlap"));
        field(glowDistance == null ? Integer.toString(draft.mobs.glowRange) : glowDistance,x+span-44,y(3),44,3);
        field(glowCount == null ? Integer.toString(draft.mobs.glowLimit) : glowCount,x+span-44,y(4),44,3);
        button(68,x,footer,third,tr("mobs.byType"));
        button(63,x+third+4,footer,third,I18n.format("gui.back"));
        button(0,x+span-third,footer,third,I18n.format("ceqol.config.save")).primary();
        labels();
    }

    private void labels() {
        if(group<0 && !roster && !performance) ConfigButton.highlight(buttonList,searchButton);
        for (GuiButton b : buttonList) {
            if (b.id >= 64 && b.id <= 66) {
                MobOptions.Style style = STYLES[b.id-64];
                ((ConfigButton)b).selected(style.matches(draft.mobs)
                        && fields.get(0).getText().equals(Integer.toString(style.range))
                        && fields.get(1).getText().equals(Integer.toString(style.limit)));
            } else if (b.id == 67) {
                ((ConfigButton)b).toggle(draft.mobs.avoidOverlap);
            } else if (b.id >= 70 && b.id < 75) {
                ((ConfigButton)b).toggle(draft.actions.contains(ACTIONS[b.id-70]));
            } else if (b.id == 60 || b.id == 61) {
                ((ConfigButton)b).toggle(b.id == 60 ? draft.mobs.boxes : draft.mobs.glow);
            } else if (b.id >= 50 && b.id < 50+RARES.length) {
                ((ConfigButton)b).toggle(draft.mobs.selected.contains(RARES[b.id-50]));
            } else if (b.id >= 40 && b.id <= 47) {
                MobOptions m = draft.mobs;
                if (b.id == 43) b.enabled = m.stars > 1;
                else if (b.id == 44) b.enabled = m.stars < MobOptions.MAX_STARS;
                else if (b.id != 41) ((ConfigButton)b).toggle(b.id == 40 ? m.rare : b.id == 42 ? m.champion
                        : b.id == 45 ? m.blight : b.id == 46 ? m.notify : m.labels);
            } else if (b.id >= 100) {
                ((ConfigButton)b).toggle(draft.presets.contains(PRESETS[b.id-100]));
            } else if (b.id == 29) {
                b.displayString = tr("level",draft.soundVolume);
            } else if (b.id == 24 || b.id == 26 || b.id == 34) {
                b.enabled = recent.length >= (b.id == 34 ? 1 : 2);
            } else if (b.id == 25) {
                b.enabled = recent.length > 0;
                if (!b.enabled) { b.displayString = tr("noMatch"); continue; }
                boolean remove = Arrays.asList(fields.get(0).getText().toLowerCase(Locale.ROOT)
                        .split("[,，\\s]+")).contains(recent[index]);
                b.displayString = (index+1)+"/"+recent.length+(remove ? " - " : " + ") + recent[index];
            } else if (b.id >= 20 && b.id <= 23) {
                boolean on = b.id == 21 ? draft.skipOpened : b.id == 22 ? draft.muteAnvil
                        : b.id == 23 ? draft.muteAegis : tab == 0 ? draft.containers : tab == 1 ? draft.anvil : draft.mute;
                b.displayString = b.id == 23 ? option(b.width, "aegis", ToolTips.name("lycanitesmobs"))
                        : b.id == 22 ? tr("anvilSound")
                        : I18n.format(on ? "options.on" : "options.off");
                ((ConfigButton)b).toggle(on);
            }
        }
    }

    private void resetFields() {
        glowDistance = glowCount = pendingList = distance = opacity = color = null;
        rebuild();
    }

    private boolean accept() {
        if (group >= 0) return true; // Already validated the custom list before opening the catalog.
        remember();
        try {
            if (tab == 0) {
                int range = Integer.parseInt(distance), alpha = Integer.parseInt(opacity);
                if (range < 1 || range > 256 || alpha < 0 || alpha > 100 || !color.matches("[0-9a-fA-F]{6}"))
                    throw new NumberFormatException();
                draft.range = range;
                draft.opacity = alpha;
                draft.color = Integer.parseInt(color, 16);
            }
            if (tab == 3) {
                if (performance) {
                    int range = Integer.parseInt(glowDistance), count = Integer.parseInt(glowCount);
                    if (range < 1 || range > 256 || count < 0 || count > 256) throw new NumberFormatException();
                    draft.mobs.glowRange = range;
                    draft.mobs.glowLimit = count;
                } else if (roster) ToolSettings.parseIds(draft.mobs.extra,true,pendingList);
                else {
                    int range = Integer.parseInt(pendingList);
                    if (range < 1 || range > 256) throw new NumberFormatException();
                    draft.mobs.range = range;
                }
            } else if (tab == 4) {
                int limit = Integer.parseInt(pendingList);
                if (limit < 1 || limit > 64) throw new NumberFormatException();
                draft.attempts = limit;
            } else if (tab != 1) draft.setList(tab == 0, pendingList);
            if (tab == 0 && draft.containers && draft.blocks.isEmpty()) throw new IllegalArgumentException();
            return true;
        } catch (NumberFormatException bad) {
            message = tr(performance ? "mobs.badGlow" : tab == 4 ? "badLimit" : tab == 3 ? "mobs.badRange" : "numbers");
        } catch (IllegalArgumentException bad) {
            message = tr(tab == 3 ? "mobs.badId" : tab == 0 ? "badBlock" : "badSound");
        }
        return false;
    }

    @Override protected void actionPerformed(GuiButton b) {
        message = null;
        if(b.id==90) {
            if(accept()) mc.displayGuiScreen(new ToolBasics(parent,focus,tab==3?7:tab,basicTitle,draft));
            return;
        }
        if (b.id >= 100) {
            SoundPreset p = PRESETS[b.id-100];
            if (!draft.presets.add(p)) draft.presets.remove(p);
            labels();
            return;
        }
        if (b.id >= 30 && b.id < 34) {
            group = b.id-30;
            rebuild();
            return;
        }
        if (b.id >= 50 && b.id < 50+RARES.length) {
            MobOptions.Rare entry = RARES[b.id-50];
            if (!draft.mobs.selected.add(entry)) draft.mobs.selected.remove(entry);
            labels();
            return;
        }
        if (b.id >= 70 && b.id < 75) {
            ToolSettings.Action a=ACTIONS[b.id-70];
            if (!draft.actions.add(a)) draft.actions.remove(a);
            labels();
            return;
        }
        if (b.id >= 80 && b.id < 85) {
            remember();
            mc.displayGuiScreen(new dev.rlcraftceaddons.ceqol.client.ShortcutScreen(this,
                    QuickActions.key(ACTIONS[b.id-80])));
            return;
        }
        if (b.id >= 10 && b.id <= 14) {
            if (accept()) { searchButton=-1; tab = b.id - 10; resetFields(); }
            return;
        }
        switch (b.id) {
            case 40: draft.mobs.rare = !draft.mobs.rare; break;
            case 41: case 48:
                if (accept()) { roster = !roster; resetFields(); }
                return;
            case 42: draft.mobs.champion = !draft.mobs.champion; break;
            case 43: case 44: draft.mobs.stars += b.id == 43 ? -1 : 1; break;
            case 45: draft.mobs.blight = !draft.mobs.blight; break;
            case 46: draft.mobs.notify = !draft.mobs.notify; break;
            case 47: draft.mobs.labels = !draft.mobs.labels; break;
            case 60: draft.mobs.boxes = !draft.mobs.boxes; break;
            case 68:
                if (accept()) mc.displayGuiScreen(new MobDisplayScreen(this,draft.mobs));
                return;
            case 62: case 63:
                if (accept()) { performance = b.id == 62; resetFields(); }
                return;
            case 64: case 65: case 66:
                STYLES[b.id-64].apply(draft.mobs);
                resetFields();
                return;
            case 67: draft.mobs.avoidOverlap = !draft.mobs.avoidOverlap; break;
            case 61: draft.mobs.glow = !draft.mobs.glow; break;
            case 1: mc.displayGuiScreen(parent); return;
            case 0:
                if (!accept()) return;
                try {
                    draft.saveFromMenu(focus==null?new ToolSwitch[]{ToolSwitch.CONTAINER_GLOW,ToolSwitch.ANVIL_LEVEL,
                            ToolSwitch.MUTE_SOUNDS,ToolSwitch.RARE,ToolSwitch.AUTO_ROLL}[tab]:focus);
                } catch (IOException | RuntimeException ex) {
                    message = I18n.format("ceqol.config.save_failed");
                    return;
                }
                mc.displayGuiScreen(parent);
                return;
            case 2:
                try {
                    draft = draft.imported(tab);
                    resetFields();
                    message = tr("imported");
                } catch (IOException | RuntimeException ex) { message = tr("missing"); }
                return;
            case 20:
                if (tab == 0) draft.containers = !draft.containers;
                else if (tab == 1) draft.anvil = !draft.anvil;
                else draft.mute = !draft.mute;
                break;
            case 21: draft.skipOpened = !draft.skipOpened; break;
            case 22: draft.muteAnvil = !draft.muteAnvil; break;
            case 23: draft.muteAegis = !draft.muteAegis; break;
            case 29:
                draft.soundVolume = draft.soundVolume >= 100 ? 0 : (draft.soundVolume/10+1)*10;
                break;
            case 34:
                stopSample();
                sample = new SoundSample(recent[index]);
                mc.getSoundHandler().playSound(sample);
                sampleTicks = 50;
                return;
            case 27:
                if (accept()) { group = 0; rebuild(); }
                return;
            case 28:
                group = -1;
                rebuild();
                return;
            case 24: case 26: index = Math.floorMod(index + (b.id == 24 ? -1 : 1), recent.length); break;
            case 25:
                if (!accept()) return;
                if (!draft.sounds.remove(recent[index])) draft.sounds.add(recent[index]);
                resetFields();
                return;
            default: return;
        }
        labels();
    }

    private void line(String value, int left, int y, int width, int color) {
        drawString(fontRenderer, ConfigButton.fit(fontRenderer,value,width),left,y+5,color);
    }

    private String status() {
        if (message != null) return message;
        if (performance) return tr("mobs.glowHint",draft.mobs.range);
        if (roster) return tr("mobs.extra");
        if (tab == 3) {
            if (draft.mobs.rare && draft.mobs.selected.isEmpty() && draft.mobs.extra.isEmpty()) return tr("mobs.empty");
            if (draft.mobs.champion && !MobTraits.champions()) return tr("mobs.missing","Champions");
            if (draft.mobs.blight && !MobTraits.blights()) return tr("mobs.missing","Scaling Health");
            if (draft.mobs.active() && draft.mobs.boxes) return tr("mobs.byTypeHint");
        }
        if (group >= 0) return draft.mute ? tr("chosen",draft.presets.size()) : tr("paused");
        if (tab == 0 && ClientTools.BLUE.active()) return tr("owner", "BluesClient");
        if (tab == 1 && ClientTools.DEBRIS.active()) return tr("owner", "DebrisClient");
        return "";
    }

    @Override public void drawScreen(int mx, int my, float ticks) {
        drawDefaultBackground();
        if (small) {
            drawCenteredString(fontRenderer,I18n.format("ceqol.config.window_small"),width/2,height/2,0xffffff);
            super.drawScreen(mx,my,ticks);
            return;
        }
        if (group >= 0) {
            line(tr("master"),x,top,span-62,0xffffff);
            String status = status();
            line(status,x,footer-19,span,draft.mute ? 0xffdf90 : 0xffaa66);
            super.drawScreen(mx,my,ticks);
            drawTip(mx, my, status);
            return;
        }
        drawCenteredString(fontRenderer, tr(performance ? "mobs.performance" : roster ? "mobs.roster" : focus==null ? "title" : tab==4?"AUTO":KEYS[tab]), width/2,top+5,0xffffff);
        if (focus!=null && !roster && !performance) {
            String hint=tab==4 ? tr("roll.config") : tr(KEYS[tab]+".hint");
            int room=basicTitle==null?span:span-90;
            drawCenteredString(fontRenderer,ConfigButton.fit(fontRenderer,hint,room),x+room/2,top+25,0xcccccc);
        }
        if (tab < 3) line(tr(KEYS[tab]+".enable"),x,y(0),tab==2 ? span-155 : span-62,0xffffff);
        if (performance) {
            line(tr("mobs.styleHint"),x,top+21,span,0xcccccc);
            line(tr("mobs.glowRange"),x,y(3),span-50,0xdddddd);
            line(tr("mobs.glowLimit"),x,y(4),span-50,0xdddddd);
        } else if (roster) {
            line(tr(draft.mobs.rare ? "mobs.choose" : "mobs.disabled"),x,top+21,span,0xffdf90);
        } else if (tab == 4) {
            int half=(span-4)/2;
            if (focus==null) line(tr("offers"),x+half+5,y(1),half-1,0xdddddd);
            line(tr("limit"),x+half+5,y(2),half-36,0xdddddd);
        } else if (tab == 3) {
            int half = (span-4)/2;
            drawCenteredString(fontRenderer,tr("mobs.minimum",draft.mobs.stars),x+half+4+half/2,y(1)+5,0xffdf90);
            line(tr("mobs.range"),x+half+5,y(3),half-42,0xdddddd);
        } else if (tab == 0) {
            line(tr("opened"),x,y(1),span-62,0xffffff);
            line(tr("range"),x,y(2),span/2-45,0xdddddd);
            line(tr("opacity"),x+span/2+3,y(2),span/2-46,0xdddddd);
            line(tr("blocks"),x,y(3),span-96,0xdddddd);
            if (fields.get(3).getText().matches("[0-9a-fA-F]{6}"))
                drawRect(x+span-87,y(3)+3,x+span-75,y(3)+15,0xff000000|Integer.parseInt(fields.get(3).getText(),16));
        } else if (tab == 1) {
            drawCenteredString(fontRenderer,tr("example"),width/2,y(2)+5,0x80ff20);
        } else {
            line(tr("rules"),x,y(2),history.length==0 ? span : span/2-3,0xdddddd);
            if (history.length == 0) line(tr("recent"),x,y(4),span,0xaaaaaa);
        }
        for (GuiTextField f : fields) f.drawTextBox();
        if (tab==2 && fields.size()>1 && filter.isEmpty() && !fields.get(1).isFocused())
            line(tr("filter"),x+span/2+6,y(2),span/2-12,0xaaaaaa);
        String status = status();
        if (!status.isEmpty()) line(status,x,footer-19,span,message == null ? 0xffdf90 : 0xffff80);
        super.drawScreen(mx,my,ticks);
        drawTip(mx, my, status);
    }

    private void drawTip(int mx, int my, String status) {
        List<String> lines = hoveredTip(mx, my, status);
        if (!lines.isEmpty()) {
            net.minecraftforge.fml.client.config.GuiUtils.drawHoveringText(
                    lines, mx, my, width, height, Math.min(240, width - 24), fontRenderer);
        }
    }

    private List<String> hoveredTip(int mx, int my, String status) {
        if (mx < x || mx >= x+span) return Collections.emptyList();
        if (my >= footer-19 && my < footer && !status.isEmpty()) return Collections.singletonList(status);
        for (GuiButton b : buttonList) if (b.isMouseOver()) return buttonTip(b.id);
        if (group >= 0) return my >= top && my < top+18 ? buttonTip(20) : Collections.emptyList();
        if (roster || performance) return Collections.emptyList();
        if (tab < 3 && my >= y(0) && my < y(0)+18) return buttonTip(20);
        if (tab == 0 && my >= y(1) && my < y(1)+18) return buttonTip(21);
        if (tab == 0 && my >= y(3) && my < y(4)) return Collections.singletonList(tr("color"));
        if (tab == 1 && my >= y(2) && my < y(2)+18) return buttonTip(20);
        if (tab == 2 && my >= y(2) && my < y(3)) return Collections.singletonList(tr("syntax"));
        if (tab == 3 && my >= y(1) && my < y(1)+18) return buttonTip(42);
        if (tab == 4 && my >= y(1) && my < y(1)+18) return buttonTip(71);
        return Collections.emptyList();
    }

    private List<String> buttonTip(int id) {
        if (id == 2) return Collections.singletonList(tr("source",tab == 0 ? "BluesClient" : "DebrisClient"));
        if (id == 20 || id >= 10 && id < 15) {
            int page = id == 20 ? tab : id-10;
            String hint = tr(KEYS[page]+".hint");
            if (page == 1) hint = tr("explain") + "\n" + hint;
            if (page == 2 && Loader.isModLoaded("debrisclient")) hint += "\n" + tr("shared");
            return ToolTips.content(tr(KEYS[page]), hint, page == 1 ? "minecraft" : "ceqol");
        }
        if (id == 21) return ToolTips.content(tr("opened"), tr("tip.opened"), "ceqol");
        if (id == 22) return ToolTips.content(tr("anvilSound"), tr("tip.anvilSound"), "minecraft");
        if (id == 23) return ToolTips.content(tr("aegis"), tr("tip.aegis"), "lycanitesmobs");
        if (id == 29) return Collections.singletonList(tr("levelTip"));
        if (id == 34) return Collections.singletonList(tr("listenTip"));
        if (id == 25 && recent.length>0) return ToolTips.content(recent[index], tr("pick"), recent[index]);
        if (id == 27) return Collections.singletonList(tr("moreHint"));
        if (id >= 100) return ToolTips.sound(PRESETS[id-100]);
        if (id >= 50 && id < 50+RARES.length) return ToolTips.rare(RARES[id-50]);
        if (id >= 70 && id < 70+ACTIONS.length) return ToolTips.action(ACTIONS[id-70], false);
        if (id >= 80 && id < 80+ACTIONS.length) return ToolTips.action(ACTIONS[id-80], true);
        if (id >= 42 && id <= 44) return ToolTips.content(tr("mobs.champion"), tr("mobs.tip"+id), "champions");
        if (id == 45) return ToolTips.content(tr("mobs.blightToggle"), tr("mobs.tip45"), "scalinghealth");
        String title;
        switch (id) {
            case 40: title = tr("mobs.rareToggle"); break;
            case 41: title = tr("mobs.roster"); break;
            case 46: title = tr("mobs.notify"); break;
            case 47: title = tr("mobs.labels"); break;
            case 60: title = tr("mobs.boxes"); break;
            case 68: title = tr("mobs.byType"); break;
            case 62: title = tr("mobs.performance"); break;
            case 64: case 65: case 66: title = tr("mobs.style"+(id-64)); break;
            case 67: title = tr("mobs.avoidOverlap"); break;
            case 61: title = tr("mobs.glow"); break;
            default: return Collections.emptyList();
        }
        return ToolTips.content(title, tr("mobs.tip"+id), "ceqol");
    }

    @Override protected void mouseClicked(int mx,int my,int button) throws IOException {
        for (GuiTextField f : fields) f.mouseClicked(mx,my,button);
        super.mouseClicked(mx,my,button);
    }

    @Override protected void keyTyped(char c,int key) throws IOException {
        if (key == Keyboard.KEY_ESCAPE && performance && !small) {
            if (accept()) { performance = false; resetFields(); }
            return;
        }
        if (key == Keyboard.KEY_ESCAPE && roster && !small) {
            if (accept()) { roster = false; resetFields(); }
            return;
        }
        if (key == Keyboard.KEY_ESCAPE && group >= 0) {
            group = -1;
            message = null;
            rebuild();
            return;
        }
        if (key == Keyboard.KEY_ESCAPE) { mc.displayGuiScreen(parent); return; }
        for (GuiTextField f : fields) if (f.textboxKeyTyped(c,key)) {
            if (tab==2 && fields.size()>1 && f==fields.get(1)) {
                filter = f.getText();
                recent = matches(history,filter);
                index = 0;
            }
            message = null; labels(); return;
        }
        super.keyTyped(c,key);
    }

    @Override public void updateScreen() { if (sampleTicks>0 && --sampleTicks==0) stopSample(); for (GuiTextField f : fields) f.updateCursorCounter(); }
    @Override public void onGuiClosed() {
        stopSample();
        if (captured) Keyboard.enableRepeatEvents(repeat);
        captured = false;
        super.onGuiClosed();
    }
}
