package dev.rlcraftceaddons.ceqol.client.tools;

import java.nio.file.*;
import java.io.IOException;
import net.minecraft.nbt.*;
import org.junit.Test;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class LockBookTest {
    @Rule public final TemporaryFolder temp=new TemporaryFolder();
    @Test public void scopesDoNotShareRecords() throws Exception {
        Path dir=temp.getRoot().toPath();
        Path a=LockBook.path(dir,"player","server:example.com:25565");
        assertNotEquals(a,LockBook.path(dir,"player","world:example.com:25565"));
        assertNotEquals(a,LockBook.path(dir,"player","server:example.com:25566"));
        assertNotEquals(a,LockBook.path(dir,"other","server:example.com:25565"));
        assertFalse(a.toString().contains("example.com"));
        LockBook book=new LockBook(a);
        assertTrue(book.toggle("test:item",0,null));
        assertNotNull(new LockBook(a).match("test:item",0,null));
        assertFalse(book.toggle("test:item",0,null));
        assertTrue(new LockBook(a).empty());
    }

    @Test public void distinguishesNamesMetadataAndTagsAndCopiesTag() throws Exception {
        Path file=temp.getRoot().toPath().resolve("test.dat");
        LockBook book=new LockBook(file);
        NBTTagCompound tag=new NBTTagCompound();
        tag.setString("quality","good");
        book.toggle("test:item",3,tag);
        tag.setString("quality","bad");
        assertNull(book.match("test:item",3,tag));
        assertNull(book.match("test:item",3,null));
        tag.setString("quality","good");
        assertNotNull(new LockBook(file).match("test:item",3,tag));
        assertNull(book.match("test:item",0,tag));
        assertNull(book.match("other:item",3,tag));
    }

    @Test public void writeFailureDoesNotChangeSession() throws Exception {
        Path path=temp.getRoot().toPath().resolve("fault.dat");
        LockBook book=new LockBook(path);
        Files.createDirectory(path);
        try { book.toggle("test:item",0,null); fail(); } catch(IOException expected) {}
        assertTrue(book.empty());
    }

    @Test public void draftFlagsIndependent() {
        ToolSettings base=new ToolSettings(), draft=base.copy();
        assertFalse(base.locks.contains(ToolSettings.Lock.ENABLED));
        assertFalse(base.locks.contains(ToolSettings.Lock.QUICK));
        draft.lock(ToolSettings.Lock.TRASH,false);
        assertTrue(base.locks.contains(ToolSettings.Lock.TRASH));
        assertFalse(draft.locks.contains(ToolSettings.Lock.TRASH));
        assertTrue(draft.locks.contains(ToolSettings.Lock.MATERIAL));
    }

    @Test public void twoClientsMergeAndRespectIntendedState() throws Exception {
        Path path=temp.getRoot().toPath().resolve("shared.dat");
        LockBook a=new LockBook(path),b=new LockBook(path);
        assertTrue(a.toggle("test:a",0,null));
        assertTrue(b.toggle("test:b",0,null));
        assertTrue(a.toggle("test:b",0,null));
        LockBook check=new LockBook(path);
        assertNotNull(check.match("test:a",0,null));
        assertNotNull(check.match("test:b",0,null));
        assertFalse(a.toggle("test:a",0,null));
        assertFalse(b.toggle("test:a",0,null));
        assertNull(new LockBook(path).match("test:a",0,null));
        assertNotNull(new LockBook(path).match("test:b",0,null));
    }

    @Test public void invalidTypesAreNeverLoadedAsEmpty() throws Exception {
        Path path=temp.getRoot().toPath().resolve("bad.dat");
        for(NBTBase value:new NBTBase[]{new NBTTagString("wrong"),new NBTTagCompound()}) {
            NBTTagCompound root=new NBTTagCompound();
            root.setInteger("version",1);
            NBTTagList locks=new NBTTagList();
            locks.appendTag(value);
            root.setTag("locks",locks);
            CompressedStreamTools.write(root,path.toFile());
            try { new LockBook(path); fail(); } catch(IOException expected) {}
        }
    }

    @Test public void recoveryIsReadOnlyEvenForAnAlreadyOpenClient() throws Exception {
        Path path=temp.getRoot().toPath().resolve("recover.dat");
        LockBook open=new LockBook(path);
        open.toggle("test:a",0,null);
        open.toggle("test:b",0,null);
        byte[] broken={1,2,3};
        Files.write(path,broken);
        LockBook fallback=new LockBook(path);
        assertTrue(fallback.readOnly());
        assertNotNull(fallback.match("test:a",0,null));
        for(LockBook client:new LockBook[]{open,fallback}) {
            try { client.toggle("test:c",0,null); fail(); } catch(IOException expected) {}
            assertArrayEquals(broken,Files.readAllBytes(path));
            assertNull(client.match("test:c",0,null));
        }
        assertNotNull(open.match("test:b",0,null));
    }

    @Test public void collisionSafeLookupAndBatchRemoval() throws Exception {
        Path file=temp.getRoot().toPath().resolve("batch.dat");
        LockBook book=new LockBook(file);
        NBTTagCompound first=new NBTTagCompound(),second=new NBTTagCompound();
        first.setString("key","Aa"); second.setString("key","BB");
        assertEquals(first.hashCode(),second.hashCode());
        book.toggle("test:tool",0,first);
        book.toggle("test:tool",0,second);
        assertNotNull(book.match("test:tool",0,first));
        assertNotNull(book.match("test:tool",0,second));
        java.util.List<NBTTagCompound> selected=book.snapshot();
        LockBook other=new LockBook(file);
        other.toggle("test:tool",0,first);
        other.toggle("test:other",0,null);
        book.remove(selected);
        assertNull(book.match("test:tool",0,first));
        assertNull(book.match("test:tool",0,second));
        assertNotNull(new LockBook(file).match("test:other",0,null));
    }
}
