package com.justorm.crafter.api;

/**
 * Entry point contract for mods built for the Crafter API.
 * Runtime invocation will be added in a later milestone.
 */
public interface CrafterMod {
    void onInitialize(CrafterContext context);
}
