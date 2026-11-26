package dev.vertcode.kiln.menu;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;

import javax.imageio.ImageIO;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.jspecify.annotations.NullMarked;

import dev.vertcode.kiln.check.Issue;
import dev.vertcode.kiln.config.MenuSettings;
import dev.vertcode.kiln.font.FontArt;
import dev.vertcode.kiln.font.Glyph;
import dev.vertcode.kiln.pack.PackTree;

/**
 * Makes Java menus look the same on Bedrock.
 * <p>
 * On Java a menu's look is a background glyph in its title. Bedrock draws titles as plain text, so
 * Kiln does it the way Geyser itself makes 1 and 2 row chests: Kiln's Paper plugin puts an invisible
 * marker made of colour codes in front of the title for Bedrock players, and the pack's
 * {@code ui/chest_screen.json} shows the menu's background whenever the title carries that marker.
 * The backgrounds go into the chest panel one level below the keys Geyser's own pack changes, so
 * both packs keep working side by side.
 * <p>
 * The build writes the pictures and {@code ui/chest_screen.json} into the Bedrock pack, and a
 * {@code menus.json} that tells the Paper plugin each menu's marker, the text that finds it, and the
 * characters to take out of the title (space characters and menu art, which mean nothing on
 * Bedrock).
 */
@NullMarked
public final class BedrockMenus {

    /** The panels a background goes into: the screens of a small and a large chest. */
    public static final List<String> PANELS = List.of("small_chest_panel/root_panel/chest_panel", "large_chest_panel/root_panel/chest_panel");

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final int TITLE_X = 8;
    private static final int TITLE_Y = 6;
    private static final int BEDROCK_SLOT_DROP = 3;

    // What every marker starts with, for the parts that change behind any marked menu.
    private static final String ANY_MARKER = "§w§y";
    private static final String SLOT_INVENTORY = "kiln_inventory_item";
    private static final String SLOT_HOTBAR = "kiln_hotbar_item";

    private BedrockMenus() {
    }

    /**
     * @param index the menu's place in {@code menus:}, below 256
     * @return its marker: {@code §w§y}, then the index as eight bits, {@code §w} for 0 and
     *     {@code §y} for 1, highest first, then {@code §r}. Only codes neither Bedrock nor Java
     *     knows, so the client neither shows nor crops it, and Geyser passes them on untouched: it
     *     puts a reset before every colour code that follows a colour, so a marker of hex digits
     *     arrived cut in two and matched no menu. Every marker is the same ten codes long and its
     *     neighbours in a title are never {@code §w} or {@code §y}, so one menu's marker never
     *     turns up inside another's. Geyser's own markers start with {@code §z}.
     */
    public static String marker(final int index) {
        StringBuilder marker = new StringBuilder("§w§y");
        for (int bit = 7; bit >= 0; bit--) {
            marker.append(((index >> bit) & 1) == 0 ? "§w" : "§y");
        }

        return marker.append("§r").toString();
    }

    /**
     * @param tree the merged pack
     * @param menus the menus from {@code kiln.yml}
     * @param art every glyph and space character of the default font
     * @param files the Bedrock pack's files, which this adds to
     * @param issues where to note menus that could not be made
     * @return the {@code menus.json} for the Paper plugin, or empty when there are no menus
     */
    public static Optional<byte[]> write(final PackTree tree, final List<MenuSettings> menus, final FontArt art, final Map<String, byte[]> files, final List<Issue> issues) {
        if (menus.isEmpty()) {
            return Optional.empty();
        }

        if (menus.size() > 256) {
            issues.add(Issue.error("menus", "Kiln marks at most 256 menus"));
            return Optional.empty();
        }

        JsonArray controls = new JsonArray();
        JsonArray list = new JsonArray();
        TreeSet<Integer> strip = new TreeSet<>(art.spaces());
        boolean hideAny = false;
        for (int i = 0; i < menus.size(); i++) {
            MenuSettings menu = menus.get(i);
            String marker = marker(i);
            Optional<MenuBackground> background = background(tree, menu, art, issues);
            if (background.isEmpty()) {
                continue;
            }

            String texture = "textures/kiln/menus/" + menu.id();
            files.put(texture + ".png", png(background.get().image()));
            JsonObject wrapper = new JsonObject();
            wrapper.add("kiln_menu_" + menu.id(), image(texture, background.get(), menu, marker));
            controls.add(wrapper);

            JsonObject entry = new JsonObject();
            entry.addProperty("id", menu.id());
            entry.addProperty("marker", marker);
            entry.addProperty("match", menu.match());
            list.add(entry);
            hideAny |= menu.hideTitle();
            menu.match().codePoints().filter(codepoint -> codepoint >= 0xE000 && codepoint <= 0xF8FF).forEach(strip::add);
        }

        for (Glyph glyph : art.glyphs()) {
            if (glyph.height() > 20) {
                strip.add(glyph.codepoint());
            }
        }

        JsonObject screen = new JsonObject();
        screen.addProperty("namespace", "chest");
        for (String panel : PANELS) {
            JsonObject modification = new JsonObject();
            modification.addProperty("array_name", "controls");
            modification.addProperty("operation", "insert_front");
            modification.add("value", controls.deepCopy());
            JsonArray modifications = new JsonArray();
            modifications.add(modification);
            JsonObject change = new JsonObject();
            change.add("modifications", modifications);
            screen.add(panel, change);
        }

        if (hideAny) {
            screen.add("chest_label", label(menus));
        }

        hideSlots(screen);

        files.put("ui/chest_screen.json", json(screen));

        JsonArray stripped = new JsonArray();
        for (int codepoint : strip) {
            stripped.add(new String(Character.toChars(codepoint)));
        }

        JsonObject manifest = new JsonObject();
        manifest.addProperty("schema", 1);
        manifest.add("menus", list);
        manifest.add("strip", stripped);
        return Optional.of(json(manifest));
    }

