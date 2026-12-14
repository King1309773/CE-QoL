package dev.rlcraftceaddons.ceqol.compat.ime;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Visible page of the Win32 CANDIDATELIST. */
final class ImeCandidates {
    static final ImeCandidates EMPTY = new ImeCandidates(Collections.emptyList(), -1);
    private static final int HEADER_SIZE = 24;
    private static final int PAGE_LIMIT = 10;

    final List<String> entries;
    final int selected;

    ImeCandidates(List<String> entries, int selected) {
        this.entries = Collections.unmodifiableList(entries);
        this.selected = selected;
    }

    static ImeCandidates read(byte[] bytes) {
        if (bytes.length < HEADER_SIZE) return EMPTY;
        ByteBuffer packet = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        int size = packet.getInt(0);
        int count = packet.getInt(8);
        int selection = packet.getInt(12);
        int pageStart = packet.getInt(16);
        int pageSize = packet.getInt(20);
        if (size < HEADER_SIZE || size > bytes.length || count <= 0 || count > (size - HEADER_SIZE) / 4
                || pageStart < 0 || pageStart >= count || pageSize < 0) return EMPTY;
        int startOfText = HEADER_SIZE + count * 4;
        int length = Math.min(Math.min(pageSize == 0 ? PAGE_LIMIT : pageSize, PAGE_LIMIT), count - pageStart);
        List<String> entries = new ArrayList<>(length);
        for (int row = 0; row < length; ++row) {
            int start = packet.getInt(HEADER_SIZE + (pageStart + row) * 4);
            if (start < startOfText || start > size - 2 || (start & 1) != 0) return EMPTY;
            int end = start;
            while (end <= size - 2 && packet.getShort(end) != 0) end += 2;
            if (end > size - 2) return EMPTY;
            entries.add(new String(bytes, start, end - start, StandardCharsets.UTF_16LE).replace('\u00a7', '\ufffd'));
        }
        int selected = selection >= pageStart && selection - pageStart < entries.size() ? selection - pageStart : -1;
        return new ImeCandidates(entries, selected);
    }
}
