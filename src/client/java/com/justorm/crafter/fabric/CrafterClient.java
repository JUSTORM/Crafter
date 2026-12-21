package com.justorm.crafter.fabric;

import com.justorm.crafter.fabric.ui.CrafterModListMinecraftScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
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
                Button crafterButton = Button.builder(Component.literal("C"), button ->
                                client.gui.setScreen(new CrafterModListMinecraftScreen(screen)))
                        .bounds(x, y, 40, 40)
                        .build();
                crafterButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(
                        Component.literal("Crafter: Lista de mods")));
                net.fabricmc.fabric.api.client.screen.v1.Screens.getWidgets(screen).add(crafterButton);
            }
        });
    }
}
