package dev.vertcode.kiln.cli;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

import org.jspecify.annotations.NullMarked;

import dev.vertcode.kiln.menu.MenuBackground;

/**
 * Draws a menu's background over Bedrock's chest screen, at the screen's real size and with its
 * slots where Bedrock puts them, so a background that sits wrong shows before anyone joins. The
 * slot positions come from Bedrock's own {@code chest_screen.json} and {@code ui_common.json}: the
 * chest grid starts 7 pixels in and 21 down, the inventory's bottom is 26 pixels above the screen's
 * bottom and the hotbar's 5.
 */
@NullMarked
public final class MenuPreview {

    private static final int SCALE = 3;
    private static final int WIDTH = 176;
    private static final int SMALL = 166;
    private static final int LARGE = 220;

    private MenuPreview() {
    }

    /**
     * @param id the menu's id, written on the picture
     * @param background the menu's background
     * @return the picture
     */
    public static BufferedImage draw(final String id, final MenuBackground background) {
        // A 6 row menu is about 222 pixels tall, a 3 row one about 166.
        boolean large = background.height() > (SMALL + LARGE) / 2;
        int height = large ? LARGE : SMALL;
        int rows = large ? 6 : 3;
        BufferedImage sheet = new BufferedImage(WIDTH * SCALE + 40, height * SCALE + 70, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = sheet.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        graphics.setColor(new Color(24, 20, 30));
        graphics.fillRect(0, 0, sheet.getWidth(), sheet.getHeight());
        graphics.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        graphics.setColor(new Color(170, 170, 180));
        graphics.drawString(id + ": background " + background.width() + "x" + background.height() + " at " + background.x() + ", " + background.y()
            + (large ? " (large chest)" : " (small chest)"), 20, 24);

        int left = 20;
        int top = 40;
        graphics.setColor(new Color(198, 198, 198));
        graphics.fillRect(left, top, WIDTH * SCALE, height * SCALE);
        graphics.drawImage(background.image(), left + background.x() * SCALE, top + background.y() * SCALE,
            background.width() * SCALE, background.height() * SCALE, null);

        graphics.setColor(new Color(255, 255, 255, 140));
        graphics.setStroke(new BasicStroke(1));
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < 9; column++) {
                slot(graphics, left, top, 7 + column * 18, 21 + row * 18);
            }
        }

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                slot(graphics, left, top, 7 + column * 18, height - 80 + row * 18);
            }
        }

        for (int column = 0; column < 9; column++) {
            slot(graphics, left, top, 7 + column * 18, height - 23);
        }

        graphics.setColor(new Color(255, 92, 138));
        graphics.drawRect(left, top, WIDTH * SCALE - 1, height * SCALE - 1);
        graphics.dispose();
        return sheet;
    }

    private static void slot(final Graphics2D graphics, final int left, final int top, final int x, final int y) {
        graphics.drawRect(left + x * SCALE, top + y * SCALE, 18 * SCALE - 1, 18 * SCALE - 1);
    }
}
