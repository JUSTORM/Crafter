package com.justorm.crafter;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.Properties;

/** Metadata declared by a Crafter mod JAR. */
public record ModMetadata(String id, String name, String version, String entrypoint, Path file) {
    public static ModMetadata read(Path jarPath, InputStream input) throws IOException {
        Properties properties = new Properties();
        properties.load(input);

        String id = required(properties, "id");
        String name = required(properties, "name");
        String version = required(properties, "version");
        String entrypoint = required(properties, "entrypoint");

        if (!id.matches("[a-zA-Z0-9_-]+")) {
            throw new IOException("Invalid mod id: " + id);
        }
        if (!entrypoint.matches("[A-Za-z_$][A-Za-z0-9_$]*(\\.[A-Za-z_$][A-Za-z0-9_$]*)*")) {
            throw new IOException("Invalid entrypoint class name: " + entrypoint);
        }
        return new ModMetadata(id, name, version, entrypoint, jarPath);
    }

    private static String required(Properties properties, String key) throws IOException {
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IOException("Missing required metadata field: " + key);
        }
        return value.trim();
    }
}
