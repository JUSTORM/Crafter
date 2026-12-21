package com.justorm.crafter.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.justorm.crafter.ModDiscovery;
import com.justorm.crafter.ModListManager;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CrafterModListScreenTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void exposesSpanishLabelsAndPlayerOnlyToggleAction() throws Exception {
        Path mods = Files.createDirectory(temporaryDirectory.resolve("mods"));
        try (JarOutputStream jar = new JarOutputStream(Files.newOutputStream(mods.resolve("player.jar")))) {
            jar.putNextEntry(new JarEntry(ModDiscovery.METADATA_FILE));
            jar.write("""
                    id=player_mod
                    name=Mod del jugador
                    version=1.0
                    entrypoint=player.Main
                    """.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            jar.closeEntry();
        }

        CrafterModListScreen screen = new CrafterModListScreen(ModListManager.open(mods));
        assertEquals("Lista de mods", CrafterModListScreen.TITLE);
        assertEquals("Buscar mods...", CrafterModListScreen.SEARCH_PLACEHOLDER);
        assertEquals(1, screen.visibleMods().size());
        assertEquals("Desactivar", screen.selectedActionLabel());

        screen.select("player_mod");
        assertEquals("Desactivar", screen.selectedActionLabel());
        screen.toggleSelected();
        assertEquals("Activar", screen.selectedActionLabel());
        assertFalse(screen.visibleMods().getFirst().enabled());

        screen.setFilter(CrafterModListScreen.Filter.DESACTIVADOS);
        assertEquals(1, screen.visibleMods().size());
        screen.setSearch("no existe");
        assertTrue(screen.visibleMods().isEmpty());
    }
}
