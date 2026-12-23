package dev.rlcraftceaddons.ceqol.client.tools;

import java.nio.file.*;
import java.io.IOException;
import net.minecraft.nbt.NBTTagCompound;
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
}