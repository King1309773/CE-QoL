package dev.rlcraftceaddons.reforgingquality;

import com.tmtravlr.qualitytools.config.QualityEntry;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** Maintains selection against the complete pool and maps filtered rows to those entries. */
final class CandidateSelection {
    private final List<Integer> visibleIndices = new ArrayList<>();
    private final BitSet targets = new BitSet();
    private int selected = -1;
    private int listOffset;

    void refresh(List<QualityInfo> previous, List<QualityInfo> next, List<String> searchText, String query,
                 boolean samePool) {
        int first = -1;
        if (samePool && !next.isEmpty()) {
            Map<QualityEntry, Integer> indices = new IdentityHashMap<>();
            for (int i = 0; i < next.size(); i++) indices.putIfAbsent(next.get(i).source, i);
            selected = retainedIndex(previous, next, indices, selected);
            if (listOffset < visibleIndices.size()) {
                first = retainedIndex(previous, next, indices, visibleIndices.get(listOffset));
            }
            BitSet previousTargets = (BitSet) targets.clone();
            targets.clear();
            for (int i = previousTargets.nextSetBit(0); i >= 0; i = previousTargets.nextSetBit(i + 1)) {
                Integer replacement = indices.get(previous.get(i).source);
                if (replacement != null) targets.set(replacement);
            }
        } else {
            selected = -1;
            targets.clear();
        }
        filter(searchText, query);
        listOffset = Math.max(0, visibleIndices.indexOf(first));
    }

    private static int retainedIndex(List<QualityInfo> previous, List<QualityInfo> next,
                                     Map<QualityEntry, Integer> indices, int index) {
        if (index < 0 || index >= previous.size()) return -1;
        Integer replacement = indices.get(previous.get(index).source);
        return replacement == null ? Math.min(index, next.size() - 1) : replacement;
    }

    void filter(List<String> searchText, String query) {
        visibleIndices.clear();
        String normalized = QualitySearch.query(query);
        for (int i = 0; i < searchText.size(); i++) {
            if (searchText.get(i).contains(normalized)) visibleIndices.add(i);
        }
        if (!visibleIndices.contains(selected)) selected = visibleIndices.isEmpty() ? -1 : visibleIndices.get(0);
    }

    void reveal(int rows) {
        int row = visibleIndices.indexOf(selected);
        listOffset = Math.max(row - rows + 1, Math.min(row, listOffset));
        scroll(0, rows);
    }

    void scroll(int step, int rows) {
        listOffset = Math.max(0, Math.min(listOffset + step, visibleIndices.size() - rows));
    }

    void step(int step, int rows) {
        if (visibleIndices.isEmpty()) return;
        int row = Math.max(0, Math.min(visibleIndices.size() - 1, visibleIndices.indexOf(selected) + step));
        select(visibleIndices.get(row));
        reveal(rows);
    }

    int size() { return visibleIndices.size(); }
    int selected() { return selected; }
    int offset() { return listOffset; }
    int atRow(int row) { return visibleIndices.get(listOffset + row); }
    void select(int index) { selected = index; }
    boolean isTarget(int index) { return targets.get(index); }
    int targetCount() { return targets.cardinality(); }
    void toggleTarget(int index) { targets.flip(index); }
    void clearTargets() { targets.clear(); }
    double targetOdds(double[] odds) { return ReforgeProbability.combined(odds, targets); }

    List<String> targetIds(List<String> ids) {
        List<String> selected = new ArrayList<>();
        for (int i = targets.nextSetBit(0); i >= 0; i = targets.nextSetBit(i + 1)) {
            selected.add(ids.get(i));
        }
        return selected;
    }

    int restoreTargets(List<String> ids, List<String> saved) {
        BitSet restored = new BitSet();
        for (String id : saved) {
            int index = ids.indexOf(id);
            if (index >= 0 && index == ids.lastIndexOf(id)) restored.set(index);
        }
        if (!restored.isEmpty()) {
            targets.clear();
            targets.or(restored);
        }
        return restored.cardinality();
    }
}
