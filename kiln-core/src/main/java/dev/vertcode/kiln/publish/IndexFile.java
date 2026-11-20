package dev.vertcode.kiln.publish;

import java.util.Optional;

import com.google.gson.JsonObject;
import org.jspecify.annotations.NullMarked;

/**
 * One file an index entry points at.
 *
 * @param file its path relative to the index
 * @param sha1 its SHA-1
 * @param uuid the id a Bedrock pack is known by, empty for a Java zip
 */
@NullMarked
public record IndexFile(String file, String sha1, Optional<String> uuid) {

    /**
     * @return the file as the index writes it
     */
    public JsonObject json() {
        JsonObject json = new JsonObject();
        json.addProperty("file", this.file);
        json.addProperty("sha1", this.sha1);
        this.uuid.ifPresent(id -> json.addProperty("uuid", id));
        return json;
    }
}
