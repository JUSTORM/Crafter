package com.justorm.crafter.launch;

import com.justorm.crafter.Crafter;
import com.justorm.crafter.runtime.CrafterModLoader;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.logging.Logger;

/** Launcher entry point: initializes Crafter mods, then starts vanilla Minecraft. */
public final class CrafterBootstrap {
    private static final Logger LOGGER = Logger.getLogger("Crafter");

    private CrafterBootstrap() {
    }

    public static void main(String[] args) throws Throwable {
        Path modsDirectory = Path.of("mods");
        LOGGER.info("Crafter " + Crafter.VERSION + " starting.");
        CrafterModLoader.Result result = CrafterModLoader.load(modsDirectory, Crafter.VERSION, LOGGER);
        LOGGER.info("Crafter mod initialization finished: " + result.loadedCount()
                + " loaded, " + result.failedCount() + " failed.");

        Runtime.getRuntime().addShutdownHook(
                new Thread(CrafterModLoader::shutdown, "Crafter-Mod-Shutdown"));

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
