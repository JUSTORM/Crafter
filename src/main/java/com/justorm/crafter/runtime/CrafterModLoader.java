package com.justorm.crafter.runtime;

import com.justorm.crafter.ModDiscovery;
import com.justorm.crafter.ModMetadata;
import com.justorm.crafter.api.CrafterContext;
import com.justorm.crafter.api.CrafterMod;
import java.io.IOException;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Loads and initializes mods that implement the Crafter API. */
public final class CrafterModLoader {
    private static final List<URLClassLoader> ACTIVE_CLASS_LOADERS = new ArrayList<>();
    private static final List<CrafterMod> ACTIVE_MODS = new ArrayList<>();

    private CrafterModLoader() {
    }

    public static Result load(Path modsDirectory, String crafterVersion, Logger logger) throws IOException {
        List<ModMetadata> discovered = ModDiscovery.discover(modsDirectory);
        List<String> loaded = new ArrayList<>();
        List<String> failed = new ArrayList<>();
        Set<String> ids = new HashSet<>();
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
        };

        for (ModMetadata metadata : discovered) {
            if (!ids.add(metadata.id())) {
                logger.warning("Skipping duplicate mod id '" + metadata.id() + "' from " + metadata.file());
                failed.add(metadata.id());
                continue;
            }
            try {
                URLClassLoader classLoader = new URLClassLoader(
                        new java.net.URL[] { metadata.file().toUri().toURL() },
                        CrafterMod.class.getClassLoader());
                Class<?> entrypointClass = Class.forName(metadata.entrypoint(), true, classLoader);
                if (!CrafterMod.class.isAssignableFrom(entrypointClass)) {
                    classLoader.close();
                    throw new IllegalArgumentException(
                            "Entrypoint must implement " + CrafterMod.class.getName());
                }
                CrafterMod mod = (CrafterMod) entrypointClass.getDeclaredConstructor().newInstance();
                mod.onInitialize(context);
                ACTIVE_CLASS_LOADERS.add(classLoader);
                ACTIVE_MODS.add(mod);
                loaded.add(metadata.id());
                logger.info("Initialized mod " + metadata.name() + " (" + metadata.id() + ")");
            } catch (Exception | LinkageError exception) {
                failed.add(metadata.id());
                logger.log(Level.SEVERE, "Could not initialize mod " + metadata.id(), exception);
            }
        }
        return new Result(List.copyOf(loaded), List.copyOf(failed));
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
