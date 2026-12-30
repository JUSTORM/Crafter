package com.justorm.crafter.installer;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.filechooser.FileSystemView;

/** Standalone installer that creates a Crafter profile with Fabric compatibility runtime. */
public final class CrafterInstaller {
    private static final String CRAFTER_VERSION = "0.2.0";
    private static Path startupLog;

    private static void logStartup() {
        try {
            Path base = Path.of(System.getenv().getOrDefault("LOCALAPPDATA",
                    System.getProperty("user.home")), "Crafter", "logs");
            Files.createDirectories(base);
            startupLog = base.resolve("installer-startup.log");
            Files.writeString(startupLog, Instant.now() + " | El lanzador de Crafter llegó al método main."
                    + System.lineSeparator(), java.nio.file.StandardOpenOption.CREATE,
                    java.nio.file.StandardOpenOption.APPEND);
        } catch (Exception ignored) {
            // Startup diagnostics must never prevent the installer from opening.
        }
    }

    private static void logFailure(String context, Throwable error) {
        try {
            Path base = Path.of(System.getenv().getOrDefault("LOCALAPPDATA",
                    System.getProperty("user.home")), "Crafter", "logs");
            Files.createDirectories(base);
            startupLog = base.resolve("installer-startup.log");
            StringWriter trace = new StringWriter();
            error.printStackTrace(new PrintWriter(trace));
            Files.writeString(startupLog, Instant.now() + " | " + context + System.lineSeparator()
                    + trace + System.lineSeparator(), java.nio.file.StandardOpenOption.CREATE,
                    java.nio.file.StandardOpenOption.APPEND);
        } catch (Exception ignored) {
            // Keep the original startup failure even if the diagnostic log cannot be written.
        }
    }
    private static final String TARGET_MINECRAFT_VERSION = "26.3";
    private static final String FABRIC_LOADER_VERSION = "0.20.1";
    private static final String FABRIC_API_VERSION = "0.170.0+26.3";
    private static final String FABRIC_PROFILE_ID =
            "fabric-loader-" + FABRIC_LOADER_VERSION + "-" + TARGET_MINECRAFT_VERSION;
    private static final String CRAFTER_PROFILE_ID = "crafter-" + TARGET_MINECRAFT_VERSION;

    private final JFrame frame = new JFrame("Crafter Installer");
    private final JComboBox<String> versions = new JComboBox<>();
    private Path minecraftDirectory;

    private CrafterInstaller() {
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setMinimumSize(new Dimension(460, 190));
        frame.setLayout(new BorderLayout(12, 12));

        JLabel heading = new JLabel("Instalar Crafter ModLoader para Minecraft Java");
        heading.setBorder(javax.swing.BorderFactory.createEmptyBorder(16, 16, 0, 16));
        frame.add(heading, BorderLayout.NORTH);

        JPanel center = new JPanel(new FlowLayout(FlowLayout.LEFT, 16, 12));
        center.add(new JLabel("Versión compatible:"));
        versions.setPreferredSize(new Dimension(220, 28));
        center.add(versions);
        frame.add(center, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton folderButton = new JButton("Elegir .minecraft");
        folderButton.addActionListener(event -> chooseDirectory());
        JButton installButton = new JButton("Instalar Crafter");
        installButton.addActionListener(event -> install());
        actions.add(folderButton);
        actions.add(installButton);
        actions.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 8, 12, 12));
        frame.add(actions, BorderLayout.SOUTH);

