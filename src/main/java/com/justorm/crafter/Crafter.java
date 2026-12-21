package com.justorm.crafter;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.logging.Logger;

/** Standalone bootstrap for the first Crafter development milestone. */
public final class Crafter {
    public static final String VERSION = "0.1.0";
    private static final Logger LOGGER = Logger.getLogger("Crafter");

    private Crafter() {
    }

    public static void main(String[] args) {
        Path modsDirectory = args.length > 0 ? Path.of(args[0]) : Path.of("mods");
        LOGGER.info("Crafter " + VERSION + " starting.");
        LOGGER.info("Scanning mod directory: " + modsDirectory.toAbsolutePath());

        try {
            var mods = ModDiscovery.discover(modsDirectory);
            Set<String> ids = new HashSet<>();
            for (ModMetadata mod : mods) {
                if (!ids.add(mod.id())) {
                    LOGGER.warning("Duplicate mod id '" + mod.id() + "' in " + mod.file());
                    continue;
                }
                LOGGER.info("Found mod: " + mod.name() + " (" + mod.id() + ") v" + mod.version());
            }
            LOGGER.info("Discovery complete. Valid Crafter mods: " + ids.size());
            LOGGER.info("This milestone discovers mods only; Minecraft runtime loading is not implemented yet.");
        } catch (Exception exception) {
            LOGGER.severe("Could not scan mods directory: " + exception.getMessage());
        }
    }
}
