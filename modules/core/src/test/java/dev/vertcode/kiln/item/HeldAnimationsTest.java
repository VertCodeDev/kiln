package dev.vertcode.kiln.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

class HeldAnimationsTest {

    @Test
    void mirrorsJavasDisplayOntoTheBoneChain() {
        DisplayTransform hand = new DisplayTransform(Optional.of(new double[] {75, 45, 10}), Optional.of(new double[] {1, 2.5, 3}), Optional.empty());
        JavaModel model = new JavaModel("test:block/crate", Map.of(), List.of(), false, false, Map.of("thirdperson_righthand", hand));

        JsonObject animations = HeldAnimations.build("animation.kiln.crate", model).getAsJsonObject("animations");
        JsonObject bones = animations.getAsJsonObject("animation.kiln.crate.third_main").getAsJsonObject("bones");

        assertEquals(-75, bones.getAsJsonObject("kiln_x").getAsJsonArray("rotation").get(0).getAsDouble());
        assertEquals(-1, bones.getAsJsonObject("kiln_x").getAsJsonArray("position").get(0).getAsDouble());
        assertEquals(-45, bones.getAsJsonObject("kiln_y").getAsJsonArray("rotation").get(1).getAsDouble());
        assertEquals(10, bones.getAsJsonObject("kiln_z").getAsJsonArray("rotation").get(2).getAsDouble());
        JsonObject off = animations.getAsJsonObject("animation.kiln.crate.third_off").getAsJsonObject("bones");
        assertFalse(off.has("kiln_y"));
    }
}
