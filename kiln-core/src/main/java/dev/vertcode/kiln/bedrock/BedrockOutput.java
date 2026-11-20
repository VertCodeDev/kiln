package dev.vertcode.kiln.bedrock;

import java.util.Map;
import java.util.Optional;

import org.jspecify.annotations.NullMarked;

/**
 * What the Bedrock side of a build makes: the pack's files, and the two files that go next to it.
 *
 * @param files the Bedrock pack's files by path
 * @param mappings the Geyser item mappings, when the pack has custom items
 * @param menus the {@code menus.json} Kiln's Paper plugin reads, when {@code kiln.yml} has menus
 */
@NullMarked
public record BedrockOutput(Map<String, byte[]> files, Optional<byte[]> mappings, Optional<byte[]> menus) {
}
