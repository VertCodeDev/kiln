package dev.vertcode.kiln.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.jspecify.annotations.NullMarked;

/**
 * One menu that looks on Bedrock the way it does on Java: an entry of {@code menus:} in
 * {@code kiln.yml}.
 * <pre>
 * menus:
 *   gem:
 *     match: ""          # text in the Java title that marks this menu, usually its background glyph
 *     background: assets/demo/textures/menu/gem.png   # optional: the glyph's own art by default
 *     offset: [0, -11]         # where the background sits from the screen's top left corner
 *     hide-title: false        # hide the menu's title text on Bedrock
 * </pre>
 *
 * @param id the menu's id, used in file names
 * @param match the text a Java title contains when it is this menu
 * @param background a picture in the pack to draw behind the slots, or empty to use the art of the
 *     glyph {@code match} starts with
 * @param offset where the background sits, from the top left of the screen, or empty for where Java
 *     draws the glyph
 * @param layer the background's layer among the screen's controls
 * @param hideTitle whether Bedrock hides the title text over this menu
 */
@NullMarked
public record MenuSettings(String id, String match, Optional<String> background, Optional<int[]> offset, int layer, boolean hideTitle) {

    private static final String BAD_OFFSET = "menus.%s.offset must be two numbers, such as [0, -11]";

    /**
     * @param section the {@code menus:} block
     * @return every menu, in file order; the order decides each menu's marker, so add new menus at
     *     the end
     */
    public static List<MenuSettings> parse(final Section section) {
        List<MenuSettings> menus = new ArrayList<>();
        for (Map.Entry<String, Object> entry : section.raw().entrySet()) {
            Section menu = section.section(entry.getKey());
            Optional<int[]> offset = Optional.empty();
            List<String> numbers = menu.strings("offset");
            if (!numbers.isEmpty()) {
                if (numbers.size() != 2) {
                    throw new KilnConfigException(String.format(BAD_OFFSET, entry.getKey()));
                }

                try {
                    offset = Optional.of(new int[] {Integer.parseInt(numbers.get(0)), Integer.parseInt(numbers.get(1))});
                } catch (final NumberFormatException exception) {
                    throw new KilnConfigException(String.format(BAD_OFFSET, entry.getKey()));
                }
            }

            menus.add(new MenuSettings(
                entry.getKey(),
                menu.require("match"),
                menu.string("background"),
                offset,
                menu.integer("layer", 0),
                menu.bool("hide-title", false)
            ));
        }

        return menus;
    }
}
