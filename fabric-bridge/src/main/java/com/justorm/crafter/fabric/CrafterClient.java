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
import net.minecraft.resources.ResourceLocation;

/** Client integration for the Crafter main-menu shortcut. */
public final class CrafterClient implements ClientModInitializer {
    private static final int ICON_GAP = 4;
    private static final ResourceLocation CRAFTER_LOGO = ResourceLocation.fromNamespaceAndPath(
            "crafter_fabric_bridge", "textures/gui/crafter_logo.png");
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
        // Exact Crafter logo supplied by JUSTORM, scaled to the vanilla button.
        graphics.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,
                CRAFTER_LOGO, left, top, 0.0F, 0.0F, size, size, 64, 64);
    }
}
