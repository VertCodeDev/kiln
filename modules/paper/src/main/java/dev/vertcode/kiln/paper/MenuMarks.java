package dev.vertcode.kiln.paper;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextReplacementConfig;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.jspecify.annotations.NullMarked;

/**
 * What {@code menus.json} says, ready to use on every menu that opens: each menu's marker and the
 * text that finds it, and the characters that mean nothing on Bedrock (space characters and menu
 * art). Immutable, so a reload swaps the whole thing.
 */
@NullMarked
public final class MenuMarks {

    /** Before the first read: no menus, so no title changes. */
    public static final MenuMarks NONE = new MenuMarks(List.of(), Optional.empty());

    private final List<Rule> rules;
    private final Optional<Pattern> strip;

    private MenuMarks(final List<Rule> rules, final Optional<Pattern> strip) {
        this.rules = rules;
        this.strip = strip;
    }

    /**
     * @param bytes a {@code menus.json}
     * @return what it says
     */
    public static MenuMarks parse(final byte[] bytes) {
        JsonObject root = JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
        List<Rule> rules = new ArrayList<>();
        for (JsonElement element : root.getAsJsonArray("menus")) {
            JsonObject menu = element.getAsJsonObject();
            rules.add(new Rule(menu.get("match").getAsString(), menu.get("marker").getAsString()));
        }

        StringBuilder characters = new StringBuilder();
        if (root.has("strip")) {
            for (JsonElement element : root.getAsJsonArray("strip")) {
                element.getAsString().codePoints().forEach(codepoint -> characters.append(String.format("\\x{%X}", codepoint)));
            }
        }

        Optional<Pattern> strip = characters.isEmpty() ? Optional.empty() : Optional.of(Pattern.compile("[" + characters + "]+"));
        return new MenuMarks(List.copyOf(rules), strip);
    }

    /**
     * @return how many menus there are
     */
    public int size() {
        return this.rules.size();
    }

    /**
     * Work out the title a Bedrock player gets for a menu.
     *
     * @param title the title the server sends
     * @return the marked title, with the characters Bedrock cannot use taken out, or empty when the
     *     title is not one of the menus
     */
    public Optional<Component> mark(final Component title) {
        String plain = PlainTextComponentSerializer.plainText().serialize(title);
        for (Rule rule : this.rules) {
            if (!plain.contains(rule.match())) {
                continue;
            }

            Component cleaned = title;
            if (this.strip.isPresent()) {
                cleaned = title.replaceText(TextReplacementConfig.builder().match(this.strip.get()).replacement("").build());
            }

            return Optional.of(Component.text(rule.marker()).append(cleaned));
        }

        return Optional.empty();
    }
}
