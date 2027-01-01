package com.justorm.crafter.launch;

import com.justorm.crafter.Crafter;
import com.justorm.crafter.CrafterCrashDetector;
import com.justorm.crafter.CrafterBackup;
import com.justorm.crafter.CrafterUpdateManager;
import com.justorm.crafter.CrafterModChecker;
import com.justorm.crafter.CrafterPerformanceAdvisor;
import com.justorm.crafter.FabricModActivationManager;
import com.justorm.crafter.runtime.CrafterModLoader;
import com.justorm.crafter.api.CrafterHooks;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.time.Duration;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Standalone Minecraft profile entry point. Resolves the game directory supplied by
 * the launcher so Crafter always reads the correct instance's mods folder.
 */
public final class CrafterBootstrap {
    private static final Logger LOGGER = Logger.getLogger("Crafter");

    private CrafterBootstrap() {
    }

    public static void main(String[] args) throws Throwable {
        Path gameDirectory = gameDirectory(args);
        if (runUtilityCommand(args, gameDirectory)) {
            return;
        }
        try {
            launch(args, gameDirectory);
        } catch (Throwable failure) {
            try {
                Path report = CrafterCrashDetector.writeReport(gameDirectory, failure);
                LOGGER.severe("A crash report was created: " + report);
            } catch (Exception reportFailure) {
                failure.addSuppressed(reportFailure);
                LOGGER.log(Level.SEVERE, "Crafter could not write its crash report.", reportFailure);
            }
            throw failure;
        }
    }

    private static boolean runUtilityCommand(String[] args, Path gameDirectory) throws Exception {
        boolean backup = java.util.Arrays.asList(args).contains("--crafter-backup");
        boolean updateCheck = java.util.Arrays.asList(args).contains("--crafter-check-updates");
        if (!backup && !updateCheck) {
            return false;
        }
        if (backup) {
            Path archive = CrafterBackup.create(gameDirectory);
            LOGGER.info("Crafter Backup created: " + archive);
        }
        if (updateCheck) {
            var update = CrafterUpdateManager.checkLatest(Duration.ofSeconds(8));
            if (update.isPresent()) {
                var available = update.get();
                LOGGER.info("Crafter update available: " + available.currentVersion()
                        + " -> " + available.latestVersion() + " (" + available.releaseUrl() + ")");
            } else {
                LOGGER.info("Crafter is up to date, or no public release is available yet.");
            }
        }
        return true;
    }

    private static void launch(String[] args, Path gameDirectory) throws Throwable {
        Path modsDirectory = gameDirectory.resolve("mods").toAbsolutePath().normalize();

        VersionCompatibilityPreflight.check(modsDirectory);

        LOGGER.info("Crafter " + Crafter.VERSION + " starting.");
        LOGGER.info("Minecraft game directory: " + gameDirectory.toAbsolutePath().normalize());
        LOGGER.info("Crafter mods directory: " + modsDirectory);

        CrafterPerformanceAdvisor.Report performance = CrafterPerformanceAdvisor.analyze(gameDirectory);
        LOGGER.info("Crafter Performance Advisor: Java memory "
                + performance.usedMemoryBytes() / (1024 * 1024) + " MB used / "
                + performance.maxMemoryBytes() / (1024 * 1024) + " MB max; "
                + performance.processors() + " available processor(s).");
        for (String suggestion : performance.suggestions()) {
            LOGGER.info("[Performance Advisor] " + suggestion);
        }

        try {
            var issues = CrafterModChecker.check(gameDirectory);
            if (issues.isEmpty()) {
                LOGGER.info("Crafter Mod Checker: no dependency or duplicate-ID issues found.");
            } else {
                for (var issue : issues) {
                    LOGGER.warning("[Mod Checker][" + issue.severity() + "] "
                            + issue.modId() + ": " + issue.message());
                }
            }
        } catch (java.io.IOException checkFailure) {
            LOGGER.log(Level.WARNING, "Crafter Mod Checker could not complete its scan.", checkFailure);
        }
        Path fabricRuntimeMods = FabricModActivationManager.prepareForLaunch(gameDirectory, LOGGER);
        LOGGER.info("Fabric compatibility mods directory: " + fabricRuntimeMods);

        CrafterModLoader.Result result = CrafterModLoader.load(
                modsDirectory, Crafter.VERSION, LOGGER);
        LOGGER.info("Crafter native-mod initialization finished: " + result.loadedCount()
                + " loaded, " + result.failedCount() + " failed.");

        Runtime.getRuntime().addShutdownHook(
                new Thread(CrafterModLoader::shutdown, "Crafter-Mod-Shutdown"));

        try {
            // The Crafter profile inherits Fabric's official runtime profile. Fabric Loader
            // is used only as the compatibility backend for Fabric mods; Crafter itself is
            // still launched as this standalone bootstrap and is not installed as a mod.
            Class<?> clientMain;
            try {
                clientMain = Class.forName("net.fabricmc.loader.impl.launch.knot.KnotClient");
                LOGGER.info("Fabric compatibility backend detected. Starting through Fabric Loader.");
            } catch (ClassNotFoundException noFabricBackend) {
                clientMain = Class.forName("net.minecraft.client.main.Main");
                LOGGER.info("No Fabric backend found. Starting vanilla Minecraft runtime.");
            }
            CrafterModLoader.fireHook(new CrafterHooks.Event(
                    CrafterHooks.Point.BEFORE_GAME_START, null, "Launching Minecraft client"));
            Method main = clientMain.getMethod("main", String[].class);
            main.invoke(null, (Object) args);
        } catch (InvocationTargetException exception) {
            throw exception.getCause();
        } catch (ClassNotFoundException exception) {
            throw new IllegalStateException(
                    "Minecraft main class was not found. Launch this profile through the Minecraft Launcher "
                            + "so the inherited Minecraft libraries are placed on the classpath.",
                    exception);
        } catch (NoSuchMethodException exception) {
            throw new IllegalStateException(
                    "The Minecraft client entry point is incompatible with this Crafter bootstrap.",
                    exception);
        }
    }

    static Path gameDirectory(String[] args) {
        for (int index = 0; index < args.length; index++) {
            String argument = args[index];
            if ("--gameDir".equals(argument) && index + 1 < args.length) {
                return Path.of(args[index + 1]);
            }
            if (argument.startsWith("--gameDir=")) {
                return Path.of(argument.substring("--gameDir=".length()));
            }
        }
        return Path.of(System.getProperty("user.dir", "."));
    }
}
