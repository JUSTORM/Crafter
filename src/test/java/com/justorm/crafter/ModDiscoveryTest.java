package com.justorm.crafter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ModDiscoveryTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void discoversValidCrafterModJar() throws IOException {
        Path mods = Files.createDirectory(temporaryDirectory.resolve("mods"));
        createJar(mods.resolve("example.jar"), """
                id=example
                name=Example Mod
                version=1.2.3
                entrypoint=example.ExampleMod
                """);

        List<ModMetadata> discovered = ModDiscovery.discover(mods);

        assertEquals(1, discovered.size());
        assertEquals("example", discovered.getFirst().id());
        assertEquals("Example Mod", discovered.getFirst().name());
        assertEquals("1.2.3", discovered.getFirst().version());
        assertEquals("example.ExampleMod", discovered.getFirst().entrypoint());
        assertTrue(discovered.getFirst().depends().isEmpty());
    }

    @Test
    void readsCommaSeparatedDependencies() throws IOException {
        Path mods = Files.createDirectory(temporaryDirectory.resolve("dependencies"));
        createJar(mods.resolve("example.jar"), """
                id=example
                name=Example Mod
                version=1.2.3
                entrypoint=example.ExampleMod
                depends= core, library-api
                """);

        List<ModMetadata> discovered = ModDiscovery.discover(mods);

        assertEquals(List.of("core", "library-api"), discovered.getFirst().depends());
    }

    @Test
    void skipsModWithInvalidDependencyId() throws IOException {
        Path mods = Files.createDirectory(temporaryDirectory.resolve("invalid-dependency"));
        createJar(mods.resolve("example.jar"), """
                id=example
                name=Example Mod
                version=1.2.3
                entrypoint=example.ExampleMod
                depends=valid, not valid
                """);

        assertTrue(ModDiscovery.discover(mods).isEmpty());
    }

    @Test
    void skipsModThatDependsOnItself() throws IOException {
        Path mods = Files.createDirectory(temporaryDirectory.resolve("self-dependency"));
        createJar(mods.resolve("example.jar"), """
                id=example
                name=Example Mod
                version=1.2.3
                entrypoint=example.ExampleMod
                depends=example
                """);

        assertTrue(ModDiscovery.discover(mods).isEmpty());
    }

    @Test
    void ignoresJarWithoutCrafterMetadata() throws IOException {
        Path mods = Files.createDirectory(temporaryDirectory.resolve("other"));
        createJar(mods.resolve("other-loader-mod.jar"), null);

        assertTrue(ModDiscovery.discover(mods).isEmpty());
    }

    @Test
    void skipsJarWithInvalidMetadataAndContinuesScanning() throws IOException {
        Path mods = Files.createDirectory(temporaryDirectory.resolve("invalid"));
        createJar(mods.resolve("a-invalid.jar"), "id=bad id\nname=Broken\nversion=1\nentrypoint=broken.Main\n");
        createJar(mods.resolve("b-valid.jar"), "id=good\nname=Good\nversion=1\nentrypoint=good.Main\n");

        List<ModMetadata> discovered = ModDiscovery.discover(mods);

        assertEquals(1, discovered.size());
        assertEquals("good", discovered.getFirst().id());
    }

    @Test
    void skipsJarWithInvalidEntrypointClassName() throws IOException {
        Path mods = Files.createDirectory(temporaryDirectory.resolve("invalid-entrypoint"));
        createJar(mods.resolve("invalid-entrypoint.jar"),
                "id=broken\nname=Broken\nversion=1\nentrypoint=not a class name\n");

        assertTrue(ModDiscovery.discover(mods).isEmpty());
    }

    @Test
    void createsMissingModsDirectory() throws IOException {
        Path mods = temporaryDirectory.resolve("not-created-yet");

        assertTrue(ModDiscovery.discover(mods).isEmpty());
        assertTrue(Files.isDirectory(mods));
    }

    private static void createJar(Path path, String metadata) throws IOException {
        try (JarOutputStream jar = new JarOutputStream(Files.newOutputStream(path))) {
            if (metadata != null) {
                jar.putNextEntry(new JarEntry(ModDiscovery.METADATA_FILE));
                jar.write(metadata.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                jar.closeEntry();
            }
        }
    }
}
