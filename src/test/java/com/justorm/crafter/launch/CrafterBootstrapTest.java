package com.justorm.crafter.launch;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class CrafterBootstrapTest {
    @Test
    void readsSeparateGameDirectoryArgument() {
        assertEquals(Path.of("D:/Minecraft/Instance"), CrafterBootstrap.gameDirectory(
                new String[] {"--username", "Player", "--gameDir", "D:/Minecraft/Instance"}));
    }

    @Test
    void readsEqualsGameDirectoryArgument() {
        assertEquals(Path.of("/games/test"), CrafterBootstrap.gameDirectory(
                new String[] {"--gameDir=/games/test", "--version", "crafter-26.3"}));
    }

    @Test
    void fallsBackToWorkingDirectoryWhenLauncherOmitsGameDirectory() {
        assertEquals(Path.of(System.getProperty("user.dir", ".")),
                CrafterBootstrap.gameDirectory(new String[] {"--username", "Player"}));
    }
}
