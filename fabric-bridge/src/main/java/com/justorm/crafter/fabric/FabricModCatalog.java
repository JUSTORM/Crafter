package com.justorm.crafter.fabric;

import java.util.Comparator;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;

/**
 * Read-only view of mods that Fabric Loader has actually discovered for this
 * Minecraft process. Fabric owns their lifecycle; Crafter must not create a
 * second class loader for them.
 */
public final class FabricModCatalog {
    public record Entry(String id, String name, String version, String description) {
    }

    private FabricModCatalog() {
    }

    public static List<Entry> loadedMods() {
        return FabricLoader.getInstance().getAllMods().stream()
                .map(FabricModCatalog::toEntry)
                .sorted(Comparator.comparing(Entry::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private static Entry toEntry(ModContainer container) {
        var metadata = container.getMetadata();
        return new Entry(
                metadata.getId(),
                metadata.getName(),
                metadata.getVersion().getFriendlyString(),
                metadata.getDescription());
    }
}
