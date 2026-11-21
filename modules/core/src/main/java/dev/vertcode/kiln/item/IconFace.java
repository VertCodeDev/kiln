package dev.vertcode.kiln.item;

import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.List;

import org.jspecify.annotations.NullMarked;

/**
 * One visible face of one cube of a 3D model, ready for {@link ItemIcons} to draw.
 *
 * @param element the cube
 * @param direction the face's direction: {@code up}, {@code south} or {@code east}
 * @param face the face's texture and UV
 * @param texture the face's texture
 */
@NullMarked
record IconFace(ModelElement element, String direction, ModelFace face, BufferedImage texture, int turns) {

    private static final double COS30 = Math.cos(Math.toRadians(30));
    private static final double SIN30 = 0.5;
    private static final List<String> AROUND = List.of("north", "east", "south", "west");

    /**
     * @param direction a face's direction in the model
     * @param turns quarter turns about the vertical axis, each taking north to east
     * @return where the face points after the turns
     */
    static String turned(final String direction, final int turns) {
        int index = AROUND.indexOf(direction);
        return index < 0 ? direction : AROUND.get(Math.floorMod(index + turns, 4));
    }

    /**
     * @return where this face points once the model is turned the way its {@code gui} display turns it
     */
    String facing() {
        return turned(this.direction, this.turns);
    }

    double depth() {
        double[] f = this.turn(this.element.from());
        double[] t = this.turn(this.element.to());
        double[] lo = {Math.min(f[0], t[0]), Math.min(f[1], t[1]), Math.min(f[2], t[2])};
        double[] hi = {Math.max(f[0], t[0]), Math.max(f[1], t[1]), Math.max(f[2], t[2])};
        // Seen from the north east and above: nearer is more east, more north and higher.
        double centre = (lo[0] + hi[0]) / 2 - (lo[2] + hi[2]) / 2 + (lo[1] + hi[1]) / 2;
        return switch (this.facing()) {
            case "up" -> centre + (hi[1] - lo[1]) / 2;
            case "north" -> centre + (hi[2] - lo[2]) / 2;
            default -> centre + (hi[0] - lo[0]) / 2;
        };
    }

    void draw(final Graphics2D graphics, final double scale) {
        double[] f = this.element.from();
        double[] t = this.element.to();
        // The face's corner and its two edges as the texture runs, in the model's own directions.
        double[] origin;
        double[] uEnd;
        double[] vEnd;
        switch (this.direction) {
            case "up" -> {
                origin = new double[] {f[0], t[1], f[2]};
                uEnd = new double[] {t[0], t[1], f[2]};
                vEnd = new double[] {f[0], t[1], t[2]};
            }
            case "north" -> {
                origin = new double[] {t[0], t[1], f[2]};
                uEnd = new double[] {f[0], t[1], f[2]};
                vEnd = new double[] {t[0], f[1], f[2]};
            }
            case "south" -> {
                origin = new double[] {f[0], t[1], t[2]};
                uEnd = new double[] {t[0], t[1], t[2]};
                vEnd = new double[] {f[0], f[1], t[2]};
            }
            case "west" -> {
                origin = new double[] {f[0], t[1], f[2]};
                uEnd = new double[] {f[0], t[1], t[2]};
                vEnd = new double[] {f[0], f[1], f[2]};
            }
            default -> {
                origin = new double[] {t[0], t[1], t[2]};
                uEnd = new double[] {t[0], t[1], f[2]};
                vEnd = new double[] {t[0], f[1], t[2]};
            }
        }

        double[] p0 = project(this.turn(origin), scale);
        double[] pu = project(this.turn(uEnd), scale);
        double[] pv = project(this.turn(vEnd), scale);

        int width = this.texture.getWidth();
        int height = this.texture.getHeight();
        double[] uv = this.face.uv();
        int u1 = (int) Math.round(Math.min(uv[0], uv[2]) / 16 * width);
        int v1 = (int) Math.round(Math.min(uv[1], uv[3]) / 16 * height);
        int u2 = (int) Math.round(Math.max(uv[0], uv[2]) / 16 * width);
        int v2 = (int) Math.round(Math.max(uv[1], uv[3]) / 16 * height);
        if (u2 <= u1 || v2 <= v1) {
            return;
        }

        BufferedImage part = shade(this.texture.getSubimage(u1, v1, u2 - u1, v2 - v1));
        AffineTransform transform = new AffineTransform(
            (pu[0] - p0[0]) / part.getWidth(), (pu[1] - p0[1]) / part.getWidth(),
            (pv[0] - p0[0]) / part.getHeight(), (pv[1] - p0[1]) / part.getHeight(),
            p0[0], p0[1]
        );
        graphics.drawImage(part, transform, null);
    }

    /**
     * @param point a point in the model
     * @return where it is once the model is turned, about the block's middle
     */
    private double[] turn(final double[] point) {
        double x = point[0];
        double z = point[2];
        for (int i = 0; i < Math.floorMod(this.turns, 4); i++) {
            double next = 16 - z;
            z = x;
            x = next;
        }

        return new double[] {x, point[1], z};
    }

    private BufferedImage shade(final BufferedImage part) {
        float light = switch (this.facing()) {
            case "up" -> 1.0f;
            case "north" -> 0.6f;
            default -> 0.8f;
        };

        BufferedImage shaded = new BufferedImage(part.getWidth(), part.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int x = 0; x < part.getWidth(); x++) {
            for (int y = 0; y < part.getHeight(); y++) {
                int argb = part.getRGB(x, y);
                int r = (int) (((argb >> 16) & 0xFF) * light);
                int g = (int) (((argb >> 8) & 0xFF) * light);
                int b = (int) ((argb & 0xFF) * light);
                shaded.setRGB(x, y, (argb & 0xFF000000) | (r << 16) | (g << 8) | b);
            }
        }

        return shaded;
    }

    private static double[] project(final double[] point, final double scale) {
        // East runs to the lower left, north to the lower right; the block's centre stays in the middle.
        double x = (16 - point[0] - point[2]) * COS30;
        double y = (16 + point[0] - point[2]) * SIN30 - point[1];
        return new double[] {ItemIcons.ICON / 2.0 + x * scale, ItemIcons.ICON / 2.0 + y * scale};
    }

}
