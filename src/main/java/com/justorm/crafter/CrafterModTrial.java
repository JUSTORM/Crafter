package com.justorm.crafter;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Properties;

/**
 * Monthly time budget for temporary mod trials.
 *
 * The allowance is five minutes per UTC calendar month and does not accumulate.
 * Trial files are isolated under .crafter/trial and are never copied into mods.
 * A game-runtime adapter must explicitly consume the active trial path.
 */
public final class CrafterModTrial {
    public static final long MONTHLY_LIMIT_SECONDS = 5 * 60;
    private static final String STATE_FILE = "trial.properties";
    private static final String ACTIVE_DIRECTORY = "active";
    private static final Object LOCK = new Object();

    private static long sessionStartedNanos = -1L;
    private static long sessionAccountedSeconds;
    private static Path sessionGameDirectory;
    private static Path activeTrialJar;

    public record Status(int year, int month, long usedSeconds,
            long remainingSeconds, boolean running, Path activeJar) {
        public boolean exhausted() {
            return remainingSeconds <= 0;
        }
    }

    private CrafterModTrial() {
    }

    /**
     * Starts a trial for a JAR already downloaded to Crafter's pending area.
     * The JAR is copied into an isolated directory; this method does not load it.
     */
    public static Status start(Path stagedJar, Path gameDirectory) throws IOException {
        synchronized (LOCK) {
            if (sessionStartedNanos >= 0) {
                throw new IllegalStateException("Ya hay una prueba en curso.");
            }
            Path game = gameDirectory.toAbsolutePath().normalize();
            Path staged = stagedJar.toAbsolutePath().normalize();
            Path pending = game.resolve(".crafter").resolve("store").resolve("pending");
            if (!staged.startsWith(pending) || !Files.isRegularFile(staged)
                    || !staged.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".jar")) {
                throw new IOException("Selecciona un JAR descargado en la carpeta pendiente de Crafter Mod Store.");
            }

            State state = loadAndRollMonth(game);
            long remaining = Math.max(0, MONTHLY_LIMIT_SECONDS - state.usedSeconds);
            if (remaining <= 0) {
                throw new IllegalStateException("Ya utilizaste los 5 minutos de prueba de este mes.");
            }

            Path activeDirectory = game.resolve(".crafter").resolve("trial").resolve(ACTIVE_DIRECTORY);
            Files.createDirectories(activeDirectory);
            Path destination = activeDirectory.resolve(staged.getFileName()).normalize();
            if (!destination.getParent().equals(activeDirectory)) {
                throw new IOException("Nombre de archivo no válido.");
            }
            Path temporary = Files.createTempFile(activeDirectory, "trial-", ".part");
            try {
                Files.copy(staged, temporary, StandardCopyOption.REPLACE_EXISTING);
                Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temporary);
            }

