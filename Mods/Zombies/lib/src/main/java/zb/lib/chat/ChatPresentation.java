package zb.lib.chat;

import java.util.ArrayDeque;
import java.util.Locale;
import java.util.regex.Pattern;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

final class ChatPresentation {
    private static final Pattern HEX = Pattern.compile("#[0-9a-fA-F]{6}");
    private static final Pattern TOKEN = Pattern.compile(
            "<lang:([a-z0-9_.:/-]+)>|<(/?)(color:(?:#[0-9a-f]{6}|[a-z_]+)|[a-z_]+|#[0-9a-f]{6})>|[&§]([0-9a-fk-or])",
            Pattern.CASE_INSENSITIVE);

    private ChatPresentation() {}

    static boolean validColor(String input) {
        Formatting format = Formatting.byName(input);
        return HEX.matcher(input).matches() || (format != null && format.isColor());
    }

    static boolean validFormat(String input) {
        Formatting format = Formatting.byName(input);
        return format != null && format.isModifier();
    }

    private static Style apply(Style base, String token) {
        if (HEX.matcher(token).matches()) return base.withColor(Integer.parseInt(token.substring(1), 16));
        Formatting format = Formatting.byName(token);
        return format == null ? base : base.withFormatting(format);
    }

    static MutableText parse(String input, Style base) {
        MutableText out = Text.empty();
        record Frame(String tag, Style style) {}
        var stack = new ArrayDeque<Frame>();
        Style current = base;
        var match = TOKEN.matcher(input);
        int previous = 0;
        while (match.find()) {
            if (match.start() > previous) out.append(Text.literal(input.substring(previous, match.start())).setStyle(current));
            if (match.group(1) != null) {
                out.append(Text.translatableWithFallback(match.group(1), match.group(1)).setStyle(current));
            } else if (match.group(4) != null) {
                var legacy = Formatting.byCode(Character.toLowerCase(match.group(4).charAt(0)));
                if (legacy == Formatting.RESET) {
                    current = base;
                    stack.clear();
                } else if (legacy != null) {
                    current = current.withFormatting(legacy);
                }
            } else {
                String tag = match.group(3).toLowerCase(Locale.ROOT);
                String styleName = tag.startsWith("color:") ? tag.substring(6) : tag;
                if (!match.group(2).isEmpty()) {
                    if (!stack.isEmpty() && (stack.peek().tag().equals(tag)
                            || tag.equals("color") && stack.peek().tag().startsWith("color:"))) {
                        current = stack.pop().style();
                    } else out.append(Text.literal(match.group()).setStyle(current));
                } else if (tag.equals("reset")) {
                    current = base;
                    stack.clear();
                } else if (validColor(styleName) || tag.equals(styleName) && validFormat(styleName)) {
                    stack.push(new Frame(tag, current));
                    current = apply(current, styleName);
                } else out.append(Text.literal(match.group()).setStyle(current));
            }
            previous = match.end();
        }
        if (previous < input.length()) out.append(Text.literal(input.substring(previous)).setStyle(current));
        return out;
    }

    static Text render(ChatStore.Line line) {
        var text = Text.empty();
        if (line.replyAuthor() != null) {
            text.append(Text.translatableWithFallback("zb.net.chat.reply_line", " reply to %1$s: %2$s",
                    Text.literal(line.replyAuthor()).formatted(Formatting.GRAY),
                    parse(line.replyBody(), Style.EMPTY.withColor(Formatting.GRAY))).formatted(Formatting.DARK_GRAY));
            text.append("\n ");
        }
        var profile = line.profile();
        Style prefix = apply(apply(Style.EMPTY, profile.prefixColor()), profile.prefixFormat());
        Style body = apply(apply(Style.EMPTY, profile.bodyColor()), profile.bodyFormat());
        return text.append(Text.literal("(#" + line.serverNumber() + ")").formatted(Formatting.DARK_GRAY))
                .append(parse(profile.first(), prefix)).append(parse(profile.second(), prefix))
                .append(line.author() + ": ").append(parse(line.body(), body))
                .styled(style -> style.withClickEvent(new ClickEvent.RunCommand("/replyto LOCAL " + line.id())));
    }
}
