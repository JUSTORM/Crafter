package com.justorm.crafter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Persistent model behind Crafter's mod list.
 * Every entry discovered inside the player's mods directory is player-managed.
 * Disabling a mod records its ID; it never deletes or moves the JAR.
 */
public final class ModListManager {
    public enum Filter {
        TODOS,
        ACTIVOS,
        DESACTIVADOS
    }

    public record Entry(ModMetadata metadata, boolean enabled, boolean playerManaged) {
    }

    private static final String DISABLED_FILE = ".crafter-disabled-mods";
    private final Path modsDirectory;
    private final Path disabledFile;
    private final List<ModMetadata> discovered;
    private final Set<String> disabledIds;

    private ModListManager(Path modsDirectory, List<ModMetadata> discovered, Set<String> disabledIds) {
        this.modsDirectory = modsDirectory;
        this.disabledFile = modsDirectory.resolve(DISABLED_FILE);
        this.discovered = List.copyOf(discovered);
        this.disabledIds = new HashSet<>(disabledIds);
    }

    public static ModListManager open(Path modsDirectory) throws IOException {
        Files.createDirectories(modsDirectory);
        Path stateFile = modsDirectory.resolve(DISABLED_FILE);
        Set<String> disabled = Files.isRegularFile(stateFile)
                ? new HashSet<>(Files.readAllLines(stateFile, StandardCharsets.UTF_8))
                : new HashSet<>();
        disabled.removeIf(String::isBlank);
        return new ModListManager(modsDirectory, ModDiscovery.discover(modsDirectory), disabled);
    }

    public synchronized List<Entry> list(String search, Filter filter) {
        String query = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        return discovered.stream()
                .map(metadata -> new Entry(metadata, !disabledIds.contains(metadata.id()), true))
                .filter(entry -> switch (filter) {
                    case TODOS -> true;
                    case ACTIVOS -> entry.enabled();
                    case DESACTIVADOS -> !entry.enabled();
                })
                .filter(entry -> query.isEmpty()
                        || entry.metadata().name().toLowerCase(Locale.ROOT).contains(query)
                        || entry.metadata().id().toLowerCase(Locale.ROOT).contains(query))
                .toList();
    }

    /**
     * Enables or disables a mod installed by the player. The JAR is never removed.
     * The new state is persisted for the next Crafter launch.
     */
    public synchronized void setEnabled(String modId, boolean enabled) throws IOException {
        boolean exists = discovered.stream().anyMatch(mod -> mod.id().equals(modId));
        if (!exists) {
            throw new IllegalArgumentException("No existe un mod instalado por el jugador con ID: " + modId);
        }
        if (!enabled) {
            List<String> dependents = discovered.stream()
                    .filter(mod -> !mod.id().equals(modId))
                    .filter(mod -> !disabledIds.contains(mod.id()))
                    .filter(mod -> mod.depends().contains(modId))
                    .map(ModMetadata::name)
                    .sorted(String.CASE_INSENSITIVE_ORDER)
                    .toList();
            if (!dependents.isEmpty()) {
                throw new IllegalArgumentException("No puedes desactivar " + modId
                        + " porque " + String.join(", ", dependents)
                        + " necesita este mod. Desactiva primero el mod dependiente.");
            }
        }
        if (enabled) {
            disabledIds.remove(modId);
        } else {
            disabledIds.add(modId);
        }
        persist();
    }

    public synchronized boolean isEnabled(String modId) {
        return discovered.stream().anyMatch(mod -> mod.id().equals(modId))
                && !disabledIds.contains(modId);
    }

    public Path modsDirectory() {
        return modsDirectory;
    }

    private void persist() throws IOException {
        List<String> sorted = disabledIds.stream().sorted(Comparator.naturalOrder()).toList();
        Files.write(disabledFile, sorted, StandardCharsets.UTF_8);
    }
}
