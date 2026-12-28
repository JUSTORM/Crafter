package com.justorm.crafter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ModListManagerTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void filtersSearchesAndPersistsDisableStateWithoutRemovingJar() throws Exception {
        Path mods = Files.createDirectory(temporaryDirectory.resolve("mods"));
        Path jar = mods.resolve("example.jar");
        createJar(jar);

        ModListManager manager = ModListManager.open(mods);
        assertEquals(1, manager.list("", ModListManager.Filter.TODOS).size());
        assertEquals(1, manager.list("EXAMPLE", ModListManager.Filter.TODOS).size());

        manager.setEnabled("example", false);
        assertFalse(manager.isEnabled("example"));
        assertEquals(1, manager.list("", ModListManager.Filter.DESACTIVADOS).size());
        assertTrue(Files.exists(jar), "Disabling must not delete the player's JAR");

        ModListManager reopened = ModListManager.open(mods);
        assertFalse(reopened.isEnabled("example"));
        reopened.setEnabled("example", true);
        assertEquals(1, reopened.list("", ModListManager.Filter.ACTIVOS).size());
    }

    @Test
    void refusesToToggleUnknownOrNonInstalledMods() throws IOException {
        Path mods = Files.createDirectory(temporaryDirectory.resolve("empty-mods"));
        ModListManager manager = ModListManager.open(mods);

        assertThrows(IllegalArgumentException.class, () -> manager.setEnabled("crafter", false));
    }

    @Test
    void activeCrafterDependentPreventsDisablingItsRequiredModButCanBeDisabledFirst() throws Exception {
        Path mods = Files.createDirectory(temporaryDirectory.resolve("dependency-mods"));
        createJar(mods.resolve("library.jar"), "library", "Library", "");
        createJar(mods.resolve("dependent.jar"), "dependent", "Dependent Mod", "depends=library");

        ModListManager manager = ModListManager.open(mods);
        assertThrows(IllegalArgumentException.class, () -> manager.setEnabled("library", false));

        manager.setEnabled("dependent", false);
        manager.setEnabled("library", false);
        assertFalse(manager.isEnabled("library"));
    }

    private static void createJar(Path path) throws IOException {
        createJar(path, "example", "Example Mod", "");
    }

    private static void createJar(Path path, String id, String name, String extraMetadata) throws IOException {
        try (JarOutputStream jar = new JarOutputStream(Files.newOutputStream(path))) {
            jar.putNextEntry(new JarEntry(ModDiscovery.METADATA_FILE));
            jar.write("""
                    id=%s
                    name=%s
                    version=1.0.0
                    entrypoint=example.Main
                    %s
                    """.formatted(id, name, extraMetadata).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            jar.closeEntry();
        }
    }
}
