package dev.rlcraftceaddons.ceqol.client.tools;

import java.io.*;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.*;

/** Client-only identities. Never attach markers to the live stack or send them to the server. */
final class LockBook {
    private volatile Map<String,Map<Key,NBTTagCompound>> entries = new HashMap<>();
    // Only detached snapshots are stored as keys. Never cache mutable stack tags.
    private static final class Key {
        final int meta;
        final NBTTagCompound tag;
        Key(int meta,NBTTagCompound tag) { this.meta=meta; this.tag=tag; }
        @Override public int hashCode() { return 31*meta+Objects.hashCode(tag); }
        @Override public boolean equals(Object other) {
            return other instanceof Key && meta==((Key)other).meta && Objects.equals(tag,((Key)other).tag);
        }
    }

    private static Key key(NBTTagCompound e) {
        return new Key(e.getInteger("meta"),(NBTTagCompound)e.getTag("tag"));
    }

    private final Path file;

    static Path path(Path dir,String kind,String name) {
        return dir.resolve(UUID.nameUUIDFromBytes((kind+"\n"+name).getBytes(StandardCharsets.UTF_8))+".dat");
    }

    private final Path backup;
    private boolean recovered;

    LockBook(Path path) throws IOException {
        file=path;
        backup=file.resolveSibling(file.getFileName()+".bak");
        try {
            if (Files.notExists(file) && Files.notExists(backup)) return;
            entries=load(file);
        } catch (IOException invalid) {
            if (Files.notExists(backup)) throw invalid;
            entries=load(backup);
            recovered=true; // Never replace a damaged original with a partial recovery.
        }
    }

    boolean readOnly() { return recovered; }

    private static Map<String,Map<Key,NBTTagCompound>> load(Path path) throws IOException {
        Map<String,Map<Key,NBTTagCompound>> result=new HashMap<>();
        if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)) throw new IOException("Missing lock data");
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(Files.newInputStream(path)))) {
            NBTTagCompound root=CompressedStreamTools.read(in,new NBTSizeTracker(32L*1024*1024));
            if(in.read()!=-1 || !root.hasKey("version",3) || root.getInteger("version")!=1 || !root.hasKey("locks",9))
                throw new IOException("Invalid item lock file");
            NBTTagList records=(NBTTagList)root.getTag("locks");
            if(records.getTagType()!=10 && !(records.tagCount()==0 && records.getTagType()==0))
                throw new IOException("Invalid lock list type");
            for(int i=0;i<records.tagCount();i++) {
                NBTTagCompound entry=records.getCompoundTagAt(i);
                String id=entry.getString("id");
                if(id.trim().isEmpty() || !entry.hasKey("meta",3) || entry.hasKey("tag") && !entry.hasKey("tag",10))
                    throw new IOException("Invalid lock entry");
                result.computeIfAbsent(id,k->new LinkedHashMap<>()).put(key(entry),entry);
            }
        } catch(RuntimeException invalid) { throw new IOException("Invalid item lock data",invalid); }
        return result;
    }

    boolean empty() { return entries.isEmpty(); }

    static int damage(ItemStack stack) {
        return stack.getItem().isDamageable() && !stack.getHasSubtypes() ? 0 : stack.getItemDamage();
    }

    boolean contains(ItemStack stack) {
        if(empty()) return false;
        String id=ItemIdentity.id(stack);
        return id!=null && match(id,damage(stack),stack.getTagCompound())!=null;
    }

    NBTTagCompound match(String id,int meta,NBTTagCompound tag) {
        Map<Key,NBTTagCompound> group=entries.get(id);
        return group==null ? null : group.get(new Key(meta,tag));
    }

    List<NBTTagCompound> snapshot() {
        List<NBTTagCompound> result=new ArrayList<>();
        for(Map<Key,NBTTagCompound> group:entries.values())
            for(NBTTagCompound entry:group.values()) result.add(entry.copy());
        result.sort(Comparator.comparing(e->e.getString("id")));
        return result;
    }

    private static NBTTagCompound record(String id,int meta,NBTTagCompound tag) {
        NBTTagCompound entry=new NBTTagCompound();
        entry.setString("id",id);
        entry.setInteger("meta",meta);
        if(tag!=null) entry.setTag("tag",tag.copy());
        return entry;
    }

    synchronized boolean toggle(String id,int meta,NBTTagCompound tag) throws IOException {
        boolean add=match(id,meta,tag)==null;
        change(Collections.singletonList(record(id,meta,tag)),add);
        return add;
    }

    synchronized void protect(ItemStack stack) throws IOException {
        change(Collections.singletonList(record(stack.getItem().getRegistryName().toString(),
                damage(stack),stack.getTagCompound())),true);
    }

    synchronized void remove(Collection<NBTTagCompound> selected) throws IOException {
        change(selected,false);
    }

    // Merge with the latest disk snapshot. Batch removal never toggles an absent record back on.
    private void change(Collection<NBTTagCompound> selection,boolean add) throws IOException {
        if(recovered) throw new IOException("Read-only recovery");
        Files.createDirectories(file.getParent());
        Path mutex=file.resolveSibling(file.getFileName()+".lck");
        synchronized(LockBook.class) {
            try(FileChannel channel=FileChannel.open(mutex,StandardOpenOption.CREATE,StandardOpenOption.WRITE);
                FileLock held=channel.tryLock()) {
                if(held==null) throw new IOException("Lock list busy");
                LockBook current=new LockBook(file);
                if(current.recovered) throw new IOException("Original lock list unavailable");
                boolean dirty=false;
                for(NBTTagCompound entry:selection) {
                    String id=entry.getString("id");
                    Map<Key,NBTTagCompound> group=current.entries.computeIfAbsent(id,k->new LinkedHashMap<>());
                    if(add) dirty |= group.putIfAbsent(key(entry),entry)==null;
                    else dirty |= group.remove(key(entry))!=null;
                    if(group.isEmpty()) current.entries.remove(id);
                }
                if(dirty) current.save();
                entries=current.entries;
            }
        }
    }

    private void save() throws IOException {
        NBTTagList list=new NBTTagList();
        for(Map<Key,NBTTagCompound> group:entries.values())
            for(NBTTagCompound entry:group.values()) list.appendTag(entry);
        NBTTagCompound root=new NBTTagCompound();
        root.setInteger("version",1);
        root.setTag("locks",list);
        Path tmp=Files.createTempFile(file.getParent(),"lock-", ".tmp");
        try {
            try(DataOutputStream out=new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(tmp)))) {
                CompressedStreamTools.write(root,out);
            }
            load(tmp); // Check the same size and format constraints before committing.
            Path previous=Files.createTempFile(file.getParent(),"backup-", ".tmp");
            try {
                Files.copy(Files.exists(file)?file:tmp,previous,StandardCopyOption.REPLACE_EXISTING);
                replace(previous,backup);
            } finally { Files.deleteIfExists(previous); }
            replace(tmp,file);
        } finally { Files.deleteIfExists(tmp); }
    }

    private static void replace(Path from,Path to) throws IOException {
        try { Files.move(from,to,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING); }
        catch (AtomicMoveNotSupportedException ex) { Files.move(from,to,StandardCopyOption.REPLACE_EXISTING); }
    }
}
