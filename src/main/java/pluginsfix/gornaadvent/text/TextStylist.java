package pluginsfix.gornaadvent.text;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TextStylist {

    private static final Pattern HEX_AMPERSAND_PATTERN = Pattern.compile("&#([0-9a-fA-F]{6})");
    private static final Pattern ITALIC_CODE_PATTERN = Pattern.compile("(?i)[&§]o");
    private static final LegacyComponentSerializer SERIALIZER = LegacyComponentSerializer.builder()
            .character('&')
            .hexColors()
            .useUnusualXRepeatedCharacterHexFormat()
            .build();

    private TextStylist() {
    }

    public static Component render(String raw) {
        if (raw == null || raw.isEmpty()) {
            return Component.empty().decoration(TextDecoration.ITALIC, false);
        }
        String cleaned = ITALIC_CODE_PATTERN.matcher(raw).replaceAll("");
        String normalized = normalizeHexCodes(cleaned);
        return SERIALIZER.deserialize(normalized).decoration(TextDecoration.ITALIC, false);
    }

    public static String stripFormatting(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        String withoutHex = HEX_AMPERSAND_PATTERN.matcher(raw).replaceAll("");
        return withoutHex.replaceAll("(?i)[&§][0-9a-fk-orx]", "");
    }

    private static String normalizeHexCodes(String input) {
        Matcher matcher = HEX_AMPERSAND_PATTERN.matcher(input);
        StringBuilder sb = new StringBuilder(input.length() + 16);
        while (matcher.find()) {
            String hex = matcher.group(1);
            StringBuilder replacement = new StringBuilder("&x");
            for (int i = 0; i < hex.length(); i++) {
                replacement.append('&').append(hex.charAt(i));
            }
            matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement.toString()));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }
}
