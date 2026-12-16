package dev.rlcraftceaddons.ceqol.client.tools;

import java.util.*;

/** A changed cost or modifier confirms a roll. Identical replies cannot safely be retried. */
final class BaubleRoll {
    private final Set<String> targets;
    private final int limit;
    int sent;
    private int waited, cost;
    private String modifier;

    BaubleRoll(Set<String> targets,int limit) {
        if (targets.isEmpty() || limit<1 || limit>64) throw new IllegalArgumentException();
        this.targets=new HashSet<>(targets);
        this.limit=limit;
    }

    String step(String current,int price,boolean affordable) {
        if (targets.contains(current)) return "hit";
        if (modifier!=null && cost==price && modifier.equals(current))
            return ++waited>=60 ? "timeout" : "wait";
        if (sent>=limit) return "limit";
        if (price<0 || !affordable) return "xp";
        modifier=current;
        cost=price;
        waited=0;
        sent++;
        return "send";
    }
}
