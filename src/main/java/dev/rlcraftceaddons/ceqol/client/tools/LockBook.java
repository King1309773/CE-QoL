package dev.rlcraftceaddons.ceqol.client.tools;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.*;

/** Client-only identities. Never attach markers to the live stack or send them to the server. */
final class LockBook {
    private final Map<String,List<NBTTagCompound>> entries = new HashMap<>();
    private final Path file;

    static Path path(Path dir,String kind,String name) {
        return dir.resolve(UUID.nameUUIDFromBytes((kind+"\n"+name).getBytes(StandardCharsets.UTF_8))+".dat");
    }

    LockBook(Path path) throws IOException {
        file=path;
        if (Files.notExists(file)) return;
        NBTTagCompound root=CompressedStreamTools.read(file.toFile());
        if (root==null || root.getInteger("version")!=1 || !root.hasKey("locks",9))
            throw new IOException("Invalid item lock file");
        NBTTagList records=root.getTagList("locks",10);
        for(int i=0;i<records.tagCount();i++) {
            NBTTagCompound entry=records.getCompoundTagAt(i);
            entries.computeIfAbsent(entry.getString("id"),k->new ArrayList<>()).add(entry);
        }
    }

    boolean empty() { return entries.isEmpty(); }

    static int damage(ItemStack stack) {
        return stack.getItem().isDamageable() && !stack.getHasSubtypes() ? 0 : stack.getItemDamage();
    }

    boolean contains(ItemStack stack) {
        if(empty() || stack==null || stack.isEmpty() || stack.getItem().getRegistryName()==null) return false;
        return match(stack.getItem().getRegistryName().toString(),damage(stack),stack.getTagCompound())!=null;
    }

    NBTTagCompound match(String id,int meta,NBTTagCompound tag) {
        List<NBTTagCompound> group=entries.get(id);
        if(group!=null) for(NBTTagCompound entry:group)
            if(entry.getInteger("meta")==meta && Objects.equals(entry.getTag("tag"),tag)) return entry;
        return null;
    }

    boolean toggle(String id,int meta,NBTTagCompound tag) throws IOException {
        NBTTagCompound existing=match(id,meta,tag);
        NBTTagList list=new NBTTagList();
        for(List<NBTTagCompound> group:entries.values())
            for(NBTTagCompound entry:group) if(entry!=existing) list.appendTag(entry);
        NBTTagCompound added=new NBTTagCompound();
        if(existing==null) {
            added.setString("id",id);
            added.setInteger("meta",meta);
            if(tag!=null) added.setTag("tag",tag.copy());
            list.appendTag(added);
        }
        NBTTagCompound root=new NBTTagCompound();
        root.setInteger("version",1);
        root.setTag("locks",list);
        Files.createDirectories(file.getParent());
        Path tmp=Files.createTempFile(file.getParent(),"lock-", ".tmp");
        try {
            CompressedStreamTools.write(root,tmp.toFile());
            try { Files.move(tmp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException ex) { Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(tmp); }
        if(existing==null) entries.computeIfAbsent(id,k->new ArrayList<>()).add(added);
        else {
            List<NBTTagCompound> group=entries.get(id);
            group.remove(existing);
            if(group.isEmpty()) entries.remove(id);
        }
        return existing==null;
    }
}