    private static JsonObject image(final String texture, final MenuBackground background, final MenuSettings menu, final String marker) {
        JsonObject image = new JsonObject();
        image.addProperty("type", "image");
        image.addProperty("texture", texture);
        image.add("size", pair(background.width(), background.height()));
        image.add("offset", pair(background.x(), background.y()));
        image.addProperty("anchor_from", "top_left");
        image.addProperty("anchor_to", "top_left");
        image.addProperty("layer", menu.layer());
        image.addProperty("$kiln_title", "$container_title");
        image.addProperty("$kiln_show|default", false);
        image.add("variables", shownWhen(marker, "$kiln_show", true));
        image.addProperty("visible", "$kiln_show");
        return image;
    }

    private static JsonObject label(final List<MenuSettings> menus) {
        JsonArray variables = new JsonArray();
        for (int i = 0; i < menus.size(); i++) {
            if (menus.get(i).hideTitle()) {
                variables.addAll(shownWhen(marker(i), "$kiln_label", false));
            }
        }

        JsonObject label = new JsonObject();
        label.addProperty("$kiln_title", "$container_title");
        label.addProperty("$kiln_label|default", true);
        label.add("variables", variables);
        label.addProperty("visible", "$kiln_label");
        return label;
    }

    /**
     * Hide Bedrock's own grey slot squares and the "Inventory" label behind every marked menu: its
     * background is the Java menu art, which draws the slots of the chest, the inventory and the
     * hotbar itself. Only the picture under each slot goes; the item, its count and the click stay.
     * The chest's own slots have their own template, so it changes for every chest screen; the
     * inventory and the hotbar share theirs with other screens, so the chest screen's grids get
     * copies. Geyser's pack changes the chest grids and panel sizes, never these keys.
     */
    private static void hideSlots(final JsonObject screen) {
        screen.add("chest_grid_item@common.container_item", slotTemplate("container_items"));
        screen.add(SLOT_INVENTORY + "@common.grid_item_for_inventory", slotTemplate("inventory_items"));
        screen.add(SLOT_HOTBAR + "@common.grid_item_for_hotbar", slotTemplate("hotbar_items"));
        for (String panel : PANELS) {
            JsonObject hotbar = new JsonObject();
            hotbar.addProperty("grid_item_template", "chest." + SLOT_HOTBAR);
            screen.add(panel + "/hotbar_grid", hotbar);

            JsonObject inventory = new JsonObject();
            inventory.addProperty("grid_item_template", "chest." + SLOT_INVENTORY);
            screen.add(panel + "/inventory_panel_bottom_half_with_label/inventory_panel/inventory_grid", inventory);

            JsonObject label = new JsonObject();
            label.addProperty("$kiln_title", "$container_title");
            label.addProperty("$kiln_inventory_label|default", true);
            label.add("variables", shownWhen(ANY_MARKER + "§r", "$kiln_inventory_label", false));
            label.addProperty("visible", "$kiln_inventory_label");
            screen.add(panel + "/inventory_panel_bottom_half_with_label/inventory_label", label);
        }
    }