        minecraftDirectory = detectMinecraftDirectory();
        refreshVersions();
        frame.setLocationRelativeTo(null);
    }

    private static Path detectMinecraftDirectory() {
        String os = System.getProperty("os.name", "").toLowerCase();
        String home = System.getProperty("user.home");
        if (os.contains("win")) {
            return Path.of(System.getenv().getOrDefault("APPDATA", home), ".minecraft");
        }
        if (os.contains("mac")) {
            return Path.of(home, "Library", "Application Support", "minecraft");
        }
        return Path.of(home, ".minecraft");
    }

    private void chooseDirectory() {
        JFileChooser chooser = new JFileChooser(FileSystemView.getFileSystemView());
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setDialogTitle("Selecciona la carpeta .minecraft");
        if (Files.isDirectory(minecraftDirectory)) {
            chooser.setCurrentDirectory(minecraftDirectory.toFile());
        }
        if (chooser.showOpenDialog(frame) == JFileChooser.APPROVE_OPTION) {
            minecraftDirectory = chooser.getSelectedFile().toPath();
            refreshVersions();
        }
    }

    private void refreshVersions() {
        versions.removeAllItems();
        Path versionDirectory = minecraftDirectory.resolve("versions")
                .resolve(TARGET_MINECRAFT_VERSION);
        Path versionJson = versionDirectory.resolve(TARGET_MINECRAFT_VERSION + ".json");
        if (Files.isDirectory(versionDirectory) && Files.isRegularFile(versionJson)) {
            versions.addItem(TARGET_MINECRAFT_VERSION);
            versions.setEnabled(true);
        } else {
            versions.addItem("Minecraft " + TARGET_MINECRAFT_VERSION + " no está instalado");
            versions.setEnabled(false);
        }
    }

    private void install() {
        String gameVersion = (String) versions.getSelectedItem();
        if (!TARGET_MINECRAFT_VERSION.equals(gameVersion) || !versions.isEnabled()) {
            showError("Instala Minecraft Java " + TARGET_MINECRAFT_VERSION
                    + " desde el Launcher oficial y vuelve a intentarlo.");
            return;
        }

        try {
            Path sourceJar = Path.of(CrafterInstaller.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI());
            if (!Files.isRegularFile(sourceJar)
                    || !sourceJar.getFileName().toString().equals("Crafter-Installer-" + CRAFTER_VERSION + ".jar")) {
                showError("Ejecuta Crafter-Installer-" + CRAFTER_VERSION + ".jar.");
                return;
            }

            Path bridgeJar = sourceJar.resolveSibling(
                    "Crafter-Fabric-Bridge-" + CRAFTER_VERSION + ".jar");
            if (!Files.isRegularFile(bridgeJar)) {
                showError("Falta Crafter-Fabric-Bridge-" + CRAFTER_VERSION
                        + ".jar. Descarga los dos archivos de la misma versión y colócalos juntos.");
                return;
            }

            String fabricProfile = downloadFabricProfile();
            Path versionsDirectory = minecraftDirectory.resolve("versions");
            Path fabricDirectory = versionsDirectory.resolve(FABRIC_PROFILE_ID);
            Path crafterDirectory = versionsDirectory.resolve(CRAFTER_PROFILE_ID);
            Files.createDirectories(fabricDirectory);
            Files.createDirectories(crafterDirectory);

            // Keep Fabric's official profile intact as the parent runtime. Crafter itself
            // remains a standalone launcher/bootstrap, not a Fabric mod.
            Files.writeString(fabricDirectory.resolve(FABRIC_PROFILE_ID + ".json"), fabricProfile);

            String libraryRelativePath = "com/justorm/crafter/" + CRAFTER_VERSION
                    + "/Crafter-" + CRAFTER_VERSION + ".jar";
            Path library = minecraftDirectory.resolve("libraries").resolve(libraryRelativePath);
            Files.createDirectories(library.getParent());
            Files.copy(sourceJar, library, java.nio.file.StandardCopyOption.REPLACE_EXISTING);

            // This small Fabric bridge is the only Fabric mod in the installation.
            // Crafter's core remains a separate library and launcher bootstrap.
            Path modsDirectory = minecraftDirectory.resolve("mods");
            Files.createDirectories(modsDirectory);
            Files.copy(bridgeJar, modsDirectory.resolve(bridgeJar.getFileName()),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            downloadFabricApi(modsDirectory);

            String libraryUrl = "https://github.com/JUSTORM/Crafter/releases/download/v"
                    + CRAFTER_VERSION + "/Crafter-" + CRAFTER_VERSION + ".jar";
            String now = Instant.now().toString();
            String crafterJson = """
                    {
                      "id": "%s",
                      "inheritsFrom": "%s",
                      "time": "%s",
                      "releaseTime": "%s",
                      "type": "release",
                      "mainClass": "com.justorm.crafter.launch.CrafterBootstrap",
                      "libraries": [
                        {
                          "name": "com.justorm:crafter:%s",
                          "url": "https://repo.maven.apache.org/maven2/",
                          "downloads": {
                            "artifact": {
                              "path": "%s",
                              "url": "%s"
                            }
                          }
                        }
                      ]
                    }
                    """.formatted(CRAFTER_PROFILE_ID, FABRIC_PROFILE_ID, now, now,
                    CRAFTER_VERSION, libraryRelativePath, libraryUrl);
            Path crafterVersionJson = crafterDirectory.resolve(CRAFTER_PROFILE_ID + ".json");
            Files.writeString(crafterVersionJson, crafterJson);

            // Register Crafter in the official Launcher's installation list.
            registerLauncherProfile();

            // Do not report success unless every required file is present.
            Path installedBridge = modsDirectory.resolve(bridgeJar.getFileName());
            Path installedFabricApi = modsDirectory.resolve("fabric-api-" + FABRIC_API_VERSION + ".jar");
            if (!Files.isRegularFile(crafterVersionJson)
                    || !Files.isRegularFile(library)
                    || !Files.isRegularFile(installedBridge)
                    || !Files.isRegularFile(installedFabricApi)) {
                throw new IOException("La verificación final detectó archivos de Crafter faltantes.");
            }

            JOptionPane.showMessageDialog(frame,
                    "Crafter se instaló correctamente.\n\n"
                            + "Perfil: " + CRAFTER_PROFILE_ID + "\n"
                            + "Minecraft: " + TARGET_MINECRAFT_VERSION + "\n"
                            + "Compatibilidad Fabric: Loader " + FABRIC_LOADER_VERSION + "\n"
                            + "Puente de interfaz y Fabric API instalados en mods.\n\n"
                            + "Abre el Launcher oficial y selecciona el perfil Crafter.",
                    "Instalación completada", JOptionPane.INFORMATION_MESSAGE);
            // Closing the success dialog also closes the installer application.
            frame.dispose();
            System.exit(0);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            showError("La instalación fue interrumpida. Vuelve a intentarlo.");
        } catch (IOException | URISyntaxException exception) {
            showError("No se pudo instalar Crafter: " + exception.getMessage());
        }
    }

    private void registerLauncherProfile() throws IOException {
        Path profilesFile = minecraftDirectory.resolve("launcher_profiles.json");
        if (!Files.exists(profilesFile)) {
            Files.writeString(profilesFile, "{\n  \"profiles\": {},\n  \"settings\": {},\n  \"version\": 3\n}\n");
        }

        String json = Files.readString(profilesFile);
        int key = json.indexOf("\"profiles\"");
        if (key < 0) {
            throw new IOException("No se encontró la sección profiles en launcher_profiles.json.");
        }
        int objectStart = json.indexOf('{', key);
        if (objectStart < 0) {
            throw new IOException("La sección profiles del Launcher está dañada.");
        }
        int objectEnd = findMatchingBrace(json, objectStart);
        if (objectEnd < 0) {
            throw new IOException("No se pudo leer la sección profiles del Launcher.");
        }

        String profileKey = "\"" + CRAFTER_PROFILE_ID + "\"";
        String profilesObject = json.substring(objectStart + 1, objectEnd);
        if (profilesObject.contains(profileKey)) {
            return; // The Crafter profile is already registered.
        }

        String timestamp = Instant.now().toString();
        String profile = "  " + profileKey + ": {\n"
                + "    \"name\": \"Crafter " + TARGET_MINECRAFT_VERSION + "\",\n"
                + "    \"type\": \"custom\",\n"
                + "    \"created\": \"" + timestamp + "\",\n"
                + "    \"lastUsed\": \"" + timestamp + "\",\n"
                + "    \"lastVersionId\": \"" + CRAFTER_PROFILE_ID + "\"\n"
                + "  }";

        String existing = profilesObject.strip();
        String insertion = (existing.isEmpty() ? "\n" : "\n") + profile + "\n";
        if (!existing.isEmpty()) {
            insertion = ",\n" + profile + "\n";
        }
        String updated = json.substring(0, objectEnd).stripTrailing()
                + insertion + json.substring(objectEnd);
        Files.writeString(profilesFile, updated);
    }

    private static int findMatchingBrace(String json, int start) {
        int depth = 0;
        boolean inString = false;
        boolean escaped = false;
        for (int i = start; i < json.length(); i++) {
            char ch = json.charAt(i);
            if (inString) {
                if (escaped) {
                    escaped = false;
                } else if (ch == '\\') {
                    escaped = true;
                } else if (ch == '"') {
                    inString = false;
                }
            } else if (ch == '"') {
                inString = true;
            } else if (ch == '{') {
                depth++;
            } else if (ch == '}' && --depth == 0) {
                return i;
            }
        }
        return -1;
    }

    private void downloadFabricApi(Path modsDirectory) throws IOException, InterruptedException {
        String fileName = "fabric-api-" + FABRIC_API_VERSION + ".jar";
        String url = "https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/"
                + FABRIC_API_VERSION + "/" + fileName;
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .header("User-Agent", "Crafter-ModLoader/" + CRAFTER_VERSION)
                .GET()
                .build();
        HttpResponse<byte[]> response = HttpClient.newHttpClient().send(
                request, HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() != 200) {
            throw new IOException("No se pudo descargar Fabric API " + FABRIC_API_VERSION
                    + " (HTTP " + response.statusCode() + ").");
        }
        byte[] jar = response.body();
        if (jar.length < 4 || jar[0] != 'P' || jar[1] != 'K') {
            throw new IOException("La descarga de Fabric API no parece ser un archivo JAR válido.");
        }
        Files.write(modsDirectory.resolve(fileName), jar);
    }

    private String downloadFabricProfile() throws IOException, InterruptedException {
        String url = "https://meta.fabricmc.net/v2/versions/loader/"
                + TARGET_MINECRAFT_VERSION + "/" + FABRIC_LOADER_VERSION + "/profile/json";
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .header("User-Agent", "Crafter-ModLoader/" + CRAFTER_VERSION)
                .GET()
                .build();
        HttpResponse<String> response = HttpClient.newHttpClient().send(
                request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IOException("Fabric Meta respondió HTTP " + response.statusCode()
                    + ". No se creó un perfil incompleto.");
        }
        String json = response.body();
        if (!json.contains("\"id\":\"" + FABRIC_PROFILE_ID + "\"")
                || !json.contains("\"mainClass\":\"net.fabricmc.loader.impl.launch.knot.KnotClient\"")
                || !json.contains("\"inheritsFrom\":\"" + TARGET_MINECRAFT_VERSION + "\"")) {
            throw new IOException("El perfil recibido de Fabric Meta no coincide con Minecraft "
                    + TARGET_MINECRAFT_VERSION + " y Loader " + FABRIC_LOADER_VERSION + ".");
        }
        return json;
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(frame, message, "Crafter Installer", JOptionPane.ERROR_MESSAGE);
    }

    public static void main(String[] args) {
        logStartup();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) ->
                logFailure("Fallo no controlado en " + thread.getName(), error));
        SwingUtilities.invokeLater(() -> {
            try {
                try {
                    UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
                } catch (Exception ignored) {
                    // Keep Swing's default look and feel when the system theme is unavailable.
                }
                CrafterInstaller installer = new CrafterInstaller();
                installer.frame.setVisible(true);
            } catch (Throwable error) {
                logFailure("No se pudo iniciar la ventana del instalador", error);
                String message = "Crafter Installer no pudo iniciarse.";
                if (startupLog != null) {
                    message += "\\n\\nRegistro del error: " + startupLog;
                }
                try {
                    JOptionPane.showMessageDialog(null, message,
                            "Error al iniciar Crafter", JOptionPane.ERROR_MESSAGE);
                } catch (Throwable ignored) {
                    // The log remains available even if Windows cannot display a dialog.
                }
            }
        });
    }
}
