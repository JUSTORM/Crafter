package com.justorm.crafter.fabric;

import com.justorm.crafter.fabric.ui.CrafterModListMinecraftScreen;
import com.justorm.crafter.api.CrafterHooks;
import com.justorm.crafter.runtime.CrafterModLoader;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;

/** Client integration for the Crafter main-menu shortcut. */
public final class CrafterClient implements ClientModInitializer {
    private static final int ICON_GAP = 4;
    private static boolean gameReadyNotified;

    @Override
    public void onInitializeClient() {
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (!(screen instanceof TitleScreen)) {
                return;
            }
            if (!gameReadyNotified) {
                gameReadyNotified = true;
                CrafterModLoader.fireHook(new CrafterHooks.Event(
                        CrafterHooks.Point.GAME_READY, null, "Minecraft title screen initialized"));
            }

            // Anchor Crafter to Minecraft's actual Friends icon so the shortcut
            // stays aligned when the window size or GUI scale changes.
            AbstractWidget friendsButton = Screens.getWidgets(screen).stream()
                    .filter(widget -> widget.getClass().getSimpleName().contains("Friends"))
                    .findFirst()
                    .orElse(null);

            int buttonWidth = friendsButton != null ? friendsButton.getWidth() : 20;
            int buttonHeight = friendsButton != null ? friendsButton.getHeight() : 20;
            int x = friendsButton != null
                    ? friendsButton.getX() + friendsButton.getWidth() + ICON_GAP
                    : scaledWidth / 2 + 105;
            int y = friendsButton != null ? friendsButton.getY() : scaledHeight - 120;

            if (x + buttonWidth > scaledWidth - 4) {
                x = Math.max(4, friendsButton != null
                        ? friendsButton.getX() - buttonWidth - ICON_GAP
                        : scaledWidth / 2 - 125);
            }

            final int buttonX = x;
            final int buttonY = y;
            Button crafterButton = Button.builder(Component.empty(), button ->
                            client.gui.setScreen(new CrafterModListMinecraftScreen(screen)))
                    .bounds(buttonX, buttonY, buttonWidth, buttonHeight)
                    .build();
            crafterButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(
                    Component.literal("Crafter: Lista de mods")));
            Screens.getWidgets(screen).add(crafterButton);

            ScreenEvents.afterExtract(screen).register((current, graphics, mouseX, mouseY, delta) ->
                    drawCrafterEmblem(graphics, buttonX, buttonY, buttonWidth, buttonHeight));
        });
    }

    private static void drawCrafterEmblem(
            net.minecraft.client.gui.GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
        int size = Math.min(width, height);
        int left = x + (width - size) / 2;
        int top = y + (height - size) / 2;

        // Pixel-art leather inventory plate with a metal frame and nine slots.
        graphics.fill(left + 1, top + 1, left + size - 1, top + size - 1, 0xFF292521);
        graphics.fill(left + 2, top + 2, left + size - 2, top + size - 2, 0xFF8B633D);
        graphics.fill(left + 3, top + 3, left + size - 3, top + size - 3, 0xFFB77A43);
        graphics.fill(left + 3, top + 2, left + size - 3, top + 4, 0xFFC1B7A2);
        graphics.fill(left + 3, top + size - 4, left + size - 3, top + size - 2, 0xFF494640);
        graphics.fill(left + 2, top + 4, left + 4, top + size - 4, 0xFF77736B);
        graphics.fill(left + size - 4, top + 4, left + size - 2, top + size - 4, 0xFF77736B);

        int slot = Math.max(2, (size - 10) / 3);
        int gridSize = slot * 3;
        int startX = left + (size - gridSize) / 2;
        int startY = top + (size - gridSize) / 2;
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 3; column++) {
                int slotX = startX + column * slot;
                int slotY = startY + row * slot;
                graphics.fill(slotX, slotY, slotX + slot, slotY + slot, 0xFF393A38);
                if (slot > 2) {
                    graphics.fill(slotX + 1, slotY + 1, slotX + slot - 1, slotY + slot - 1, 0xFF242524);
                }
            }
        }

        graphics.fill(left + 2, top + 2, left + 4, top + 4, 0xFFD5C8AE);
        graphics.fill(left + size - 4, top + 2, left + size - 2, top + 4, 0xFFD5C8AE);
        graphics.fill(left + 2, top + size - 4, left + 4, top + size - 2, 0xFFD5C8AE);
        graphics.fill(left + size - 4, top + size - 4, left + size - 2, top + size - 2, 0xFFD5C8AE);
    }
}
