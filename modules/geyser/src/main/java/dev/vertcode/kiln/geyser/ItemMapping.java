package dev.vertcode.kiln.geyser;

import org.geysermc.geyser.api.item.custom.v2.CustomItemDefinition;
import org.jspecify.annotations.NullMarked;

/**
 * One custom item definition and the Java item it is for.
 *
 * @param javaItem the Java item, {@code minecraft:paper}
 * @param definition what Geyser registers
 */
@NullMarked
public record ItemMapping(String javaItem, CustomItemDefinition definition) {
}
