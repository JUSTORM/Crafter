package com.justorm.crafter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.jar.JarFile;

/**
 * Manages Fabric mods without trying to unload classes from a running game.
 * Crafter builds a dedicated Fabric mods directory before Knot starts, so
 * changes made in the UI take effect safely on the next launch.
 */
public final class FabricModActivationManager {
    public record Entry(String id, String name, String version, String fileName,
            boolean enabled, boolean canToggle, List<String> depends) {
        public Entry {
            depends = List.copyOf(depends);
        }
    }

    private static final Pattern ID = Pattern.compile("\\\"id\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"");
    private static final Pattern NAME = Pattern.compile("\\\"name\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"");
    private static final Pattern VERSION = Pattern.compile("\\\"version\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"");
    private static final Pattern DEPENDS = Pattern.compile("\\\"depends\\\"\\s*:\\s*\\{([^}]*)\\}");
    private static final Pattern DEPENDENCY_ID = Pattern.compile("\\\"([^\\\"]+)\\\"\\s*:");
    private static final Set<String> PROTECTED_IDS = Set.of(
            "minecraft", "java", "fabricloader", "fabric-api", "crafter_fabric_bridge");

    private final Path gameDirectory;
    private final Path sourceModsDirectory;
    private final Path stateFile;
    private final Set<String> disabledIds;

    private FabricModActivationManager(Path gameDirectory, Set<String> disabledIds) {
        this.gameDirectory = gameDirectory.toAbsolutePath().normalize();
        this.sourceModsDirectory = this.gameDirectory.resolve("mods");
        this.stateFile = this.gameDirectory.resolve(".crafter").resolve("fabric-disabled-mods.txt");
        this.disabledIds = new HashSet<>(disabledIds);
    }

    public static FabricModActivationManager open(Path gameDirectory) throws IOException {
        Path normalized = gameDirectory.toAbsolutePath().normalize();
        Path state = normalized.resolve(".crafter").resolve("fabric-disabled-mods.txt");
        Set<String> disabled = Files.isRegularFile(state)
                ? new HashSet<>(Files.readAllLines(state, StandardCharsets.UTF_8))
                : new HashSet<>();
        disabled.removeIf(String::isBlank);
        return new FabricModActivationManager(normalized, disabled);
    }

    public synchronized List<Entry> list(String search, ModListManager.Filter filter) throws IOException {
        String query = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        List<Entry> entries = new ArrayList<>();
        if (!Files.isDirectory(sourceModsDirectory)) {
            return entries;
        }
        try (var files = Files.list(sourceModsDirectory)) {
            for (Path file : files.filter(path -> Files.isRegularFile(path)
                    && path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar")).toList()) {
                Entry entry = readEntry(file, disabledIds);
                if (entry == null) {
                    continue;
                }
                if (filter == ModListManager.Filter.ACTIVOS && !entry.enabled()
                        || filter == ModListManager.Filter.DESACTIVADOS && entry.enabled()) {
                    continue;
                }
                if (!query.isEmpty() && !entry.name().toLowerCase(Locale.ROOT).contains(query)
                        && !entry.id().toLowerCase(Locale.ROOT).contains(query)) {
                    continue;
                }
                entries.add(entry);
            }
        }
        entries.sort(Comparator.comparing(Entry::name, String.CASE_INSENSITIVE_ORDER));
        return List.copyOf(entries);
    }

    public synchronized void setEnabled(String modId, boolean enabled) throws IOException {
        Entry entry = list("", ModListManager.Filter.TODOS).stream()
                .filter(candidate -> candidate.id().equals(modId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No se encontró el mod Fabric: " + modId));
        if (!entry.canToggle()) {
            throw new IllegalArgumentException("Este componente es necesario para que Crafter funcione.");
        }
        if (!enabled) {
            List<String> dependents = list("", ModListManager.Filter.ACTIVOS).stream()
                    .filter(other -> !other.id().equals(modId) && other.depends().contains(modId))
                    .map(Entry::name)
                    .sorted(String.CASE_INSENSITIVE_ORDER)
                    .toList();
            if (!dependents.isEmpty()) {
                throw new IllegalArgumentException("No puedes desactivar " + entry.name()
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

    /**
     * Prepares the exact set of Fabric JARs for the next loader startup.
     * The player's original .minecraft/mods files are never moved or deleted.
     */
    public static Path prepareForLaunch(Path gameDirectory, Logger logger) throws IOException {
        FabricModActivationManager manager = open(gameDirectory);
        Path runtimeDirectory = gameDirectory.toAbsolutePath().normalize()
                .resolve(".crafter").resolve("runtime-mods");
        Files.createDirectories(runtimeDirectory);
        try (var existing = Files.list(runtimeDirectory)) {
            for (Path path : existing.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar"))
                    .toList()) {
                Files.deleteIfExists(path);
            }
        }

        List<Entry> entries = manager.list("", ModListManager.Filter.TODOS);
        Set<String> enabledFiles = new HashSet<>();
        for (Entry entry : entries) {
            if (entry.enabled()) {
                enabledFiles.add(entry.fileName());
            }
        }
        if (Files.isDirectory(manager.sourceModsDirectory)) {
            try (var files = Files.list(manager.sourceModsDirectory)) {
                for (Path source : files.filter(Files::isRegularFile)
                        .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar"))
                        .toList()) {
                    Entry entry = readEntry(source, manager.disabledIds);
                    // Keep non-Fabric JARs out of Fabric's scan. Copy every valid Fabric mod
                    // unless its ID is explicitly disabled in Crafter's list.
                    if (entry != null && enabledFiles.contains(entry.fileName())) {
                        Files.copy(source, runtimeDirectory.resolve(source.getFileName()),
                                StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
        }
        System.setProperty("fabric.modsFolder", runtimeDirectory.toString());
        logger.info("Crafter prepared " + enabledFiles.size() + " enabled Fabric mod(s) in "
                + runtimeDirectory + ". Disabled mods remain untouched in the original mods folder.");
        return runtimeDirectory;
    }

    private static Entry readEntry(Path jarPath, Set<String> disabledIds) {
        try (JarFile jar = new JarFile(jarPath.toFile())) {
            var metadata = jar.getJarEntry("fabric.mod.json");
            if (metadata == null) {
                return null;
            }
            String json;
            try (var input = jar.getInputStream(metadata)) {
                json = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            }
            String id = capture(ID, json);
            if (id == null || id.isBlank()) {
                return null;
            }
            String name = capture(NAME, json);
            String version = capture(VERSION, json);
            boolean canToggle = !PROTECTED_IDS.contains(id);
            List<String> depends = new ArrayList<>();
            Matcher dependsMatcher = DEPENDS.matcher(json);
            if (dependsMatcher.find()) {
                Matcher dependencyMatcher = DEPENDENCY_ID.matcher(dependsMatcher.group(1));
                while (dependencyMatcher.find()) {
                    depends.add(dependencyMatcher.group(1));
                }
            }
            return new Entry(id, name == null ? id : name, version == null ? "?" : version,
                    jarPath.getFileName().toString(), !disabledIds.contains(id), canToggle, depends);
        } catch (IOException | RuntimeException ignored) {
            return null;
        }
    }

    private static String capture(Pattern pattern, String json) {
        Matcher matcher = pattern.matcher(json);
        return matcher.find() ? matcher.group(1) : null;
    }

    private void persist() throws IOException {
        Files.createDirectories(stateFile.getParent());
        List<String> sorted = disabledIds.stream().sorted().toList();
        Path temporary = stateFile.resolveSibling(stateFile.getFileName() + ".tmp");
        Files.write(temporary, sorted, StandardCharsets.UTF_8);
        try {
            Files.move(temporary, stateFile, StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException unsupportedAtomicMove) {
            Files.move(temporary, stateFile, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
