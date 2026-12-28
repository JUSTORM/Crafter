package com.justorm.crafter.api;

import java.nio.file.Path;
import java.util.logging.Logger;

/** Services exposed by the Crafter runtime to a native Crafter mod. */
public interface CrafterContext {
    Logger logger();
    String crafterVersion();
    Path modsDirectory();
    CrafterEventBus eventBus();
    CrafterHooks hooks();
    CrafterRegistryManager registries();
}
