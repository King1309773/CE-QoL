package dev.rlcraftceaddons.ceqol.compat.ime;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

public class ImeCandidatesTest {
    @Test public void preservesNativePageOrderAndSelection() {
        ImeCandidates page = ImeCandidates.read(packet(2, 1, 2, "你好", "拟好", "你好吗", "拟稿"));
        assertEquals(Arrays.asList("拟好", "你好吗"), page.entries);
        assertEquals(1, page.selected);
    }

    @Test public void clearsSelectionOutsideVisiblePage() {
        ImeCandidates page = ImeCandidates.read(packet(-1, 0, 0, "搜狗", "手够"));
        assertEquals(Arrays.asList("搜狗", "手够"), page.entries);
        assertEquals(-1, page.selected);
    }

    @Test public void rejectsOutOfBoundsOffsetAndUnterminatedText() {
        byte[] sample = packet(0, 0, 1, "测试");
        byte[] badOffset = sample.clone();
        ByteBuffer.wrap(badOffset).order(ByteOrder.LITTLE_ENDIAN).putInt(24, 99);
        assertSame(ImeCandidates.EMPTY, ImeCandidates.read(badOffset));
        sample[sample.length - 2] = 1;
        assertSame(ImeCandidates.EMPTY, ImeCandidates.read(sample));
    }

    private static byte[] packet(int selected, int first, int pageSize, String... words) {
        byte[][] values = new byte[words.length][];
        int offset = 24 + 4 * words.length;
        int length = offset;
        for (int index = 0; index < words.length; index++) {
            values[index] = words[index].getBytes(StandardCharsets.UTF_16LE);
            length += values[index].length + 2;
        }
        ByteBuffer packet = ByteBuffer.allocate(length).order(ByteOrder.LITTLE_ENDIAN);
        packet.putInt(length).putInt(0).putInt(words.length).putInt(selected).putInt(first).putInt(pageSize);
        for (byte[] value : values) {
            // Write the UTF-16 string at the current offset while filling the offset table in order.
            int next = packet.position() + 4;
            packet.putInt(offset).position(offset);
            packet.put(value).putShort((short) 0).position(next);
            offset += value.length + 2;
        }
        return packet.array();
    }
}
