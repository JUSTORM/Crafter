package com.justorm.crafter;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Creates a manual ZIP backup without moving or deleting the player's files. */
public final class CrafterBackup {
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    private CrafterBackup() {
    }

    /**
     * Backs up the instance's mods and config folders to .crafter/backups.
     * Existing game files are only read; no cleanup or replacement is performed.
     */
    public static Path create(Path gameDirectory) throws IOException {
        Path root = gameDirectory.toAbsolutePath().normalize();
        Path backupDirectory = root.resolve(".crafter").resolve("backups");
        Files.createDirectories(backupDirectory);
        Path archive = backupDirectory.resolve("crafter-backup-" + LocalDateTime.now().format(STAMP) + ".zip");
        List<String> folders = List.of("mods", "config");

        try (ZipOutputStream output = new ZipOutputStream(Files.newOutputStream(archive))) {
            for (String folder : folders) {
                Path source = root.resolve(folder);
                if (!Files.isDirectory(source)) {
                    continue;
                }
                try (var paths = Files.walk(source)) {
                    for (Path file : paths.filter(Files::isRegularFile).filter(path -> !Files.isSymbolicLink(path)).toList()) {
                        Path relative = root.relativize(file);
                        ZipEntry entry = new ZipEntry(relative.toString().replace('\\', '/') );
                        output.putNextEntry(entry);
                        try (InputStream input = Files.newInputStream(file)) {
                            input.transferTo(output);
                        }
                        output.closeEntry();
                    }
                }
            }
        } catch (IOException failure) {
            Files.deleteIfExists(archive);
            throw failure;
        }
        return archive;
    }
}