            sessionGameDirectory = game;
            activeTrialJar = destination;
            sessionAccountedSeconds = state.usedSeconds;
            sessionStartedNanos = System.nanoTime();
            return statusLocked();
        }
    }

    /** Accounts elapsed monotonic time and returns the current allowance. */
    public static Status heartbeat() throws IOException {
        synchronized (LOCK) {
            if (sessionStartedNanos >= 0) {
                long elapsed = Math.max(0, (System.nanoTime() - sessionStartedNanos) / 1_000_000_000L);
                long used = Math.min(MONTHLY_LIMIT_SECONDS, sessionAccountedSeconds + elapsed);
                saveState(sessionGameDirectory, currentMonth(), used);
                if (used >= MONTHLY_LIMIT_SECONDS) {
                    stopLocked();
                    return new Status(currentMonth().getYear(), currentMonth().getMonthValue(),
                            used, 0, false, null);
                }
            }
            return sessionGameDirectory == null ? statusForDefault(null) : statusLocked();
        }
    }

    /** Ends the trial and removes its isolated copy. */
    public static Status stop() throws IOException {
        synchronized (LOCK) {
            if (sessionStartedNanos >= 0) {
                accountElapsedLocked();
                stopLocked();
            }
            Status status = sessionGameDirectory == null
                    ? statusForDefault(null) : statusForGame(sessionGameDirectory);
            return status;
        }
    }

    public static Status status(Path gameDirectory) throws IOException {
        synchronized (LOCK) {
            if (sessionStartedNanos >= 0 && sessionGameDirectory.equals(
                    gameDirectory.toAbsolutePath().normalize())) {
                return heartbeat();
            }
            return statusForGame(gameDirectory.toAbsolutePath().normalize());
        }
    }

    private static Status statusLocked() throws IOException {
        accountElapsedLocked();
        State state = loadAndRollMonth(sessionGameDirectory);
        return new Status(state.month.getYear(), state.month.getMonthValue(),
                state.usedSeconds, Math.max(0, MONTHLY_LIMIT_SECONDS - state.usedSeconds),
                sessionStartedNanos >= 0, activeTrialJar);
    }

    private static Status statusForDefault(Path ignored) {
        YearMonth month = currentMonth();
        return new Status(month.getYear(), month.getMonthValue(), 0,
                MONTHLY_LIMIT_SECONDS, false, null);
    }

    private static Status statusForGame(Path game) throws IOException {
        State state = loadAndRollMonth(game);
        return new Status(state.month.getYear(), state.month.getMonthValue(),
                state.usedSeconds, Math.max(0, MONTHLY_LIMIT_SECONDS - state.usedSeconds),
                false, null);
    }

    private static void accountElapsedLocked() throws IOException {
        if (sessionStartedNanos < 0) {
            return;
        }
        long elapsed = Math.max(0, (System.nanoTime() - sessionStartedNanos) / 1_000_000_000L);
        long used = Math.min(MONTHLY_LIMIT_SECONDS, sessionAccountedSeconds + elapsed);
        saveState(sessionGameDirectory, currentMonth(), used);
        sessionAccountedSeconds = used;
        sessionStartedNanos = System.nanoTime();
    }

    private static void stopLocked() throws IOException {
        Path game = sessionGameDirectory;
        Path jar = activeTrialJar;
        sessionStartedNanos = -1L;
        sessionAccountedSeconds = 0;
        sessionGameDirectory = null;
        activeTrialJar = null;
        if (jar != null) {
            Files.deleteIfExists(jar);
            Path parent = jar.getParent();
            if (parent != null && Files.isDirectory(parent)) {
                try (var entries = Files.list(parent)) {
                    if (entries.findAny().isEmpty()) {
                        Files.deleteIfExists(parent);
                    }
                }
            }
        }
    }

    private static State loadAndRollMonth(Path game) throws IOException {
        YearMonth now = currentMonth();
        Path file = statePath(game);
        if (!Files.isRegularFile(file)) {
            return new State(now, 0);
        }
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(file)) {
            properties.load(input);
        }
        YearMonth stored;
        long used;
        try {
            stored = YearMonth.parse(properties.getProperty("month", now.toString()));
            used = Long.parseLong(properties.getProperty("usedSeconds", "0"));
        } catch (RuntimeException invalid) {
            stored = now;
            used = MONTHLY_LIMIT_SECONDS;
        }
        used = Math.max(0, Math.min(MONTHLY_LIMIT_SECONDS, used));
        // Only advance to a later month. Moving the system clock backwards never grants time.
        if (now.isAfter(stored)) {
            stored = now;
            used = 0;
            saveState(game, stored, used);
        }
        return new State(stored, used);
    }

    private static void saveState(Path game, YearMonth month, long used) throws IOException {
        Path file = statePath(game);
        Files.createDirectories(file.getParent());
        Properties properties = new Properties();
        properties.setProperty("month", month.toString());
        properties.setProperty("usedSeconds", Long.toString(
                Math.max(0, Math.min(MONTHLY_LIMIT_SECONDS, used))));
        Path temporary = Files.createTempFile(file.getParent(), "trial-state-", ".tmp");
        try {
            try (OutputStream output = Files.newOutputStream(temporary)) {
                properties.store(output, "Crafter Mod Trial monthly allowance");
            }
            try {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static Path statePath(Path game) {
        return game.toAbsolutePath().normalize().resolve(".crafter").resolve(STATE_FILE);
    }

    private static YearMonth currentMonth() {
        return YearMonth.from(ZonedDateTime.now(ZoneOffset.UTC));
    }

    private record State(YearMonth month, long usedSeconds) {
    }
}
