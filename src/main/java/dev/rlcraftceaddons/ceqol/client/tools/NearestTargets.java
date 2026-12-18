package dev.rlcraftceaddons.ceqol.client.tools;

import java.util.ArrayList;
import java.util.function.ToDoubleFunction;

/** Stable nearest prefix. Equal distances retain scan order. No references survive clear(). */
final class NearestTargets<T> {
    private final ArrayList<T> items = new ArrayList<>();
    private final ToDoubleFunction<T> distance;

    NearestTargets(ToDoubleFunction<T> distance) { this.distance = distance; }
    void clear() { items.clear(); }
    int size() { return items.size(); }
    T get(int i) { return items.get(i); }

    void offer(T target, int limit) {
        if (limit <= 0) return;
        double value = distance.applyAsDouble(target);
        int lo = 0, hi = items.size();
        if (hi == limit) {
            if (value >= distance.applyAsDouble(items.get(hi - 1))) return;
            items.remove(--hi);
        }
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (value < distance.applyAsDouble(items.get(mid))) hi = mid;
            else lo = mid + 1;
        }
        items.add(lo, target);
    }
}
