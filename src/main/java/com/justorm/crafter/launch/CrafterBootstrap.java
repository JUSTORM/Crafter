package com.justorm.crafter.launch;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.logging.Logger;

/**
 * Launcher entry point for the Crafter profile.
 * This milestone delegates to Minecraft unchanged; mod injection is not implemented yet.
 */
public final class CrafterBootstrap {
    private static final Logger LOGGER = Logger.getLogger("Crafter");

    private CrafterBootstrap() {
    }

    public static void main(String[] args) throws Throwable {
        LOGGER.info("Crafter bootstrap started. Mod runtime integration is not available in this milestone.");
        try {
            Class<?> minecraftMain = Class.forName("net.minecraft.client.main.Main");
            Method main = minecraftMain.getMethod("main", String[].class);
            main.invoke(null, (Object) args);
        } catch (InvocationTargetException exception) {
            throw exception.getCause();
        } catch (ClassNotFoundException exception) {
            throw new IllegalStateException(
                    "Minecraft main class was not found. Start this profile through the official Minecraft Launcher.",
                    exception);
        }
    }
}
