package dev.vertcode.kiln.item;

import java.util.Optional;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * Places a 3D item in the hand and on the head the way its Java model's {@code display} block
 * does, as Bedrock attachable animations: one per context, each turning, moving and scaling the
 * chain of bones {@link BedrockGeometry} makes.
 * <p>
 * The outer bone's offsets bring Bedrock's hand and head to where Java holds an item, and the axis
 * rules follow from Bedrock mirroring Java's x axis. They are the values the open source
 * java2bedrock converter measured in game (no code is taken from it): third person
 * {@code [90, 0, 0]} at {@code [0, 13, -3]}, first person {@code [90, 60, -40]} at
 * {@code [4, 10, 4]} scaled 1.5, and the head at {@code [0, 19.9, 0]} with Java's head display scaled
 * by 0.625.
 */
@NullMarked
public final class HeldAnimations {

    private static final double HEAD_SCALE = 0.625;

    private HeldAnimations() {
    }

    /**
     * @param prefix the animations' id prefix, {@code animation.kiln.demo_gem}
     * @param model the model
     * @return the animation file
     */
    public static JsonObject build(final String prefix, final JavaModel model) {
        JsonObject animations = new JsonObject();
        animations.add(prefix + ".third_main", hand(model.display().get("thirdperson_righthand"), false, true));
        animations.add(prefix + ".third_off", hand(model.display().get("thirdperson_lefthand"), false, false));
        animations.add(prefix + ".first_main", hand(model.display().get("firstperson_righthand"), true, true));
        animations.add(prefix + ".first_off", hand(model.display().get("firstperson_lefthand"), true, false));
        animations.add(prefix + ".head", head(model.display().get("head")));
        animations.add(prefix + ".hidden", hidden());

        JsonObject file = new JsonObject();
        file.addProperty("format_version", "1.8.0");
        file.add("animations", animations);
        return file;
    }

    /**
     * @param prefix the animations' id prefix
     * @return the attachable's {@code scripts} and {@code animations}, to merge into its description
     */
    public static JsonObject[] attachableParts(final String prefix) {
        JsonArray preAnimation = new JsonArray();
        preAnimation.add("v.main_hand = c.item_slot == 'main_hand';");
        preAnimation.add("v.off_hand = c.item_slot == 'off_hand';");
        preAnimation.add("v.head = c.item_slot == 'head';");

        JsonArray animate = new JsonArray();
        animate.add(when("third_main", "v.main_hand && !c.is_first_person"));
        animate.add(when("third_off", "v.off_hand && !c.is_first_person"));
        animate.add(when("first_main", "v.main_hand && c.is_first_person"));
        animate.add(when("first_off", "v.off_hand && c.is_first_person"));
        animate.add(when("head", "v.head && !c.is_first_person"));
        animate.add(when("hidden", "v.head && c.is_first_person"));

        JsonObject scripts = new JsonObject();
        scripts.add("pre_animation", preAnimation);
        scripts.add("animate", animate);

        JsonObject animations = new JsonObject();
        for (String name : new String[] {"third_main", "third_off", "first_main", "first_off", "head", "hidden"}) {
            animations.addProperty(name, prefix + "." + name);
        }

        return new JsonObject[] {scripts, animations};
    }

    private static JsonObject hand(final @Nullable DisplayTransform display, final boolean firstPerson, final boolean main) {
        JsonObject root = new JsonObject();
        if (firstPerson) {
            root.add("rotation", vector(90, 60, -40));
            root.add("position", vector(4, 10, 4));
            root.addProperty("scale", 1.5);
        } else {
            root.add("rotation", vector(90, 0, 0));
            root.add("position", vector(0, 13, -3));
        }

        JsonObject bones = new JsonObject();
        bones.add("kiln", root);
        Optional<DisplayTransform> transform = Optional.ofNullable(display);
        JsonObject x = new JsonObject();
        transform.flatMap(DisplayTransform::rotation).ifPresentOrElse(
            rotation -> x.add("rotation", vector(-rotation[0], 0, 0)),
            () -> {
                if (firstPerson) {
                    x.add("rotation", vector(0.1, 0.1, 0.1));
                }
            });
        transform.flatMap(DisplayTransform::translation).ifPresent(move -> {
            double sideways = main ? -move[0] : move[0];
            double forward = firstPerson ? -move[2] : move[2];
            x.add("position", vector(sideways, move[1], forward));
        });
        transform.flatMap(DisplayTransform::scale).ifPresent(scale -> x.add("scale", vector(scale[0], scale[1], scale[2])));
        bones.add("kiln_x", x);
        rotations(transform, bones);
        return animation(bones);
    }

    private static JsonObject head(final @Nullable DisplayTransform display) {
        JsonObject root = new JsonObject();
        root.add("position", vector(0, 19.9, 0));
        JsonObject bones = new JsonObject();
        bones.add("kiln", root);

        Optional<DisplayTransform> transform = Optional.ofNullable(display);
        JsonObject x = new JsonObject();
        transform.flatMap(DisplayTransform::rotation).ifPresent(rotation -> x.add("rotation", vector(-rotation[0], 0, 0)));
        transform.flatMap(DisplayTransform::translation).ifPresent(move ->
            x.add("position", vector(-move[0] * HEAD_SCALE, move[1] * HEAD_SCALE, move[2] * HEAD_SCALE)));
        Optional<double[]> scale = transform.flatMap(DisplayTransform::scale);
        if (scale.isPresent()) {
            x.add("scale", vector(scale.get()[0] * HEAD_SCALE, scale.get()[1] * HEAD_SCALE, scale.get()[2] * HEAD_SCALE));
        } else {
            x.addProperty("scale", HEAD_SCALE);
        }

        bones.add("kiln_x", x);
        rotations(transform, bones);
        return animation(bones);
    }

    private static void rotations(final Optional<DisplayTransform> transform, final JsonObject bones) {
        transform.flatMap(DisplayTransform::rotation).ifPresent(rotation -> {
            JsonObject y = new JsonObject();
            y.add("rotation", vector(0, -rotation[1], 0));
            bones.add("kiln_y", y);
            JsonObject z = new JsonObject();
            z.add("rotation", vector(0, 0, rotation[2]));
            bones.add("kiln_z", z);
        });
    }

    private static JsonObject hidden() {
        JsonObject root = new JsonObject();
        root.addProperty("scale", 0);
        JsonObject bones = new JsonObject();
        bones.add("kiln", root);
        JsonObject animation = animation(bones);
        animation.addProperty("override_previous_animation", true);
        return animation;
    }

    private static JsonObject animation(final JsonObject bones) {
        JsonObject animation = new JsonObject();
        animation.addProperty("loop", true);
        animation.add("bones", bones);
        return animation;
    }

    private static JsonObject when(final String name, final String condition) {
        JsonObject entry = new JsonObject();
        entry.addProperty(name, condition);
        return entry;
    }

    private static JsonArray vector(final double x, final double y, final double z) {
        JsonArray array = new JsonArray();
        array.add(x);
        array.add(y);
        array.add(z);
        return array;
    }
}
