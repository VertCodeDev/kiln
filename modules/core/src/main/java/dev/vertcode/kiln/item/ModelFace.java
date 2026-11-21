package dev.vertcode.kiln.item;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.jspecify.annotations.NullMarked;

/**
 * One face of a cube: the texture key it uses and the part of that texture it shows.
 *
 * @param texture the texture key, {@code #side}
 * @param uv the part of the texture, in model pixels: {@code u1, v1, u2, v2}
 * @param rotation the face texture's rotation in degrees: 0, 90, 180 or 270
 */
@NullMarked
public record ModelFace(String texture, double[] uv, int rotation) {

    /**
     * @param direction the face's direction
     * @param json the face's entry
     * @param from the cube's lowest corner, for a face without its own {@code uv}
     * @param to the cube's highest corner
     * @return the face
     */
    public static ModelFace parse(final String direction, final JsonObject json, final double[] from, final double[] to) {
        double[] uv;
        if (json.has("uv")) {
            JsonArray array = json.getAsJsonArray("uv");
            uv = new double[] {array.get(0).getAsDouble(), array.get(1).getAsDouble(), array.get(2).getAsDouble(), array.get(3).getAsDouble()};
        } else {
            uv = defaultUv(direction, from, to);
        }

        int rotation = json.has("rotation") ? json.get("rotation").getAsInt() : 0;
        return new ModelFace(json.get("texture").getAsString(), uv, rotation);
    }

    /**
     * What Java uses when a face names no {@code uv}: the part of the texture the face covers.
     */
    private static double[] defaultUv(final String direction, final double[] from, final double[] to) {
        return switch (direction) {
            case "up", "down" -> new double[] {from[0], from[2], to[0], to[2]};
            case "north", "south" -> new double[] {from[0], 16 - to[1], to[0], 16 - from[1]};
            default -> new double[] {from[2], 16 - to[1], to[2], 16 - from[1]};
        };
    }
}
