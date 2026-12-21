package com.justorm.crafter.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.justorm.crafter.api.CrafterMod;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CrafterModLoaderTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void shutdownCallsModCallbackAndIsIdempotent() throws Exception {
        Path modsDirectory = Files.createDirectory(temporaryDirectory.resolve("mods"));
        createTestModJar(modsDirectory.resolve("shutdown-test.jar"));

        String property = "crafter.test.shutdown.count";
        System.clearProperty(property);
        try {
            CrafterModLoader.Result result = CrafterModLoader.load(
                    modsDirectory, "test", java.util.logging.Logger.getLogger("CrafterTest"));

            assertEquals(1, result.loadedCount());
            assertEquals(0, result.failedCount());

            CrafterModLoader.shutdown();
            CrafterModLoader.shutdown();

            assertEquals("1", System.getProperty(property));
            assertEquals(
                    "READY,SHUTDOWN_STARTED,MOD_SHUTDOWN,SHUTDOWN_COMPLETED",
                    System.getProperty("crafter.test.lifecycle.events"));
        } finally {
            CrafterModLoader.shutdown();
            System.clearProperty(property);
            System.clearProperty("crafter.test.lifecycle.events");
        }
    }

    @Test
    void failedInitializationRunsCleanupCallback() throws Exception {
        Path modsDirectory = Files.createDirectory(temporaryDirectory.resolve("failed-mods"));
        createFailingInitModJar(modsDirectory.resolve("failing-init.jar"));

        String property = "crafter.test.failed-init.cleanup";
        System.clearProperty(property);
        try {
            CrafterModLoader.Result result = CrafterModLoader.load(
                    modsDirectory, "test", java.util.logging.Logger.getLogger("CrafterTest"));

            assertEquals(0, result.loadedCount());
            assertEquals(1, result.failedCount());
            assertEquals("called", System.getProperty(property));
        } finally {
            CrafterModLoader.shutdown();
            System.clearProperty(property);
        }
    }

    private void createTestModJar(Path jarPath) throws IOException {
        createModJar(jarPath, "ShutdownTestMod", """
                @Override
                public void onInitialize(CrafterContext context) {
                    context.eventBus().subscribe(CrafterLifecycleEvent.class, event -> {
                        if (event.phase() == CrafterLifecycleEvent.Phase.READY
                                || event.phase() == CrafterLifecycleEvent.Phase.SHUTDOWN_STARTED
                                || event.phase() == CrafterLifecycleEvent.Phase.MOD_SHUTDOWN
                                || event.phase() == CrafterLifecycleEvent.Phase.SHUTDOWN_COMPLETED) {
                            String key = "crafter.test.lifecycle.events";
                            String previous = System.getProperty(key, "");
                            System.setProperty(key, previous.isEmpty()
                                    ? event.phase().name()
                                    : previous + "," + event.phase().name());
                        }
                    });
                }
                @Override
                public void onShutdown(CrafterContext context) {
                    String key = "crafter.test.shutdown.count";
                    int count = Integer.parseInt(System.getProperty(key, "0"));
                    System.setProperty(key, Integer.toString(count + 1));
                }
                """);
    }

    private void createFailingInitModJar(Path jarPath) throws IOException {
        createModJar(jarPath, "FailingInitMod", """
                @Override
                public void onInitialize(CrafterContext context) {
                    throw new IllegalStateException("intentional test failure");
                }
                @Override
                public void onShutdown(CrafterContext context) {
                    System.setProperty("crafter.test.failed-init.cleanup", "called");
                }
                """);
    }

    private void createModJar(Path jarPath, String className, String callbacks) throws IOException {
        Path sourceDirectory = Files.createDirectories(
                temporaryDirectory.resolve("source-" + className + "/fixture"));
        Path classesDirectory = Files.createDirectories(
                temporaryDirectory.resolve("classes-" + className));
        Path sourceFile = sourceDirectory.resolve(className + ".java");
        Files.writeString(sourceFile, """
                package fixture;
                import com.justorm.crafter.api.CrafterContext;
                import com.justorm.crafter.api.CrafterLifecycleEvent;
                import com.justorm.crafter.api.CrafterMod;
                public final class %s implements CrafterMod {
                    %s
                }
                """.formatted(className, callbacks), StandardCharsets.UTF_8);

        var compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) {
            throw new IllegalStateException("Tests require a JDK compiler.");
        }
        Path apiLocation = Path.of(CrafterMod.class.getProtectionDomain()
                .getCodeSource().getLocation().getPath());
        int exitCode = compiler.run(null, null, null,
                "-classpath", apiLocation.toString(),
                "-d", classesDirectory.toString(),
                sourceFile.toString());
        if (exitCode != 0) {
            throw new IOException("Could not compile the test mod, javac exit code: " + exitCode);
        }

        try (JarOutputStream jar = new JarOutputStream(Files.newOutputStream(jarPath))) {
            jar.putNextEntry(new JarEntry("crafter.mod.properties"));
            jar.write(("id=" + className.toLowerCase() + "\nname=" + className
                    + "\nversion=1.0\nentrypoint=fixture." + className + "\n")
                    .getBytes(StandardCharsets.UTF_8));
            jar.closeEntry();

            jar.putNextEntry(new JarEntry("fixture/" + className + ".class"));
            jar.write(Files.readAllBytes(classesDirectory.resolve("fixture/" + className + ".class")));
            jar.closeEntry();
        }
    }
}
