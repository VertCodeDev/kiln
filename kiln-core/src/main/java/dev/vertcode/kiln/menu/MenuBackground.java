package dev.vertcode.kiln.menu;

import java.awt.image.BufferedImage;

import org.jspecify.annotations.NullMarked;

/**
 * A menu's background, ready for the Bedrock pack.
 *
 * @param image the picture
 * @param width its width in screen pixels
 * @param height its height in screen pixels
 * @param x its left edge from the screen's left
 * @param y its top edge from the screen's top
 */
@NullMarked
public record MenuBackground(BufferedImage image, int width, int height, int x, int y) {
}
