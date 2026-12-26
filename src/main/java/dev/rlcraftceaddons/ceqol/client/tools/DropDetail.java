package dev.rlcraftceaddons.ceqol.client.tools;

import java.io.*;
import java.security.*;
import java.util.*;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.*;
import static dev.rlcraftceaddons.ceqol.client.tools.DropOptions.Rule;

/** Immutable overrides. An empty fingerprint means the whole registry ID. */
final class DropDetail {
    enum Group { GENERAL, ORE, GEAR, ACCESSORY, BOOK, OTHER }
    final Group group;
    final int color, level;
    final String quality, exact;

    DropDetail(Group group,int color,int level,String quality,String exact) {
        if(color<0 || color>0xffffff || level<1 || level>32767
                || !quality.matches("[a-z0-9_./-]{0,256}") || !exact.matches("([0-9a-f]{64})?"))
            throw new IllegalArgumentException("Invalid drop filter");
        this.group=group; this.color=color; this.level=level; this.quality=quality; this.exact=exact;
    }

    static final DropDetail ITEM=new DropDetail(Group.GENERAL,0xffce46,1,"","");
    static final DropDetail BOOK=new DropDetail(Group.BOOK,0xffce46,1,"","");
    static final DropDetail QUALITY=new DropDetail(Group.GEAR,0xffce46,1,"","");
    static DropDetail initial(Rule rule) {
        return rule==Rule.ITEMS?ITEM:rule==Rule.BOOKS?BOOK:QUALITY;
    }

    boolean accepts(ItemStack stack) {
        if(!quality.isEmpty() && !quality.equalsIgnoreCase(ItemIdentity.quality(stack))) return false;
        if(exact.isEmpty()) return true;
        try { return exact.equals(fingerprint(stack)); }
        catch(RuntimeException invalid) { return false; }
    }

    String encode() { return group+"|"+Integer.toHexString(color)+"|"+level+"|"+quality+"|"+exact; }
    static DropDetail parse(Rule rule,String[] parts) {
        DropDetail d=new DropDetail(Group.valueOf(parts[2]),Integer.parseInt(parts[3],16),
                Integer.parseInt(parts[4]),parts[5],parts[6]);
        if(rule!=Rule.ITEMS && (!d.quality.isEmpty() || !d.exact.isEmpty()) || rule!=Rule.BOOKS && d.level!=1)
            throw new IllegalArgumentException("Wrong drop filter type");
        return d;
    }

    // Ignore count. Sort compound keys (including nested ones), retain list order and numeric types.
    static String fingerprint(ItemStack stack) {
        try {
            MessageDigest hash=MessageDigest.getInstance("SHA-256");
            DataOutputStream out=new DataOutputStream(new DigestOutputStream(new OutputStream() {
                @Override public void write(int b) {}
                @Override public void write(byte[] bytes,int off,int len) {}
            },hash));
            out.writeInt(stack.getItemDamage());
            if(stack.hasTagCompound()) write(stack.getTagCompound(),out);
            StringBuilder result=new StringBuilder(64);
            for(byte b:hash.digest()) result.append(Integer.toHexString(256+(b&255)),1,3);
            return result.toString();
        } catch(IOException | NoSuchAlgorithmException failure) {
            throw new IllegalArgumentException("Cannot identify stack",failure);
        }
    }

    private static void write(NBTBase tag,DataOutputStream out) throws IOException {
        out.writeByte(tag.getId());
        if(tag instanceof NBTTagCompound) {
            NBTTagCompound compound=(NBTTagCompound)tag;
            out.writeInt(compound.getKeySet().size());
            for(String key:new TreeSet<>(compound.getKeySet())) {
                out.writeUTF(key);
                write(compound.getTag(key),out);
            }
        } else if(tag instanceof NBTTagList) {
            NBTTagList list=(NBTTagList)tag;
            out.writeInt(list.tagCount());
            for(int i=0;i<list.tagCount();i++) write(list.get(i),out);
        } else {
            NBTTagCompound wrapper=new NBTTagCompound();
            wrapper.setTag("",tag);
            CompressedStreamTools.write(wrapper,out);
        }
    }
}
