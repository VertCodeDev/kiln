package dev.vertcode.kiln.item;

import org.jspecify.annotations.NullMarked;

/**
 * A cube's rotation in a Java model: one axis, one angle.
 *
 * @param origin the point it turns around, in model pixels
 * @param axis {@code x}, {@code y} or {@code z}
 * @param angle the angle in degrees
 */
@NullMarked
public record ElementRotation(double[] origin, String axis, double angle) {
}
