package com.justorm.crafter;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Writes a readable crash report when the Crafter bootstrap or Minecraft startup fails.
 */
public final class CrafterCrashDetector {
    private static final Logger LOGGER = Logger.getLogger("Crafter");
    private static final DateTimeFormatter FILE_TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    private CrafterCrashDetector() {
    }

    /**
     * Saves a crash report under the active Minecraft instance's logs/crash-reports folder.
     *
     * @return the report path
     * @throws java.io.IOException if the report cannot be written
     */
    public static Path writeReport(Path gameDirectory, Throwable failure) throws java.io.IOException {
        Path normalizedGameDirectory = gameDirectory.toAbsolutePath().normalize();
        Path reportDirectory = normalizedGameDirectory.resolve("logs").resolve("crash-reports");
        Files.createDirectories(reportDirectory);

        LocalDateTime now = LocalDateTime.now();
        Path reportFile = reportDirectory.resolve(
                "crafter-crash-" + now.format(FILE_TIME) + ".txt");

        StringWriter stackTrace = new StringWriter();
        failure.printStackTrace(new PrintWriter(stackTrace));

        StringBuilder report = new StringBuilder()
                .append("---- Crafter Crash Report ----\n")
                .append("Time: ").append(now).append('\n')
                .append("Crafter version: ").append(Crafter.VERSION).append('\n')
                .append("Java: ").append(System.getProperty("java.version", "unknown")).append('\n')
                .append("Java vendor: ").append(System.getProperty("java.vendor", "unknown")).append('\n')
                .append("Operating system: ").append(System.getProperty("os.name", "unknown"))
                .append(" ").append(System.getProperty("os.version", "unknown")).append('\n')
                .append("Architecture: ").append(System.getProperty("os.arch", "unknown")).append('\n')
                .append("Game directory: ").append(normalizedGameDirectory).append('\n')
                .append("Failure: ").append(failure.getClass().getName()).append(": ")
                .append(String.valueOf(failure.getMessage())).append('\n')
                .append("Root cause: ").append(rootCause(failure)).append("\n\n")
                .append("---- Stack Trace ----\n")
                .append(stackTrace);

        Files.writeString(reportFile, report, StandardCharsets.UTF_8);
        LOGGER.log(Level.SEVERE, "Crafter detected a startup crash. Report saved to: " + reportFile,
                failure);
        return reportFile;
    }

    private static String rootCause(Throwable failure) {
        Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        Throwable current = failure;
        while (current.getCause() != null && seen.add(current)) {
            current = current.getCause();
        }
        return current.getClass().getName() + ": " + String.valueOf(current.getMessage());
    }
}
