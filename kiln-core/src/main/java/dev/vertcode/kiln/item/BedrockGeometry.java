package dev.vertcode.kiln.item;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

import dev.vertcode.kiln.pack.PackTree;

/**
 * Turns a 3D Java model into Bedrock geometry and one texture. Bedrock geometry has a single
 * texture, so every texture the model uses is laid side by side in one atlas and the faces point
 * into it.
 * <p>
 * Java and Bedrock mirror the x axis of each other: a cube from {@code (x1, y1, z1)} to
 * {@code (x2, y2, z2)} becomes a Bedrock cube at {@code (8 - x2, y1, z1 - 8)}, Java's east face is
 * Bedrock's west, and rotations about x and y change sign.
 *
 * @param geometry the {@code .geo.json} contents
 * @param texture the atlas the geometry points into
 */
@NullMarked
public record BedrockGeometry(JsonObject geometry, BufferedImage texture) {

    /**
     * @param tree the merged pack
     * @param model a 3D model
     * @param identifier the geometry's identifier, {@code geometry.kiln.demo_gem}
     * @return the geometry, or empty when a texture it needs is missing
     */
    public static Optional<BedrockGeometry> build(final PackTree tree, final JavaModel model, final String identifier) {
        Map<String, BufferedImage> textures = new LinkedHashMap<>();
        for (ModelElement element : model.elements()) {
            for (ModelFace face : element.faces().values()) {
                String id = textureOf(model, face);
                if (id == null || textures.containsKey(id)) {
                    continue;
                }

                Optional<BufferedImage> texture = ItemIcons.texture(tree, id);
                if (texture.isEmpty()) {
                    return Optional.empty();
                }

                textures.put(id, texture.get());
            }
        }

        if (textures.isEmpty()) {
            return Optional.empty();
        }

        int width = 0;
        int height = 0;
        Map<String, Integer> offsets = new LinkedHashMap<>();
        for (Map.Entry<String, BufferedImage> texture : textures.entrySet()) {
            offsets.put(texture.getKey(), width);
            width += texture.getValue().getWidth();
            height = Math.max(height, texture.getValue().getHeight());
        }

        BufferedImage atlas = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = atlas.createGraphics();
        for (Map.Entry<String, BufferedImage> texture : textures.entrySet()) {
            graphics.drawImage(texture.getValue(), offsets.get(texture.getKey()), 0, null);
        }

        graphics.dispose();

        JsonArray cubes = new JsonArray();
        for (ModelElement element : model.elements()) {
            cubes.add(cube(model, element, textures, offsets));
        }

        // A chain of bones, so a display transform can turn about x, then y, then z the way Java
        // does, with the outer bone bound to the hand or head the item is in.
        JsonArray bones = new JsonArray();
        JsonObject root = bone("kiln", null);
        root.addProperty("binding", "c.item_slot == 'head' ? 'head' : q.item_slot_to_bone_name(c.item_slot)");
        bones.add(root);
        bones.add(bone("kiln_x", "kiln"));
        bones.add(bone("kiln_y", "kiln_x"));
        JsonObject inner = bone("kiln_z", "kiln_y");
        inner.add("cubes", cubes);
        bones.add(inner);

        JsonObject description = new JsonObject();
        description.addProperty("identifier", identifier);
        description.addProperty("texture_width", width);
        description.addProperty("texture_height", height);
        description.addProperty("visible_bounds_width", 3);
        description.addProperty("visible_bounds_height", 3);
        description.add("visible_bounds_offset", vector(0, 1, 0));

        JsonObject entry = new JsonObject();
        entry.add("description", description);
        entry.add("bones", bones);
        JsonArray list = new JsonArray();
        list.add(entry);

        JsonObject geometry = new JsonObject();
        geometry.addProperty("format_version", "1.16.0");
        geometry.add("minecraft:geometry", list);
        return Optional.of(new BedrockGeometry(geometry, atlas));
    }

    private static JsonObject cube(final JavaModel model, final ModelElement element, final Map<String, BufferedImage> textures, final Map<String, Integer> offsets) {
        double[] from = element.from();
        double[] to = element.to();
        JsonObject cube = new JsonObject();
        cube.add("origin", vector(8 - to[0], from[1], from[2] - 8));
        cube.add("size", vector(to[0] - from[0], to[1] - from[1], to[2] - from[2]));
        element.rotation().ifPresent(rotation -> {
            double[] origin = rotation.origin();
            cube.add("pivot", vector(8 - origin[0], origin[1], origin[2] - 8));
            double angle = rotation.angle();
            cube.add("rotation", switch (rotation.axis()) {
                case "x" -> vector(-angle, 0, 0);
                case "y" -> vector(0, -angle, 0);
                default -> vector(0, 0, angle);
            });
        });

        JsonObject faces = new JsonObject();
        for (Map.Entry<String, ModelFace> entry : element.faces().entrySet()) {
            String id = textureOf(model, entry.getValue());
            if (id == null) {
                continue;
            }

            BufferedImage texture = textures.get(id);
            double[] uv = entry.getValue().uv();
            double scaleU = texture.getWidth() / 16.0;
            double scaleV = texture.getHeight() / 16.0;
            JsonObject face = new JsonObject();
            face.add("uv", pair(offsets.get(id) + uv[0] * scaleU, uv[1] * scaleV));
            face.add("uv_size", pair((uv[2] - uv[0]) * scaleU, (uv[3] - uv[1]) * scaleV));
            if (entry.getValue().rotation() != 0) {
                face.addProperty("uv_rotation", entry.getValue().rotation());
            }

            faces.add(bedrockFace(entry.getKey()), face);
        }

        cube.add("uv", faces);
        return cube;
    }

    private static JsonObject bone(final String name, final @Nullable String parent) {
        JsonObject bone = new JsonObject();
        bone.addProperty("name", name);
        if (parent != null) {
            bone.addProperty("parent", parent);
        }

        bone.add("pivot", vector(0, 8, 0));
        return bone;
    }

    private static String bedrockFace(final String java) {
        return switch (java) {
            case "east" -> "west";
            case "west" -> "east";
            default -> java;
        };
    }

    private static String textureOf(final JavaModel model, final ModelFace face) {
        String key = face.texture().startsWith("#") ? face.texture().substring(1) : face.texture();
        String id = model.textures().get(key);
        return id == null ? model.textures().get("all") : id;
    }

    private static JsonArray vector(final double x, final double y, final double z) {
        JsonArray array = new JsonArray();
        array.add(round(x));
        array.add(round(y));
        array.add(round(z));
        return array;
    }

    private static JsonArray pair(final double a, final double b) {
        JsonArray array = new JsonArray();
        array.add(round(a));
        array.add(round(b));
        return array;
    }

    private static double round(final double value) {
        return Math.round(value * 10000.0) / 10000.0;
    }
}
