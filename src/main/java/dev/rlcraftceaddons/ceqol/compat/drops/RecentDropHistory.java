package dev.rlcraftceaddons.ceqol.compat.drops;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import net.minecraft.util.ResourceLocation;

/** Bounded, client-session history. Entries contain only registry identifiers. */
final class RecentDropHistory {
    private static final int LIMIT = 12;
    private final List<Entry> entries = new ArrayList<>(LIMIT);

    void record(Entry entry) {
        entries.remove(entry);
        entries.add(0, entry);
        if (entries.size() > LIMIT) entries.remove(LIMIT);
    }

    List<Entry> snapshot() {
        return Collections.unmodifiableList(new ArrayList<>(entries));
    }

    static final class Entry {
        final ResourceLocation mob;
        final int subspecies;
        final int variant;

        Entry(ResourceLocation mob) {
            this(mob, -1, -1);
        }

        Entry(ResourceLocation mob, int subspecies, int variant) {
            this.mob = Objects.requireNonNull(mob);
            this.subspecies = subspecies;
            this.variant = variant;
        }

        boolean isVariant() {
            return subspecies >= 0 && variant >= 0;
        }

        @Override
        public boolean equals(Object value) {
            if (!(value instanceof Entry)) return false;
            Entry other = (Entry) value;
            return mob.equals(other.mob) && subspecies == other.subspecies && variant == other.variant;
        }

        @Override
        public int hashCode() {
            return (mob.hashCode() * 31 + subspecies) * 31 + variant;
        }
    }
}
