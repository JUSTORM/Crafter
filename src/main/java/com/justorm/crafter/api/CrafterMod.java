package com.justorm.crafter.api;

/**
 * Entry point contract for mods built for the Crafter API.
 */
public interface CrafterMod {
    void onInitialize(CrafterContext context);

    /**
     * Called when Crafter is shutting down or unloading this mod.
     * Mods should release resources such as threads, listeners, and game hooks.
     */
    default void onShutdown(CrafterContext context) {
        // Optional lifecycle callback.
    }
}
