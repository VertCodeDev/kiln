package dev.vertcode.kiln.item;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.jspecify.annotations.NullMarked;

/**
 * One cube of a Java model, in Java's model pixels (a block is 0 to 16 on each axis).
 *
 * @param from the cube's lowest corner
 * @param to the cube's highest corner
 * @param faces the faces that are drawn, by direction ({@code north}, {@code up}, ...)
 * @param rotation the cube's rotation, if it has one
 */
@NullMarked
public record ModelElement(double[] from, double[] to, Map<String, ModelFace> faces, Optional<ElementRotation> rotation) {

    private static final String[] DIRECTIONS = {"north", "south", "east", "west", "up", "down"};

    /**
     * @param json one entry of a model's {@code elements}
     * @return the cube
     */
    public static ModelElement parse(final JsonObject json) {
        Map<String, ModelFace> faces = new LinkedHashMap<>();
        double[] from = vector(json.getAsJsonArray("from"));
        double[] to = vector(json.getAsJsonArray("to"));
        if (json.has("faces")) {
            for (Map.Entry<String, JsonElement> face : json.getAsJsonObject("faces").entrySet()) {
                faces.put(face.getKey(), ModelFace.parse(face.getKey(), face.getValue().getAsJsonObject(), from, to));
            }
        }

        Optional<ElementRotation> rotation = Optional.empty();
        if (json.has("rotation")) {
            JsonObject rotate = json.getAsJsonObject("rotation");
            rotation = Optional.of(new ElementRotation(
                vector(rotate.getAsJsonArray("origin")),
                rotate.get("axis").getAsString(),
                rotate.get("angle").getAsDouble()
            ));
        }

        return new ModelElement(from, to, faces, rotation);
    }

    /**
     * @return a full block with every face showing the whole {@code #all} texture, for a vanilla
     *     parent that is not in the pack
     */
    public static ModelElement fullBlock() {
        Map<String, ModelFace> faces = new LinkedHashMap<>();
        for (String direction : DIRECTIONS) {
            faces.put(direction, new ModelFace("#all", new double[] {0, 0, 16, 16}, 0));
        }

        return new ModelElement(new double[] {0, 0, 0}, new double[] {16, 16, 16}, faces, Optional.empty());
    }

    private static double[] vector(final JsonArray array) {
        return new double[] {array.get(0).getAsDouble(), array.get(1).getAsDouble(), array.get(2).getAsDouble()};
    }
}
