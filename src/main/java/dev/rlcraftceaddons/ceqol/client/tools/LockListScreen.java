package dev.rlcraftceaddons.ceqol.client.tools;

import dev.rlcraftceaddons.ceqol.client.ConfigButton;
import java.io.IOException;
import java.util.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.*;
import net.minecraft.nbt.NBTTagCompound;
import org.lwjgl.input.Keyboard;
import static dev.rlcraftceaddons.ceqol.client.tools.ItemLocks.text;

public final class LockListScreen extends GuiScreen {
    private final GuiScreen parent;
    private final LockBook book;
    private final List<Row> all=new ArrayList<>(), results=new ArrayList<>();
    private final Set<Row> selected=new LinkedHashSet<>();
    private GuiTextField search;
    private String query="",error="";
    private int left,span,rows,page;
    private boolean confirm;

    private static final class Row {
        final NBTTagCompound entry;
        final ItemStack stack;
        final String name;
        Row(NBTTagCompound e) {
            entry=e;
            String id=e.getString("id");
            Item item=Item.getByNameOrId(id);
            stack=item==null?ItemStack.EMPTY:new ItemStack(item,1,e.getInteger("meta"));
            if(!stack.isEmpty() && e.hasKey("tag")) stack.setTagCompound(e.getCompoundTag("tag").copy());
            StringBuilder title=new StringBuilder(stack.isEmpty()?id:stack.getDisplayName());
            if(stack.hasTagCompound()) {
                String quality=ItemIdentity.quality(stack);
                if(!quality.isEmpty()) title.append(" · ").append(I18n.format(quality));
                net.minecraft.enchantment.EnchantmentHelper.getEnchantments(stack).forEach((enchant,level)->{
                    if(enchant!=null) title.append(" · ").append(enchant.getTranslatedName(level));
                });
            }
            name=title.toString();
        }
    }

    LockListScreen(GuiScreen parent,LockBook book) {
        this.parent=parent;
        this.book=book;
        reload();
    }

    private void reload() {
        all.clear();
        for(NBTTagCompound entry:book.snapshot()) all.add(new Row(entry));
        filter();
    }

    private void filter() {
        selected.clear(); results.clear(); confirm=false; page=0;
        String term=query.trim().toLowerCase(Locale.ROOT);
        for(Row r:all) if((r.name+" "+r.entry.getString("id")).toLowerCase(Locale.ROOT)
                .contains(term)) results.add(r);
    }

    @Override public void initGui() {
        span=Math.min(364,width-16); left=(width-span)/2;
        rows=Math.min(100,Math.max(1,(height-104)/20));
        search=new GuiTextField(0,fontRenderer,left+2,22,span-4,16);
        search.setText(query);
        rebuild();
    }

    private void rebuild() {
        buttonList.clear();
        for(int i=0;i<rows && page*rows+i<results.size();i++) {
            Row r=results.get(page*rows+i);
            addButton(new ConfigButton(i,left+21,43+i*20,span-21,18,
                    ConfigButton.fit(fontRenderer,r.name,span-46)).toggle(selected.contains(r)));
        }
        int y=height-57,half=(span-4)/2;
        addButton(new ConfigButton(101,left,y,34,18,"<")).enabled=page>0;
        addButton(new ConfigButton(102,left+span-34,y,34,18,">")).enabled=(page+1)*rows<results.size();
        addButton(new ConfigButton(103,left+39,y,span-78,18,text(selected.size()==results.size()?"none":"select",results.size()))).enabled=!results.isEmpty();
        addButton(new ConfigButton(104,left,height-23,half,18,text(confirm?"confirm":"unlock",selected.size()))).enabled=!selected.isEmpty() && !book.readOnly();
        addButton(new ConfigButton(105,left+half+4,height-23,half,18,I18n.format("gui.back")));
    }

    @Override protected void actionPerformed(GuiButton b) {
        if(b.id==105) { mc.displayGuiScreen(parent); return; }
        if(b.id==104 && !confirm) { confirm=true; rebuild(); return; }
        confirm=false;
        if(b.id==104) {
            if(book!=ItemLocks.current()) { error=text("unavailable"); return; }
            List<NBTTagCompound> entries=new ArrayList<>();
            for(Row row:selected) entries.add(row.entry);
            try { book.remove(entries); reload(); error=""; }
            catch(IOException | RuntimeException ex) { error=text("error"); }
        } else if(b.id==101) page--;
        else if(b.id==102) page++;
        else if(b.id==103) {
            if(selected.size()==results.size()) selected.clear(); else selected.addAll(results);
        } else {
            Row row=results.get(page*rows+b.id);
            if(!selected.remove(row)) selected.add(row);
        }
        rebuild();
    }

    @Override protected void mouseClicked(int x,int y,int button) throws IOException {
        search.mouseClicked(x,y,button);
        super.mouseClicked(x,y,button);
    }
    @Override public void updateScreen() { search.updateCursorCounter(); }
    @Override protected void keyTyped(char c,int key) {
        if(key==Keyboard.KEY_ESCAPE) { mc.displayGuiScreen(parent); return; }
        if(search.textboxKeyTyped(c,key) && !query.equals(search.getText())) {
            query=search.getText(); filter(); rebuild();
        }
    }
    @Override public void drawScreen(int x,int y,float ticks) {
        drawDefaultBackground();
        drawCenteredString(fontRenderer,text("listTitle",page+1,Math.max(1,(results.size()+rows-1)/rows)),width/2,6,0xffffff);
        search.drawTextBox();
        if(!search.isFocused() && query.isEmpty()) drawString(fontRenderer,text("search"),left+7,26,0xaaaaaa);
        super.drawScreen(x,y,ticks);
        Row hover=null;
        for(int i=0;i<rows && page*rows+i<results.size();i++) {
            Row r=results.get(page*rows+i);
            int top=43+i*20;
            itemRender.renderItemAndEffectIntoGUI(r.stack,left,top);
            if(x>=left && x<left+span && y>=top && y<top+18) hover=r;
        }
        String hint=!error.isEmpty()?error:book.readOnly()?text("recovered"):text(results.isEmpty()?"empty":"listHint");
        drawCenteredString(fontRenderer,ConfigButton.fit(fontRenderer,hint,span),width/2,height-35,0xeeeeee);
        if(hover!=null && !hover.stack.isEmpty()) renderToolTip(hover.stack,x,y);
    }
}
