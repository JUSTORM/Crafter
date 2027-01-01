package com.justorm.crafter;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

/**
 * Persistent appearance preferences for Crafter-owned screens.
 * These settings never overwrite Minecraft assets or resource packs.
 */
public final class CrafterCustomizer {
    public static final String CONFIG_FILE = "customizer.properties";

    public enum Preset {
        MINECRAFT(0x3C8527, 0x202020, 176, 1.0),
        CRAFTER(0x25A6A1, 0x17252B, 190, 1.0),
        DARK(0x5865A8, 0x101318, 210, 1.0),
        HIGH_CONTRAST(0xFFFF00, 0x000000, 230, 1.15);

        private final int accent;
        private final int panel;
        private final int opacity;
        private final double scale;

        Preset(int accent, int panel, int opacity, double scale) {
            this.accent = accent;
            this.panel = panel;
            this.opacity = opacity;
            this.scale = scale;
        }

        public Settings settings() {
            return new Settings(accent, panel, opacity, scale, true);
        }
    }

    public record Settings(int accentColor, int panelColor, int panelOpacity,
            double uiScale, boolean useTransparentPanels) {
        public Settings {
            if (!isRgb(accentColor) || !isRgb(panelColor)) {
                throw new IllegalArgumentException("Los colores deben estar en formato RGB.");
            }
            if (panelOpacity < 80 || panelOpacity > 255) {
                throw new IllegalArgumentException("La opacidad debe estar entre 80 y 255.");
            }
            if (!Double.isFinite(uiScale) || uiScale < 0.75 || uiScale > 1.5) {
                throw new IllegalArgumentException("El tamaño de interfaz debe estar entre 75% y 150%.");
            }
        }

        public static Settings defaults() {
            return Preset.CRAFTER.settings();
        }

        private static boolean isRgb(int value) {
            return value >= 0 && value <= 0xFFFFFF;
        }
    }

    private CrafterCustomizer() {
    }

    public static Path configPath(Path gameDirectory) {
        return gameDirectory.toAbsolutePath().normalize()
                .resolve(".crafter").resolve(CONFIG_FILE);
    }

    public static Settings load(Path gameDirectory) throws IOException {
        Path file = configPath(gameDirectory);
        if (!Files.isRegularFile(file)) {
            return Settings.defaults();
        }
        Properties properties = new Properties();
        try (InputStream input = Files.newInputStream(file)) {
            properties.load(input);
        }
        try {
            return new Settings(
                    parseColor(properties.getProperty("accentColor"), 0x25A6A1),
                    parseColor(properties.getProperty("panelColor"), 0x17252B),
                    Integer.parseInt(properties.getProperty("panelOpacity", "190")),
                    Double.parseDouble(properties.getProperty("uiScale", "1.0")),
                    Boolean.parseBoolean(properties.getProperty("transparentPanels", "true")));
        } catch (IllegalArgumentException invalidConfig) {
            // A damaged or hand-edited config must not prevent Minecraft from launching.
            return Settings.defaults();
        }
    }

    public static void save(Path gameDirectory, Settings settings) throws IOException {
        if (settings == null) {
            throw new IllegalArgumentException("No hay ajustes para guardar.");
        }
        Path file = configPath(gameDirectory);
        Files.createDirectories(file.getParent());
        Properties properties = new Properties();
        properties.setProperty("accentColor", String.format("%06X", settings.accentColor()));
        properties.setProperty("panelColor", String.format("%06X", settings.panelColor()));
        properties.setProperty("panelOpacity", Integer.toString(settings.panelOpacity()));
        properties.setProperty("uiScale", Double.toString(settings.uiScale()));
        properties.setProperty("transparentPanels", Boolean.toString(settings.useTransparentPanels()));
        Path temporary = Files.createTempFile(file.getParent(), "customizer-", ".tmp");
        try {
            try (OutputStream output = Files.newOutputStream(temporary)) {
                properties.store(output, "Crafter Customizer settings");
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

    /** Exports a copy to a user-selected path; it does not change the active settings. */
    public static void exportSettings(Path gameDirectory, Path destination) throws IOException {
        if (destination == null || destination.toAbsolutePath().normalize()
                .equals(configPath(gameDirectory))) {
            throw new IllegalArgumentException("Elige un archivo distinto al de configuración activa.");
        }
        Settings current = load(gameDirectory);
        Path parent = destination.toAbsolutePath().normalize().getParent();
        if (parent == null) {
            throw new IOException("La ruta de exportación no es válida.");
        }
        Files.createDirectories(parent);
        Path temporary = Files.createTempFile(parent, "crafter-theme-", ".tmp");
        try {
            Properties properties = new Properties();
            properties.setProperty("accentColor", String.format("%06X", current.accentColor()));
            properties.setProperty("panelColor", String.format("%06X", current.panelColor()));
            properties.setProperty("panelOpacity", Integer.toString(current.panelOpacity()));
            properties.setProperty("uiScale", Double.toString(current.uiScale()));
            properties.setProperty("transparentPanels", Boolean.toString(current.useTransparentPanels()));
            try (OutputStream output = Files.newOutputStream(temporary)) {
                properties.store(output, "Crafter Customizer export");
            }
            Files.move(temporary, destination.toAbsolutePath().normalize(),
                    StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static int parseColor(String raw, int fallback) {
        if (raw == null || !raw.matches("[0-9a-fA-F]{6}")) {
            return fallback;
        }
        return Integer.parseInt(raw, 16);
    }
}
