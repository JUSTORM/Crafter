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

                // Crafter ModLoader emblem: leather plate, metal frame and a 3x3 slot grid.
                // Drawn as pixel rectangles so it stays crisp at Minecraft GUI scale.
                ScreenEvents.afterExtract(screen).register((current, graphics, mouseX, mouseY, delta) -> {
                    int left = x + 5;
                    int top = y + 5;
                    graphics.fill(left, top, left + 30, top + 30, 0xFF292521);
                    graphics.fill(left + 2, top + 2, left + 28, top + 28, 0xFF8B633D);
                    graphics.fill(left + 4, top + 4, left + 26, top + 26, 0xFFB77A43);
                    // Metallic octagonal-style frame.
                    graphics.fill(left + 4, top + 2, left + 26, top + 5, 0xFF77736B);
                    graphics.fill(left + 4, top + 25, left + 26, top + 28, 0xFF77736B);
                    graphics.fill(left + 2, top + 5, left + 5, top + 25, 0xFF77736B);
                    graphics.fill(left + 25, top + 5, left + 28, top + 25, 0xFF77736B);
                    graphics.fill(left + 5, top + 3, left + 25, top + 4, 0xFFC1B7A2);
                    graphics.fill(left + 5, top + 26, left + 25, top + 27, 0xFF494640);
                    // Nine recessed slots and their metal borders.
                    for (int row = 0; row < 3; row++) {
                        for (int column = 0; column < 3; column++) {
                            int slotX = left + 8 + column * 6;
                            int slotY = top + 8 + row * 6;
                            graphics.fill(slotX, slotY, slotX + 5, slotY + 5, 0xFF4A4945);
                            graphics.fill(slotX + 1, slotY + 1, slotX + 4, slotY + 4, 0xFF292A29);
                            graphics.fill(slotX + 1, slotY + 1, slotX + 3, slotY + 2, 0xFF8D8980);
                        }
                    }
                    // Corner rivets.
                    graphics.fill(left + 3, top + 3, left + 5, top + 5, 0xFFD5C8AE);
                    graphics.fill(left + 25, top + 3, left + 27, top + 5, 0xFFD5C8AE);
                    graphics.fill(left + 3, top + 25, left + 5, top + 27, 0xFFD5C8AE);
                    graphics.fill(left + 25, top + 25, left + 27, top + 27, 0xFFD5C8AE);
                });
            }
        });
    }
}
