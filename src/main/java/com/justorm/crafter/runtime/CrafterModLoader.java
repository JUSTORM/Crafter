package com.justorm.crafter.runtime;

import com.justorm.crafter.ModDiscovery;
import com.justorm.crafter.ModMetadata;
import com.justorm.crafter.ModListManager;
import com.justorm.crafter.api.CrafterContext;
import com.justorm.crafter.api.CrafterEventBus;
import com.justorm.crafter.api.CrafterLifecycleEvent;
import com.justorm.crafter.api.CrafterHooks;
import com.justorm.crafter.api.CrafterRegistryManager;
import com.justorm.crafter.api.CrafterMod;
import java.io.IOException;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Loads and initializes mods that implement the Crafter API. */
public final class CrafterModLoader {
    private static final List<LoadedMod> ACTIVE_MODS = new CopyOnWriteArrayList<>();
    private static volatile CrafterHooks ACTIVE_HOOKS;

    private CrafterModLoader() {
    }

    public static Result load(Path modsDirectory, String crafterVersion, Logger logger) throws IOException {
        CrafterEventBus eventBus = new CrafterEventBus();
        CrafterHooks hooks = new CrafterHooks();
        ACTIVE_HOOKS = hooks;
        CrafterRegistryManager registries = new CrafterRegistryManager();
        CrafterContext context = new CrafterContext() {
            @Override
            public Logger logger() {
                return logger;
            }

            @Override
            public String crafterVersion() {
                return crafterVersion;
            }

            @Override
            public Path modsDirectory() {
                return modsDirectory;
            }

            @Override
            public CrafterEventBus eventBus() {
                return eventBus;
            }

            @Override
            public CrafterHooks hooks() {
                return hooks;
            }

            @Override
            public CrafterRegistryManager registries() {
                return registries;
            }
        };

        logger.info("Discovering Crafter mods in " + modsDirectory.toAbsolutePath());
        hooks.fire(new CrafterHooks.Event(CrafterHooks.Point.DISCOVERY_STARTED, null, "Scanning mods directory"));
        eventBus.post(new CrafterLifecycleEvent(
                CrafterLifecycleEvent.Phase.DISCOVERY_STARTED, null, "Scanning mods directory"));
        List<ModMetadata> discovered = ModListManager.open(modsDirectory)
                .list("", ModListManager.Filter.ACTIVOS).stream()
                .map(ModListManager.Entry::metadata).toList();
        hooks.fire(new CrafterHooks.Event(CrafterHooks.Point.MODS_DISCOVERED, null,
                discovered.size() + " valid mod(s) found"));
        eventBus.post(new CrafterLifecycleEvent(
                CrafterLifecycleEvent.Phase.MODS_DISCOVERED, null,
                discovered.size() + " valid mod(s) found"));

        List<String> loaded = new ArrayList<>();
        List<String> failed = new ArrayList<>();
        ModDependencyResolver.Resolution resolution = ModDependencyResolver.resolve(discovered);

        for (ModMetadata metadata : resolution.blocked()) {
            String reason = resolution.reasons().getOrDefault(metadata.id(), "Duplicate mod ID");
            logger.warning("Skipping mod '" + metadata.id() + "': " + reason);
            failed.add(metadata.id());
            eventBus.post(new CrafterLifecycleEvent(
                    CrafterLifecycleEvent.Phase.MOD_FAILED, metadata.id(), reason));
        }

        for (ModMetadata metadata : resolution.ordered()) {
            List<String> unavailable = metadata.depends().stream()
                    .filter(dependency -> !loaded.contains(dependency))
                    .toList();
            if (!unavailable.isEmpty()) {
                String reason = "Required mod(s) did not initialize: " + String.join(", ", unavailable);
                logger.warning("Skipping mod '" + metadata.id() + "': " + reason);
                failed.add(metadata.id());
                eventBus.post(new CrafterLifecycleEvent(
                        CrafterLifecycleEvent.Phase.MOD_FAILED, metadata.id(), reason));
                continue;
            }

            URLClassLoader classLoader = null;
            CrafterMod mod = null;
            try {
                hooks.fire(new CrafterHooks.Event(CrafterHooks.Point.BEFORE_MOD_INITIALIZATION,
                        metadata.id(), metadata.name()));
                classLoader = new URLClassLoader(
                        new java.net.URL[] { metadata.file().toUri().toURL() },
                        CrafterMod.class.getClassLoader());
                Class<?> entrypointClass = Class.forName(metadata.entrypoint(), true, classLoader);
                if (!CrafterMod.class.isAssignableFrom(entrypointClass)) {
                    throw new IllegalArgumentException(
                            "Entrypoint must implement " + CrafterMod.class.getName());
                }

                mod = (CrafterMod) entrypointClass.getDeclaredConstructor().newInstance();
                mod.onInitialize(context);
                ACTIVE_MODS.add(new LoadedMod(mod, classLoader, context));
                loaded.add(metadata.id());
                logger.info("Initialized mod " + metadata.name() + " (" + metadata.id() + ")");
                eventBus.post(new CrafterLifecycleEvent(
                        CrafterLifecycleEvent.Phase.MOD_INITIALIZED, metadata.id(), metadata.name()));
                hooks.fire(new CrafterHooks.Event(CrafterHooks.Point.AFTER_MOD_INITIALIZATION,
                        metadata.id(), metadata.name()));
            } catch (Exception | LinkageError exception) {
                // Give a partially initialized mod a chance to release resources before
                // discarding its class loader.
                if (mod != null) {
                    try {
                        mod.onShutdown(context);
                    } catch (Exception | LinkageError cleanupException) {
                        exception.addSuppressed(cleanupException);
                        logger.log(Level.WARNING,
                                "Cleanup after failed initialization also failed for " + metadata.id(),
                                cleanupException);
                    }
                }
                if (classLoader != null) {
                    try {
                        classLoader.close();
                    } catch (IOException closeException) {
                        exception.addSuppressed(closeException);
                    }
                }
                failed.add(metadata.id());
                logger.log(Level.SEVERE, "Could not initialize mod " + metadata.id(), exception);
                eventBus.post(new CrafterLifecycleEvent(
                        CrafterLifecycleEvent.Phase.MOD_FAILED, metadata.id(), exception.toString()));
            }
        }

        registries.freezeAll();
        eventBus.post(new CrafterLifecycleEvent(
                CrafterLifecycleEvent.Phase.READY, null,
                loaded.size() + " loaded, " + failed.size() + " failed"));
        return new Result(List.copyOf(loaded), List.copyOf(failed));
    }

