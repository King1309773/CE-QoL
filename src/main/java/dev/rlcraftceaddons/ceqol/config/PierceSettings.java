package dev.rlcraftceaddons.ceqol.config;

import java.io.IOException;
import java.util.Arrays;
import java.util.Map;
import net.minecraftforge.common.config.Configuration;

/** Immutable sub-options. The master switch is Feature.LYCANITES_PIERCE. */
public final class PierceSettings {
    public enum Option {
        SCALE("pierceScale",true), MULTIPLIER("piercePercent",100),
        LIMIT("pierceLimit",true), CAP("pierceCap",30),
        ENCHANT("pierceEnchant",true), RESIST("pierceResist",true), PLAYERS("piercePlayers",true);

        public final String key;
        public final boolean percent;
        final int initial;
        Option(String key,int value) { this.key=key; initial=value; percent=true; }
        Option(String key,boolean value) { this.key=key; initial=value?1:0; percent=false; }
        public String field() { return "features."+key; }
    }

    private static final Option[] ALL=Option.values();
    private static final String CATEGORY="pierce";
    private final int[] values;

    public PierceSettings() {
        values=new int[ALL.length];
        for (Option o:ALL) values[o.ordinal()]=o.initial;
    }
    private PierceSettings(int[] v) { values=v; }

    public int value(Option o) { return values[o.ordinal()]; }
    public boolean on(Option o) { return value(o)!=0; }
    public PierceSettings with(Option o,int value) {
        if (value<0 || value>(o.percent?100:1)) throw new IllegalArgumentException(o.key);
        int[] copy=values.clone();
        copy[o.ordinal()]=value;
        return new PierceSettings(copy);
    }

    public double amount(double original,float total) {
        if (original<=0 || total<=0 || !Double.isFinite(original) || !Float.isFinite(total)) return original;
        double p=original;
        if (on(Option.SCALE)) p*=value(Option.MULTIPLIER)/100D;
        if (on(Option.LIMIT)) p=Math.min(p,total*(value(Option.CAP)/100D));
        return p;
    }

    static PierceSettings read(Configuration c) {
        PierceSettings p=new PierceSettings();
        for (Option o:ALL) {
            int i=o.percent ? c.get(CATEGORY,o.key,o.initial).getInt(o.initial)
                    : c.get(CATEGORY,o.key,o.initial!=0).getBoolean()?1:0;
            p.values[o.ordinal()]=Math.min(100,Math.max(0,i));
        }
        return p;
    }
    void write(Configuration c) {
        for (Option o:ALL) {
            if (o.percent) c.get(CATEGORY,o.key,o.initial).set(value(o));
            else c.get(CATEGORY,o.key,o.initial!=0).set(on(o));
        }
    }
    public void encode(Map<String,String> out) {
        for (Option o:ALL) out.put(o.field(),o.percent?Integer.toString(value(o)):Boolean.toString(on(o)));
    }
    public static PierceSettings decode(Map<String,String> in) throws IOException {
        PierceSettings p=new PierceSettings();
        for (Option o:ALL) {
            String s=in.get(o.field());
            if (s==null || !s.matches(o.percent?"0|[1-9][0-9]?|100":"true|false"))
                throw new IOException("Invalid pierce option "+o.key);
            p.values[o.ordinal()]=o.percent?Integer.parseInt(s):Boolean.parseBoolean(s)?1:0;
        }
        return p;
    }
    @Override public boolean equals(Object other) {
        return other instanceof PierceSettings && Arrays.equals(values,((PierceSettings)other).values);
    }
    @Override public int hashCode() { return Arrays.hashCode(values); }
}
