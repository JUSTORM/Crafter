package com.justorm.crafter;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/** Metadata declared by a Crafter mod JAR. */
public record ModMetadata(
        String id, String name, String version, String entrypoint, Path file, List<String> depends) {
    public ModMetadata {
        depends = List.copyOf(depends);
    }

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

        List<String> depends = parseDependencies(id, properties.getProperty("depends", ""));
        return new ModMetadata(id, name, version, entrypoint, jarPath, depends);
    }

    private static List<String> parseDependencies(String modId, String raw) throws IOException {
        if (raw.isBlank()) {
            return List.of();
        }

        List<String> dependencies = new ArrayList<>();
        for (String item : raw.split(",")) {
            String dependency = item.trim();
            if (dependency.isEmpty() || !dependency.matches("[a-zA-Z0-9_-]+")) {
                throw new IOException("Invalid dependency ID in mod " + modId + ": " + item);
            }
            if (dependency.equals(modId)) {
                throw new IOException("Mod " + modId + " cannot depend on itself");
            }
            if (dependencies.contains(dependency)) {
                throw new IOException("Duplicate dependency '" + dependency + "' in mod " + modId);
            }
            dependencies.add(dependency);
        }
        return List.copyOf(dependencies);
    }

    private static String required(Properties properties, String key) throws IOException {
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IOException("Missing required metadata field: " + key);
        }
        return value.trim();
    }
}
