package dev.rlcraftceaddons.ceqol.sharedconfig;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Pattern;

/** Value and UTF-8 text handling shared by the Xaero configuration formats. */
final class XaeroSettingsFormat {
    private static final Pattern NUMBER = Pattern.compile("-?[0-9]+(?:\\.[0-9]+)?(?:[eE][+-]?[0-9]+)?");

    private XaeroSettingsFormat() {
    }

    static Set<String> keys(String names) {
        return new LinkedHashSet<>(Arrays.asList(names.split(" ")));
    }

    static boolean finiteNumber(String value) {
        return value.length() <= 48 && NUMBER.matcher(value).matches() && Float.isFinite(Float.parseFloat(value));
    }

    static JsonObject object(JsonElement element) {
        return element != null && element.isJsonObject() ? element.getAsJsonObject() : null;
    }

    static String string(JsonElement element) {
        return element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()
                ? element.getAsString() : null;
    }

    static final class Text {
        private final boolean bom;
        final String body;

        Text(byte[] original) throws IOException {
            String decoded = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(original)).toString();
            bom = decoded.startsWith("\uFEFF");
            body = bom ? decoded.substring(1) : decoded;
        }

        byte[] encode(String value) {
            return (bom ? "\uFEFF" + value : value).getBytes(StandardCharsets.UTF_8);
        }
    }
}