    // A slot whose grey square is an empty panel while the title carries any Kiln marker.
    private static JsonObject slotTemplate(final String collection) {
        JsonObject when = new JsonObject();
        when.addProperty("requires", "(not (($kiln_title - '" + ANY_MARKER + "') = $kiln_title))");
        when.addProperty("$background_images", "common.empty_panel");
        JsonArray variables = new JsonArray();
        variables.add(when);

        JsonObject slot = new JsonObject();
        slot.addProperty("$item_collection_name", collection);
        slot.addProperty("$kiln_title", "$container_title");
        slot.add("variables", variables);
        return slot;
    }

    private static JsonArray shownWhen(final String marker, final String variable, final boolean value) {
        String bare = marker.substring(0, marker.length() - 2);
        JsonObject when = new JsonObject();
        when.addProperty("requires", "(not (($kiln_title - '" + bare + "') = $kiln_title))");
        when.addProperty(variable, value);
        JsonArray variables = new JsonArray();
        variables.add(when);
        return variables;
    }

    /**
     * Work out a menu's background: its own picture, or the art of the glyph its match starts with,
     * placed where Java draws it unless {@code offset} says otherwise.
     *
     * @param tree the merged pack
     * @param menu the menu
     * @param art every glyph of the default font
     * @param issues where to note a background that could not be found
     * @return the background, or empty when there is none
     */
    public static Optional<MenuBackground> background(final PackTree tree, final MenuSettings menu, final FontArt art, final List<Issue> issues) {
        if (menu.background().isPresent()) {
            Optional<byte[]> bytes = tree.file(menu.background().get());
            if (bytes.isEmpty()) {
                issues.add(Issue.error("menus." + menu.id(), "background " + menu.background().get() + " is not in the pack"));
                return Optional.empty();
            }

            try {
                BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes.get()));
                int[] offset = menu.offset().orElse(new int[] {0, 0});
                return Optional.of(new MenuBackground(image, image.getWidth(), image.getHeight(), offset[0], offset[1]));
            } catch (final IOException exception) {
                issues.add(Issue.error("menus." + menu.id(), "background " + menu.background().get() + " is not a picture"));
                return Optional.empty();
            }
        }

        int first = menu.match().codePointAt(0);
        Optional<Glyph> glyph = art.glyph(first);
        if (glyph.isEmpty()) {
            issues.add(Issue.error("menus." + menu.id(), String.format("match starts with U+%04X, which no glyph draws; name a background", first)));
            return Optional.empty();
        }

        // Java draws the glyph at its own height, its top ascent pixels above the title's baseline.
        Glyph menuGlyph = glyph.get();
        int width = menuGlyph.renderWidth();
        int height = menuGlyph.height();
        // Bedrock's grids sit lower than Java's: the chest grid 4 pixels, the inventory 3 and the
        // hotbar 2 (from Bedrock's chest_screen.json and ui_common.json), so 3 down lines every slot
        // up within a pixel.
        int[] offset = menu.offset().orElse(new int[] {0, TITLE_Y + 7 - menuGlyph.ascent() + BEDROCK_SLOT_DROP});
        if (menu.offset().isEmpty()) {
            issues.add(Issue.note("menus." + menu.id(), "no offset set: the background starts at the screen's left edge, " + offset[1]
                + " pixels down, where Java draws the glyph after its shift back of " + TITLE_X + " and Bedrock's slots sit; check kiln preview"));
        }

        return Optional.of(new MenuBackground(scale(menuGlyph.art(), width, height), width, height, offset[0], offset[1]));
    }

    private static BufferedImage scale(final BufferedImage art, final int width, final int height) {
        if (art.getWidth() <= width * 4) {
            return art;
        }

        // Keep up to four times the menu's size, enough to stay sharp on a large screen.
        BufferedImage scaled = new BufferedImage(width * 4, height * 4, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = scaled.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        graphics.drawImage(art, 0, 0, scaled.getWidth(), scaled.getHeight(), null);
        graphics.dispose();
        return scaled;
    }

    private static JsonArray pair(final int a, final int b) {
        JsonArray array = new JsonArray();
        array.add(a);
        array.add(b);
        return array;
    }

    private static byte[] json(final JsonObject object) {
        return (GSON.toJson(object) + "\n").getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] png(final BufferedImage image) {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            ImageIO.write(image, "png", bytes);
            return bytes.toByteArray();
        } catch (final IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
