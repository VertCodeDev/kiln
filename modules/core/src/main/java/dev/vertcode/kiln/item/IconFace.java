package dev.vertcode.kiln.item;

import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;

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
record IconFace(ModelElement element, String direction, ModelFace face, BufferedImage texture) {

    private static final double COS30 = Math.cos(Math.toRadians(30));
    private static final double SIN30 = 0.5;

    double depth() {
        double[] f = this.element.from();
        double[] t = this.element.to();
        double centre = (f[0] + t[0]) / 2 + (f[2] + t[2]) / 2 + (f[1] + t[1]) / 2;
        return switch (this.direction) {
            case "up" -> centre + (t[1] - f[1]) / 2;
            case "south" -> centre + (t[2] - f[2]) / 2;
            default -> centre + (t[0] - f[0]) / 2;
        };
    }

    void draw(final Graphics2D graphics, final double scale) {
        double[] f = this.element.from();
        double[] t = this.element.to();
        double[] origin;
        double[] uAxis;
        double[] vAxis;
        switch (this.direction) {
            case "up" -> {
                origin = new double[] {f[0], t[1], f[2]};
                uAxis = new double[] {t[0] - f[0], 0, 0};
                vAxis = new double[] {0, 0, t[2] - f[2]};
            }
            case "south" -> {
                origin = new double[] {f[0], t[1], t[2]};
                uAxis = new double[] {t[0] - f[0], 0, 0};
                vAxis = new double[] {0, -(t[1] - f[1]), 0};
            }
            default -> {
                origin = new double[] {t[0], t[1], t[2]};
                uAxis = new double[] {0, 0, -(t[2] - f[2])};
                vAxis = new double[] {0, -(t[1] - f[1]), 0};
            }
        }

        double[] p0 = project(origin, scale);
        double[] pu = project(add(origin, uAxis), scale);
        double[] pv = project(add(origin, vAxis), scale);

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

    private BufferedImage shade(final BufferedImage part) {
        float light = switch (this.direction) {
            case "up" -> 1.0f;
            case "south" -> 0.8f;
            default -> 0.6f;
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
        double x = (point[0] - point[2]) * COS30;
        double y = (point[0] + point[2]) * SIN30 - point[1];
        return new double[] {ItemIcons.ICON / 2.0 + x * scale, ItemIcons.ICON / 2.0 + y * scale};
    }

    private static double[] add(final double[] a, final double[] b) {
        return new double[] {a[0] + b[0], a[1] + b[1], a[2] + b[2]};
    }
}
