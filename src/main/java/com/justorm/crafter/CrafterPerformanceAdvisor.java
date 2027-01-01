package com.justorm.crafter;

import java.io.IOException;
import java.nio.file.FileStore;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Read-only performance diagnostics. It never changes JVM or game settings. */
public final class CrafterPerformanceAdvisor {
    private CrafterPerformanceAdvisor() {
    }

    public static Report analyze(Path gameDirectory) {
        Runtime runtime = Runtime.getRuntime();
        long maxMemory = runtime.maxMemory();
        long allocatedMemory = runtime.totalMemory();
        long freeAllocated = runtime.freeMemory();
        long usedMemory = allocatedMemory - freeAllocated;
        int processors = runtime.availableProcessors();
        long usableDisk = -1L;
        try {
            Path directory = Files.exists(gameDirectory) ? gameDirectory : gameDirectory.toAbsolutePath();
            FileStore store = Files.getFileStore(directory);
            usableDisk = store.getUsableSpace();
        } catch (IOException | SecurityException ignored) {
            // Disk information is optional; diagnostics must never block startup.
        }

        List<String> suggestions = new ArrayList<>();
        if (maxMemory < 2L * 1024 * 1024 * 1024) {
            suggestions.add("La memoria máxima de Java es inferior a 2 GB; revisa la memoria asignada en el launcher.");
        } else if (maxMemory > 8L * 1024 * 1024 * 1024) {
            suggestions.add("Java tiene más de 8 GB disponibles; asignar más memoria no garantiza más FPS.");
        }
        if (processors <= 2) {
            suggestions.add("El sistema informa 2 núcleos o menos; evita ejecutar tareas pesadas en segundo plano.");
        }
        if (usableDisk >= 0 && usableDisk < 2L * 1024 * 1024 * 1024) {
            suggestions.add("Queda menos de 2 GB libres en la unidad del juego; libera espacio antes de instalar más mods.");
        }
        if (suggestions.isEmpty()) {
            suggestions.add("No se detectaron alertas básicas. El rendimiento real depende también de gráficos, mods y carga del mundo.");
        }
        return new Report(maxMemory, usedMemory, processors, usableDisk, List.copyOf(suggestions));
    }

    public record Report(long maxMemoryBytes, long usedMemoryBytes, int processors,
            long usableDiskBytes, List<String> suggestions) {
        public Report {
            suggestions = List.copyOf(suggestions);
        }
    }
}
