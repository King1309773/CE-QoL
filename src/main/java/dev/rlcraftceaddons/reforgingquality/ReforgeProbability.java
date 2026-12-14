package dev.rlcraftceaddons.reforgingquality;

import java.util.BitSet;
import java.util.Locale;

final class ReforgeProbability {
    private ReforgeProbability() {}

    static double combined(double[] odds, BitSet targets) {
        double total = 0;
        for (int index = targets.nextSetBit(0); index >= 0; index = targets.nextSetBit(index + 1)) {
            double probability = odds[index];
            if (Double.isNaN(probability)) return Double.NaN;
            total += probability;
        }
        return targets.cardinality() == odds.length && odds.length != 0 ? 1 : Math.min(total, Math.nextDown(1D));
    }

    static double withinRolls(double probability, int rolls) {
        if (probability == 1) return 1;
        double cumulative = -Math.expm1(rolls * Math.log1p(-probability));
        return Math.min(cumulative, Math.nextDown(1D));
    }

    static String format(double probability, int decimals) {
        if (Double.isNaN(probability)) return "";
        if (probability == 0) return "0%";
        if (probability == 1) return "100%";
        double threshold = decimals == 1 ? 0.001 : 0.0001;
        if (probability < threshold) return decimals == 1 ? "<0.1%" : "<0.01%";
        if (probability > 1 - threshold) return decimals == 1 ? ">99.9%" : ">99.99%";
        return String.format(Locale.ROOT, "%." + decimals + "f%%", probability * 100);
    }
}
