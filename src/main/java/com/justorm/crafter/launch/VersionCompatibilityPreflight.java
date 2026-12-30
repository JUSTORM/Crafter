package com.justorm.crafter.launch;

import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.jar.JarFile;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

/**
 * Startup preflight for mods that declare a Minecraft dependency different
 * from the selected game version. This deliberately does not rewrite arbitrary
 * bytecode: safe transformation rules must be registered before a mod is changed.
 */
public final class VersionCompatibilityPreflight {
    private static final Pattern MINECRAFT_DEPENDENCY = Pattern.compile(
            "\"minecraft\"\\s*:\\s*\"([^\"]+)\"");
    private static final String GAME_VERSION = "26.3";

    private VersionCompatibilityPreflight() {
    }

    public static void check(Path modsDirectory) {
        List<String> incompatible = findDifferentVersionMods(modsDirectory);
        if (incompatible.isEmpty() || GraphicsEnvironment.isHeadless()) {
            return;
        }

        String modList = String.join("\n", incompatible);
        int choice = showDialog("Se detectó un mod de otra versión.\\n\\n"
                + modList + "\\n\\nMinecraft: " + GAME_VERSION,
                new String[]{"Adaptar", "Cancelar"});

        if (choice != 0) {
            System.exit(0);
        }

        // No generic bytecode converter exists yet. Never alter the user's JAR
        // or claim success when we cannot prove that the result is compatible.
        showDialog("No se pudo adaptar el mod.\\n\\n"
                + "Este mod necesita reglas de conversión específicas que Crafter "
                + "todavía no tiene. El archivo original se conservó.",
                new String[]{"Aceptar"});
        System.exit(0);
    }

    private static List<String> findDifferentVersionMods(Path modsDirectory) {
        List<String> result = new ArrayList<>();
        if (!Files.isDirectory(modsDirectory)) {
            return result;
        }

        try (var files = Files.list(modsDirectory)) {
            files.filter(path -> path.getFileName().toString().endsWith(".jar"))
                    .forEach(path -> inspect(path, result));
        } catch (IOException ignored) {
            // A missing/unreadable mods folder must not prevent Minecraft startup.
        }
        return result;
    }

    private static void inspect(Path jarPath, List<String> result) {
        try (JarFile jar = new JarFile(jarPath.toFile())) {
            var entry = jar.getJarEntry("fabric.mod.json");
            if (entry == null) {
                return;
            }
            String metadata;
            try (var input = jar.getInputStream(entry)) {
                metadata = new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            }
            Matcher matcher = MINECRAFT_DEPENDENCY.matcher(metadata);
            if (matcher.find()) {
                String requirement = matcher.group(1);
                if (!requirement.contains(GAME_VERSION) && !requirement.equals("*")) {
                    result.add(jarPath.getFileName() + " (requiere Minecraft " + requirement + ")");
                }
            }
        } catch (IOException ignored) {
            // Invalid JARs are left for Fabric's normal error reporting.
        }
    }

    private static int showDialog(String message, String[] options) {
        final int[] selected = {-1};
        Runnable display = () -> selected[0] = JOptionPane.showOptionDialog(
                null, message, "Crafter Version Adapter",
                JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE,
                null, options, options[0]);
        try {
            if (SwingUtilities.isEventDispatchThread()) {
                display.run();
            } else {
                SwingUtilities.invokeAndWait(display);
            }
        } catch (Exception exception) {
            return -1;
        }
        return selected[0];
    }
}
