package dev.vertcode.kiln.item;

import java.util.Optional;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.jspecify.annotations.NullMarked;

/**
 * One entry of a Java model's {@code display} block: how the model is turned, moved and scaled in
 * one place, such as the right hand in third person. Each part is empty when the model leaves it
 * out.
 *
 * @param rotation degrees about x, y and z
 * @param translation model pixels along x, y and z
 * @param scale the scale along x, y and z
 */
@NullMarked
public record DisplayTransform(Optional<double[]> rotation, Optional<double[]> translation, Optional<double[]> scale) {

    /**
     * @param json one context of a model's {@code display}
     * @return the transform
     */
    public static DisplayTransform parse(final JsonObject json) {
        return new DisplayTransform(vector(json, "rotation"), vector(json, "translation"), vector(json, "scale"));
    }

    private static Optional<double[]> vector(final JsonObject json, final String key) {
        if (!json.has(key) || !json.get(key).isJsonArray()) {
            return Optional.empty();
        }

        JsonArray array = json.getAsJsonArray(key);
        return Optional.of(new double[] {array.get(0).getAsDouble(), array.get(1).getAsDouble(), array.get(2).getAsDouble()});
    }
}
