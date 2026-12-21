package com.justorm.crafter.installer;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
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

/** Graphical installer that adds a Crafter profile to the official Minecraft Launcher. */
public final class CrafterInstaller {
    private static final String CRAFTER_VERSION = "0.1.0";
    private final JFrame frame = new JFrame("Crafter Installer");
    private final JComboBox<String> versions = new JComboBox<>();
    private Path minecraftDirectory;

    private CrafterInstaller() {
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setMinimumSize(new Dimension(440, 190));
        frame.setLayout(new BorderLayout(12, 12));

        JLabel heading = new JLabel("Instalar Crafter en Minecraft Java");
        heading.setBorder(javax.swing.BorderFactory.createEmptyBorder(16, 16, 0, 16));
        frame.add(heading, BorderLayout.NORTH);

        JPanel center = new JPanel(new FlowLayout(FlowLayout.LEFT, 16, 12));
        center.add(new JLabel("Versión de Minecraft:"));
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
        Path directory = minecraftDirectory.resolve("versions");
        if (Files.isDirectory(directory)) {
            try (Stream<Path> paths = Files.list(directory)) {
                paths.filter(Files::isDirectory)
                        .filter(path -> !path.getFileName().toString().startsWith("crafter-"))
                        .filter(path -> Files.isRegularFile(path.resolve(path.getFileName() + ".json")))
                        .map(path -> path.getFileName().toString())
                        .sorted(Comparator.naturalOrder())
                        .forEach(versions::addItem);
            } catch (IOException exception) {
                showError("No se pudieron leer las versiones instaladas: " + exception.getMessage());
            }
        }
        if (versions.getItemCount() == 0) {
            versions.addItem("No hay versiones instaladas");
            versions.setEnabled(false);
        } else {
            versions.setEnabled(true);
        }
    }

    private void install() {
        String gameVersion = (String) versions.getSelectedItem();
        if (gameVersion == null || !versions.isEnabled()) {
            showError("Primero instala una versión de Minecraft Java desde el Launcher oficial.");
            return;
        }
        try {
            Path sourceJar = Path.of(CrafterInstaller.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI());
            if (!Files.isRegularFile(sourceJar) || !sourceJar.getFileName().toString().endsWith(".jar")) {
                showError("Ejecuta el instalador desde el archivo Crafter-0.1.0.jar compilado.");
                return;
            }

            String profileId = "crafter-" + gameVersion;
            String libraryRelativePath = "com/justorm/crafter/" + CRAFTER_VERSION
                    + "/Crafter-" + CRAFTER_VERSION + ".jar";
            Path library = minecraftDirectory.resolve("libraries").resolve(libraryRelativePath);
            Path profileDirectory = minecraftDirectory.resolve("versions").resolve(profileId);
            Files.createDirectories(library.getParent());
            Files.createDirectories(profileDirectory);
            Files.copy(sourceJar, library, java.nio.file.StandardCopyOption.REPLACE_EXISTING);

            String libraryUrl = "https://repo.maven.apache.org/maven2/" + libraryRelativePath;
            String json = """
                    {
                      "id": "%s",
                      "inheritsFrom": "%s",
                      "time": "2026-12-21T00:00:00+00:00",
                      "releaseTime": "2026-12-21T00:00:00+00:00",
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
                    """.formatted(profileId, gameVersion, CRAFTER_VERSION, libraryRelativePath, libraryUrl);
            Files.writeString(profileDirectory.resolve(profileId + ".json"), json);
            JOptionPane.showMessageDialog(frame,
                    "¡Crafter se instaló!\n\nAbre el Minecraft Launcher y selecciona el perfil "
                            + profileId + ".\n\nEsta primera versión crea el perfil y arranca Minecraft; "
                            + "la carga de mods todavía está en desarrollo.",
                    "Instalación completada", JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException | URISyntaxException exception) {
            showError("No se pudo instalar Crafter: " + exception.getMessage());
        }
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(frame, message, "Crafter Installer", JOptionPane.ERROR_MESSAGE);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
                // Keep Swing's default look and feel when the system theme is unavailable.
            }
            new CrafterInstaller().frame.setVisible(true);
        });
    }
}