    /**
     * Shuts down initialized mods in reverse load order and releases their class loaders.
     * This method is safe to call more than once.
     */
    public static void fireHook(CrafterHooks.Event event) {
        CrafterHooks hooks = ACTIVE_HOOKS;
        if (hooks != null) {
            hooks.fire(event);
        }
    }

    public static synchronized void shutdown() {
        if (ACTIVE_MODS.isEmpty()) {
            CrafterHooks hooks = ACTIVE_HOOKS;
            if (hooks != null) {
                hooks.fire(new CrafterHooks.Event(CrafterHooks.Point.SHUTDOWN_COMPLETED, null,
                        "Crafter stopped"));
                hooks.close();
                ACTIVE_HOOKS = null;
            }
            return;
        }
        CrafterHooks hooks = ACTIVE_HOOKS;
        if (hooks != null) {
            hooks.fire(new CrafterHooks.Event(CrafterHooks.Point.GAME_STOPPING, null,
                    "Minecraft is stopping"));
        }
        List<CrafterHooks> shutdownHooks = ACTIVE_MODS.stream()
                .map(loadedMod -> loadedMod.context().hooks()).distinct().toList();
        shutdownHooks.forEach(hooks -> hooks.fire(new CrafterHooks.Event(
                CrafterHooks.Point.GAME_STOPPING, null, "Crafter is stopping")));
        List<CrafterEventBus> shutdownBuses = ACTIVE_MODS.stream()
                .map(loadedMod -> loadedMod.context().eventBus()).distinct().toList();
        postToActiveMods(new CrafterLifecycleEvent(
                CrafterLifecycleEvent.Phase.SHUTDOWN_STARTED, null, "Crafter is stopping"));

        for (int index = ACTIVE_MODS.size() - 1; index >= 0; index--) {
            LoadedMod loadedMod = ACTIVE_MODS.get(index);
            try {
                loadedMod.mod().onShutdown(loadedMod.context());
            } catch (Exception | LinkageError exception) {
                loadedMod.context().logger().log(
                        Level.SEVERE, "Could not shut down mod " + loadedMod.mod().getClass().getName(),
                        exception);
            } finally {
                postToActiveMods(new CrafterLifecycleEvent(
                        CrafterLifecycleEvent.Phase.MOD_SHUTDOWN,
                        loadedMod.mod().getClass().getName(), "Mod shutdown callback finished"));
                try {
                    loadedMod.classLoader().close();
                } catch (IOException exception) {
                    loadedMod.context().logger().log(
                            Level.WARNING, "Could not close class loader for "
                                    + loadedMod.mod().getClass().getName(), exception);
                }
                ACTIVE_MODS.remove(loadedMod);
            }
        }
        CrafterLifecycleEvent completed = new CrafterLifecycleEvent(
                CrafterLifecycleEvent.Phase.SHUTDOWN_COMPLETED, null, "All active mods stopped");
        shutdownBuses.forEach(eventBus -> {
            eventBus.post(completed);
            eventBus.close();
        });
        if (hooks != null) {
            hooks.fire(new CrafterHooks.Event(CrafterHooks.Point.SHUTDOWN_COMPLETED, null,
                    "All active mods stopped"));
            hooks.close();
            ACTIVE_HOOKS = null;
        }
    }

    private static void postToActiveMods(CrafterLifecycleEvent event) {
        Set<CrafterEventBus> notified = new HashSet<>();
        for (LoadedMod loadedMod : ACTIVE_MODS) {
            CrafterEventBus eventBus = loadedMod.context().eventBus();
            if (notified.add(eventBus)) {
                eventBus.post(event);
            }
        }
    }

    private record LoadedMod(CrafterMod mod, URLClassLoader classLoader, CrafterContext context) {
    }

    public record Result(List<String> loaded, List<String> failed) {
        public int loadedCount() {
            return loaded.size();
        }

        public int failedCount() {
            return failed.size();
        }
    }
}
