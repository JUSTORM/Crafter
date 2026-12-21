package com.justorm.crafter;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.jar.JarFile;

/** Finds JAR files that declare Crafter mod metadata. */
public final class ModDiscovery {
    public static final String METADATA_FILE = "crafter.mod.properties";

    private ModDiscovery() {
    }

    public static List<ModMetadata> discover(Path modsDirectory) throws IOException {
        Files.createDirectories(modsDirectory);
        List<ModMetadata> discovered = new ArrayList<>();

        try (var paths = Files.list(modsDirectory)) {
            for (Path path : paths
                    .filter(Files::isRegularFile)
                    .filter(file -> file.getFileName().toString().toLowerCase().endsWith(".jar"))
                    .sorted(Comparator.comparing(file -> file.getFileName().toString().toLowerCase()))
                    .toList()) {
                try (JarFile jar = new JarFile(path.toFile())) {
                    var metadataEntry = jar.getJarEntry(METADATA_FILE);
                    if (metadataEntry == null) {
                        System.out.println("[Crafter] Skipped " + path.getFileName()
                                + ": missing " + METADATA_FILE);
                        continue;
                    }
                    try (var input = jar.getInputStream(metadataEntry)) {
                        discovered.add(ModMetadata.read(path, input));
                    } catch (IOException exception) {
                        System.err.println("[Crafter] Invalid mod " + path.getFileName()
                                + ": " + exception.getMessage());
                    }
                } catch (IOException exception) {
                    System.err.println("[Crafter] Could not read " + path.getFileName()
                            + ": " + exception.getMessage());
                }
            }
        }
        return List.copyOf(discovered);
    }
}
