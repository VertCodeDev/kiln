package dev.vertcode.kiln.cli;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Callable;

import javax.imageio.ImageIO;

import org.jspecify.annotations.NullMarked;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;

import dev.vertcode.kiln.bedrock.GlyphPages;
import dev.vertcode.kiln.check.Issue;
import dev.vertcode.kiln.config.KilnConfig;
import dev.vertcode.kiln.config.MenuSettings;
import dev.vertcode.kiln.font.FontArt;
import dev.vertcode.kiln.font.Glyph;
import dev.vertcode.kiln.font.JavaFonts;
import dev.vertcode.kiln.menu.BedrockMenus;
import dev.vertcode.kiln.menu.MenuBackground;
import dev.vertcode.kiln.pack.PackTree;

/**
 * {@code kiln preview}: one picture with every glyph as Java draws it next to its cell on the
 * Bedrock page, and one picture per menu with its background over Bedrock's chest screen, so a
 * glyph or a background that sits wrong shows up before anyone joins.
 */
@NullMarked
@Command(name = "preview", description = "Draw every glyph, Java next to Bedrock, and every menu over the Bedrock chest screen, into build/kiln/.")
public final class PreviewCommand implements Callable<Integer> {

    private static final int SCALE = 4;
    private static final int CELL_SCALE = 2;

    @Mixin
    private ProjectOption project = new ProjectOption();

    @Override
    public Integer call() throws Exception {
        KilnConfig config = this.project.load();
        List<Issue> issues = new ArrayList<>();
        PackTree tree = PackTree.read(config.sources(), new ArrayList<>());
        List<Glyph> glyphs = JavaFonts.read(tree, issues);
        Files.createDirectories(config.buildFolder());
        if (glyphs.isEmpty()) {
            System.out.println(Output.yellow("The pack has no glyphs in " + JavaFonts.DEFAULT_FONT + " to preview."));
        } else {
            Map<Integer, BufferedImage> pages = GlyphPages.build(glyphs, config.bedrock(), issues);
            Path out = config.buildFolder().resolve("preview.png");
            ImageIO.write(this.draw(glyphs, pages, config), "png", out.toFile());
            System.out.println(Output.green("Wrote " + out));
        }

        FontArt art = JavaFonts.art(tree);
        for (MenuSettings menu : config.menus()) {
            Optional<MenuBackground> background = BedrockMenus.background(tree, menu, art, issues);
            if (background.isEmpty()) {
                continue;
            }

            Path out = config.buildFolder().resolve("menus").resolve(menu.id() + ".png");
            Files.createDirectories(out.getParent());
            ImageIO.write(MenuPreview.draw(menu.id(), background.get()), "png", out.toFile());
            System.out.println(Output.green("Wrote " + out));
        }

        return 0;
    }

    private BufferedImage draw(final List<Glyph> glyphs, final Map<Integer, BufferedImage> pages, final KilnConfig config) {
        int javaColumn = 16;
        int bedrockColumn = 16;
        int height = 40;
        for (Glyph glyph : glyphs) {
            javaColumn = Math.max(javaColumn, glyph.renderWidth() * SCALE);
            int cell = this.cell(pages, glyph);
            bedrockColumn = Math.max(bedrockColumn, cell * CELL_SCALE);
            height += this.rowHeight(pages, glyph);
        }

        int bedrockX = 120 + javaColumn + 24;
        BufferedImage sheet = new BufferedImage(bedrockX + bedrockColumn + 24, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = sheet.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        graphics.setColor(new Color(24, 20, 30));
        graphics.fillRect(0, 0, sheet.getWidth(), sheet.getHeight());
        graphics.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        graphics.setColor(new Color(170, 170, 180));
        graphics.drawString("glyph", 12, 24);
        graphics.drawString("Java (x" + SCALE + ")", 120, 24);
        graphics.drawString("Bedrock cell (x" + CELL_SCALE + ")", bedrockX, 24);

        int y = 40;
        for (Glyph glyph : glyphs) {
            int row = this.rowHeight(pages, glyph);
            graphics.setColor(new Color(170, 170, 180));
            graphics.drawString(glyph.label(), 12, y + 16);
            graphics.drawImage(glyph.art(), 120, y, glyph.renderWidth() * SCALE, glyph.height() * SCALE, null);

            BufferedImage page = pages.get(glyph.page());
            if (page != null) {
                int cell = page.getWidth() / 16;
                int index = glyph.codepoint() & 0xFF;
                BufferedImage crop = page.getSubimage((index % 16) * cell, (index / 16) * cell, cell, cell);
                graphics.setColor(new Color(60, 56, 70));
                graphics.drawRect(bedrockX - 1, y - 1, cell * CELL_SCALE + 1, cell * CELL_SCALE + 1);
                graphics.drawImage(crop, bedrockX, y, cell * CELL_SCALE, cell * CELL_SCALE, null);
            }

            y += row;
        }

        graphics.dispose();
        return sheet;
    }

    private int cell(final Map<Integer, BufferedImage> pages, final Glyph glyph) {
        BufferedImage page = pages.get(glyph.page());
        return page == null ? 0 : page.getWidth() / 16;
    }

    private int rowHeight(final Map<Integer, BufferedImage> pages, final Glyph glyph) {
        return Math.max(glyph.height() * SCALE, this.cell(pages, glyph) * CELL_SCALE) + 16;
    }
}
