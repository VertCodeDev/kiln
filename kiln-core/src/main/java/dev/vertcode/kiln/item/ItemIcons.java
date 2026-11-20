package dev.vertcode.kiln.item;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import javax.imageio.ImageIO;

import org.jspecify.annotations.NullMarked;

import dev.vertcode.kiln.pack.PackTree;

/**
 * Draws the picture Bedrock shows for an item in the inventory. A flat item is its layers drawn on
 * top of each other. A 3D model is drawn the way Java's inventory shows a block: from above, the
 * top face lit, the two side faces darker, nearer cubes over farther ones.
 */
@NullMarked
public final class ItemIcons {

    /** The icon's width and height in pixels. */
    static final int ICON = 64;

    private ItemIcons() {
    }

    /**
     * @param tree the merged pack
     * @param model the model to draw
     * @return its icon, or empty when a texture it needs is missing
     */
    public static Optional<BufferedImage> draw(final PackTree tree, final JavaModel model) {
        return model.flat() ? flat(tree, model) : cubes(tree, model);
    }

    /**
     * @param tree the merged pack
     * @param id a texture id
     * @return the texture, or empty when it is not in the pack; an animated texture gives its first
     *     frame
     */
    public static Optional<BufferedImage> texture(final PackTree tree, final String id) {
        Optional<byte[]> bytes = tree.file(JavaModel.texturePath(id));
        if (bytes.isEmpty()) {
            return Optional.empty();
        }

        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes.get()));
            if (image == null) {
                return Optional.empty();
            }

            if (image.getHeight() > image.getWidth() && image.getHeight() % image.getWidth() == 0) {
                image = image.getSubimage(0, 0, image.getWidth(), image.getWidth());
            }

            BufferedImage copy = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
            copy.getGraphics().drawImage(image, 0, 0, null);
            return Optional.of(copy);
        } catch (final IOException exception) {
            return Optional.empty();
        }
    }

    private static Optional<BufferedImage> flat(final PackTree tree, final JavaModel model) {
        List<String> layers = model.layers();
        if (layers.isEmpty()) {
            return Optional.empty();
        }

        BufferedImage result = null;
        for (String layer : layers) {
            Optional<BufferedImage> texture = texture(tree, layer);
            if (texture.isEmpty()) {
                return Optional.empty();
            }

            if (result == null) {
                result = new BufferedImage(texture.get().getWidth(), texture.get().getHeight(), BufferedImage.TYPE_INT_ARGB);
            }

            Graphics2D graphics = result.createGraphics();
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            graphics.drawImage(texture.get(), 0, 0, result.getWidth(), result.getHeight(), null);
            graphics.dispose();
        }

        return Optional.ofNullable(result);
    }

    private static Optional<BufferedImage> cubes(final PackTree tree, final JavaModel model) {
        List<IconFace> quads = new ArrayList<>();
        for (ModelElement element : model.elements()) {
            for (Map.Entry<String, ModelFace> face : element.faces().entrySet()) {
                String direction = face.getKey();
                if (!direction.equals("up") && !direction.equals("south") && !direction.equals("east")) {
                    continue;
                }

                String key = face.getValue().texture().startsWith("#") ? face.getValue().texture().substring(1) : face.getValue().texture();
                String id = model.textures().getOrDefault(key, model.textures().get("all"));
                if (id == null) {
                    continue;
                }

                Optional<BufferedImage> texture = texture(tree, id);
                if (texture.isEmpty()) {
                    return Optional.empty();
                }

                quads.add(new IconFace(element, direction, face.getValue(), texture.get()));
            }
        }

        if (quads.isEmpty()) {
            return Optional.empty();
        }

        // Painter's order: farther and lower faces first.
        quads.sort(Comparator.comparingDouble(IconFace::depth));
        BufferedImage icon = new BufferedImage(ICON, ICON, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = icon.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        // A full block spans 32 model pixels from its top corner to its bottom corner.
        double scale = ICON / 32.0 * 0.96;
        for (IconFace quad : quads) {
            quad.draw(graphics, scale);
        }

        graphics.dispose();
        return Optional.of(icon);
    }
}
