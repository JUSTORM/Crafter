package com.justorm.crafter.api;

/** Lifecycle notifications emitted by the Crafter runtime. */
public record CrafterLifecycleEvent(Phase phase, String modId, String message) {
    public enum Phase {
        DISCOVERY_STARTED,
        MODS_DISCOVERED,
        MOD_INITIALIZED,
        MOD_FAILED,
        READY,
        SHUTDOWN_STARTED,
        MOD_SHUTDOWN,
        SHUTDOWN_COMPLETED
    }
}
