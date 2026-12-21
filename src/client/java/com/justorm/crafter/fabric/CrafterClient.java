package com.justorm.crafter.fabric;

import com.justorm.crafter.fabric.ui.CrafterModListMinecraftScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;

/** Client integration for the Crafter main-menu shortcut. */
public final class CrafterClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof TitleScreen) {
                // Minecraft 26.3's three utility icons occupy a 40px row.
                // Keep Crafter as the fourth compact icon, immediately beside Friends.
                int x = scaledWidth / 2 + 75;
                int y = scaledHeight - 120;
                Button crafterButton = Button.builder(Component.empty(), button ->
                                client.gui.setScreen(new CrafterModListMinecraftScreen(screen)))
                        .bounds(x, y, 40, 40)
                        .build();
                crafterButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(
                        Component.literal("Crafter: Lista de mods")));
                Screens.getWidgets(screen).add(crafterButton);

                // Pixel-style C mark drawn over the vanilla button surface.
                ScreenEvents.afterExtract(screen).register((current, graphics, mouseX, mouseY, delta) -> {
                    graphics.fill(x + 13, y + 10, x + 27, y + 14, 0xFF55DDE0);
                    graphics.fill(x + 10, y + 14, x + 14, y + 26, 0xFF55DDE0);
                    graphics.fill(x + 13, y + 26, x + 27, y + 30, 0xFF55DDE0);
                    graphics.fill(x + 24, y + 14, x + 28, y + 18, 0xFFB8FFFF);
                    graphics.fill(x + 24, y + 22, x + 28, y + 26, 0xFFB8FFFF);
                });
            }
        });
    }
}
