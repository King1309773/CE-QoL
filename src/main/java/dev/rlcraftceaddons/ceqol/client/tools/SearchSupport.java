package dev.rlcraftceaddons.ceqol.client.tools;

import dev.rlcraftceaddons.ceqol.config.Feature;
import java.lang.reflect.Method;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraftforge.fml.common.Loader;

/** Optional integrations stay out of the class signature so a client without these mods can start. */
public final class SearchSupport {
    static final ClientTools.Owner COMMENT = owner("CommentSearch");
    static ClientTools.Owner owner(String field) {
        return new ClientTools.Owner("debrisclient","com.github.debris.debrisclient.config.DCConfig",field);
    }

    private static final class Characters {
        static final Map<Character,String> syllables = new ConcurrentHashMap<>();

        static Method matches, getChar, readings;
        static Object dictionary;
        static {
            try {
                Class<?> api = Class.forName("me.towdium.jecharacters.util.Match");
                matches = api.getMethod("matches",String.class,String.class);
                dictionary = api.getField("context").get(null);
                getChar = dictionary.getClass().getMethod("getChar",char.class);
                readings = getChar.getReturnType().getMethod("pinyins");
            } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) { }
        }

        static String read(char c) {
            try {
                Object[] values = (Object[])readings.invoke(getChar.invoke(dictionary,c));
                if (values.length>0) {
                    String s = values[0].toString().toLowerCase(Locale.ROOT);
                    if (!s.isEmpty() && Character.isDigit(s.charAt(s.length()-1))) s=s.substring(0,s.length()-1);
                    return s;
                }
            } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) { }
            return "";
        }
    }

    public static boolean settingsMatch(String entry,String word) {
        if (!Feature.SETTINGS_PINYIN.enabled() || word.isEmpty() || Characters.matches == null) return false;
        try {
            return Boolean.TRUE.equals(Characters.matches.invoke(null,entry,word));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) { return false; }
    }

    public static int matchIndex(String entry,String word,int index) {
        // DebrisClient tries the entire query. MaLiLib splits alternatives before indexOf.
        if (index>=0 || !Feature.SETTINGS_PINYIN.enabled()) return index;
        return settingsMatch(entry,word) ? 0 : index;
    }

    private static final class Options {
        static Method config, pretty, comment;
        static {
            try {
                Class<?> wrapper = Class.forName("fi.dy.masa.malilib.gui.GuiConfigsBase$ConfigOptionWrapper");
                config = wrapper.getMethod("getConfig");
                pretty = config.getReturnType().getMethod("getPrettyName");
                comment = config.getReturnType().getMethod("getComment");
            } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) { }
        }
    }

    public static List<String> comments(List<String> base,Object row) {
        if (!Feature.SETTINGS_COMMENTS.enabled() || row==null || COMMENT.active() || Options.comment==null) return base;
        try {
            Object config = Options.config.invoke(row);
            if (config==null) return base;
            List<String> result = new ArrayList<>(base);
            addText(result,(String)Options.pretty.invoke(config));
            addText(result,(String)Options.comment.invoke(config));
            return result;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException ignored) { return base; }
    }

    private static void addText(List<String> result,String text) {
        if (text==null || text.isEmpty()) return;
        String normalized=text.toLowerCase(Locale.ROOT);
        if (!result.contains(normalized)) result.add(normalized);
    }

    private static final class HeiOwner {
        static final boolean external=Loader.isModLoaded("hecharacters");
    }

    // HEI builds the search tree once. Never change jei.cfg or replace another mod's index.
    public static Object mode(Object original,char prefix) {
        if (prefix!='#' || !Feature.HEI_COMMENTS.enabled() || !(original instanceof Enum)) return original;
        if ("ENABLED".equals(((Enum<?>)original).name())) return original;
        for (Enum<?> value:((Enum<?>)original).getDeclaringClass().getEnumConstants())
            if ("ENABLED".equals(value.name())) return value;
        return original;
    }

    public static Collection<String> names(Collection<String> original,char prefix) {
        if (prefix!=0 || !Feature.HEI_PINYIN.enabled() || HeiOwner.external || Characters.readings==null)
            return original;
        return withReadings(original);
    }

    // The HE Characters overlay does not index CE QoL's own screens.
    static Collection<String> withReadings(Collection<String> original) {
        if(Characters.readings==null) return original;
        List<String> result=null;
        for (String name:original) {
            StringBuilder full=null,initials=null;
            for (int i=0;i<name.length();i++) {
                char c=name.charAt(i);
                if (c<'\u3400' || c>'\u9fff') {
                    if (full!=null && c<128) { full.append(c); initials.append(c); }
                    continue;
                }
                String s=Characters.syllables.computeIfAbsent(c,Characters::read);
                if (s.isEmpty()) continue;
                if (full==null) { full=new StringBuilder(); initials=new StringBuilder(); }
                full.append(s);
                initials.append(s.charAt(0));
            }
            if (full==null) continue;
            if (result==null) result=new ArrayList<>(original);
            addText(result,full.toString());
            addText(result,initials.toString());
        }
        return result==null ? original : result;
    }
}
