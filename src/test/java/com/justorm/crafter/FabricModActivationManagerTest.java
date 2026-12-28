package com.justorm.crafter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FabricModActivationManagerTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void disablingFabricModExcludesItFromRuntimeSetWithoutDeletingOriginalJar() throws Exception {
        Path mods = Files.createDirectory(temporaryDirectory.resolve("mods"));
        Path exampleJar = mods.resolve("example.jar");
        Path fabricApiJar = mods.resolve("fabric-api.jar");
        createFabricJar(exampleJar, "example", "Example Mod", "1.0.0");
        createFabricJar(fabricApiJar, "fabric-api", "Fabric API", "0.170.0");

        FabricModActivationManager manager = FabricModActivationManager.open(temporaryDirectory);
        assertEquals(2, manager.list("", ModListManager.Filter.TODOS).size());
        manager.setEnabled("example", false);

        Path runtimeMods = FabricModActivationManager.prepareForLaunch(
                temporaryDirectory, Logger.getLogger("CrafterTest"));

        assertFalse(Files.exists(runtimeMods.resolve("example.jar")));
        assertTrue(Files.exists(runtimeMods.resolve("fabric-api.jar")));
        assertTrue(Files.exists(exampleJar), "Crafter must preserve the player's original JAR");
        assertEquals(runtimeMods.toString(), System.getProperty("fabric.modsFolder"));
        assertEquals(1, FabricModActivationManager.open(temporaryDirectory)
                .list("", ModListManager.Filter.DESACTIVADOS).size());
    }

    @Test
    void reEnablingFabricModRestoresItToRuntimeOnNextPreparation() throws Exception {
        Path mods = Files.createDirectory(temporaryDirectory.resolve("mods"));
        Path exampleJar = mods.resolve("example.jar");
        Path unrelatedJar = mods.resolve("not-a-fabric-mod.jar");
        createFabricJar(exampleJar, "example", "Example Mod", "1.0.0");
        Files.writeString(unrelatedJar, "not a Fabric mod");

        FabricModActivationManager manager = FabricModActivationManager.open(temporaryDirectory);
        manager.setEnabled("example", false);
        Path runtimeMods = FabricModActivationManager.prepareForLaunch(
                temporaryDirectory, Logger.getLogger("CrafterTest"));
        assertFalse(Files.exists(runtimeMods.resolve("example.jar")));
        assertFalse(Files.exists(runtimeMods.resolve("not-a-fabric-mod.jar")));

        manager.setEnabled("example", true);
        runtimeMods = FabricModActivationManager.prepareForLaunch(
                temporaryDirectory, Logger.getLogger("CrafterTest"));

        assertTrue(Files.exists(runtimeMods.resolve("example.jar")));
        assertTrue(Files.exists(exampleJar), "The original JAR must stay in the user's mods folder");
        assertTrue(Files.exists(unrelatedJar), "Unrecognized JARs must not be changed");
        assertEquals(1, FabricModActivationManager.open(temporaryDirectory)
                .list("", ModListManager.Filter.ACTIVOS).size());
    }

    @Test
    void requiredCrafterBridgeCannotBeDisabled() throws Exception {
        Path mods = Files.createDirectory(temporaryDirectory.resolve("mods"));
        createFabricJar(mods.resolve("bridge.jar"), "crafter_fabric_bridge", "Crafter Bridge", "0.2.0");

        FabricModActivationManager manager = FabricModActivationManager.open(temporaryDirectory);
        assertThrows(IllegalArgumentException.class,
                () -> manager.setEnabled("crafter_fabric_bridge", false));
    }

    private static void createFabricJar(Path path, String id, String name, String version)
            throws Exception {
        try (JarOutputStream jar = new JarOutputStream(Files.newOutputStream(path))) {
            jar.putNextEntry(new JarEntry("fabric.mod.json"));
            String metadata = """
                    {
                      "schemaVersion": 1,
                      "id": "%s",
                      "version": "%s",
                      "name": "%s"
                    }
                    """.formatted(id, version, name);
            jar.write(metadata.getBytes(StandardCharsets.UTF_8));
            jar.closeEntry();
        }
    }
}
