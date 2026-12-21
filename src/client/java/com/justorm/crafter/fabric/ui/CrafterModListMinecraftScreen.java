package com.justorm.crafter.fabric.ui;

import com.justorm.crafter.ModListManager;
import com.justorm.crafter.ModMetadata;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Actual Minecraft 26.3 screen backed by Crafter's persistent mod-list manager. */
public final class CrafterModListMinecraftScreen extends Screen {
    private static final int ROWS_PER_PAGE = 7;

    private final Screen previousScreen;
    private ModListManager manager;
    private EditBox searchBox;
    private Button filterButton;
    private Button previousPageButton;
    private Button nextPageButton;
    private final List<Button> modButtons = new ArrayList<>();
    private ModListManager.Filter filter = ModListManager.Filter.TODOS;
    private String search = "";
    private String status = "";
    private int page;

    public CrafterModListMinecraftScreen(Screen previousScreen) {
        super(Component.literal("Lista de mods"));
        this.previousScreen = previousScreen;
        try {
            this.manager = ModListManager.open(Path.of("mods"));
        } catch (IOException exception) {
            this.status = "No se pudo leer la carpeta mods: " + exception.getMessage();
        }
    }

    @Override
    protected void init() {
        int center = width / 2;
        searchBox = new EditBox(font, center - 210, 58, 250, 20,
                Component.literal("Buscar mods..."));
        searchBox.setHint(Component.literal("Buscar mods..."));
        searchBox.setValue(search);
        searchBox.setResponder(value -> {
            search = value;
            page = 0;
            refreshModButtons();
        });
        addRenderableWidget(searchBox);

        filterButton = addRenderableWidget(Button.builder(filterLabel(), button -> {
            ModListManager.Filter[] filters = ModListManager.Filter.values();
            filter = filters[(filter.ordinal() + 1) % filters.length];
            page = 0;
            filterButton.setMessage(filterLabel());
            refreshModButtons();
        }).bounds(center + 50, 58, 160, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Cerrar"), button -> onClose())
                .bounds(center - 100, height - 34, 200, 20).build());

        previousPageButton = addRenderableWidget(Button.builder(Component.literal("< Anterior"), button -> {
            page = Math.max(0, page - 1);
            refreshModButtons();
        }).bounds(center - 210, height - 34, 100, 20).build());

        nextPageButton = addRenderableWidget(Button.builder(Component.literal("Siguiente >"), button -> {
            page++;
            refreshModButtons();
        }).bounds(center + 110, height - 34, 100, 20).build());

        refreshModButtons();
    }

    private Component filterLabel() {
        String label = switch (filter) {
            case TODOS -> "Filtro: Todos los mods";
            case ACTIVOS -> "Filtro: Mods activos";
            case DESACTIVADOS -> "Filtro: Mods desactivados";
        };
        return Component.literal(label);
    }

    private void refreshModButtons() {
        for (Button button : modButtons) {
            removeWidget(button);
        }
        modButtons.clear();

        if (manager == null) {
            return;
        }

        List<ModListManager.Entry> entries = manager.list(search, filter);
        int pages = Math.max(1, (entries.size() + ROWS_PER_PAGE - 1) / ROWS_PER_PAGE);
        page = Math.min(page, pages - 1);
        int first = page * ROWS_PER_PAGE;
        int last = Math.min(entries.size(), first + ROWS_PER_PAGE);
        int center = width / 2;

        for (int index = first; index < last; index++) {
            ModListManager.Entry entry = entries.get(index);
            ModMetadata metadata = entry.metadata();
            String action = entry.enabled() ? "Desactivar" : "Activar";
            String label = metadata.name() + "  v" + metadata.version() + "  [" + action + "]";
            int row = index - first;
            Button button = Button.builder(Component.literal(label), pressed -> {
                try {
                    manager.setEnabled(metadata.id(), !manager.isEnabled(metadata.id()));
                    status = metadata.name() + (manager.isEnabled(metadata.id())
                            ? " activado." : " desactivado.");
                } catch (IOException exception) {
                    status = "No se pudo guardar el estado: " + exception.getMessage();
                }
                refreshModButtons();
            }).bounds(center - 210, 94 + row * 30, 420, 24).build();
            modButtons.add(addRenderableWidget(button));
        }

        previousPageButton.active = page > 0;
        nextPageButton.active = page + 1 < pages;
        if (entries.isEmpty()) {
            status = search.isBlank() ? "No hay mods compatibles en la carpeta mods."
                    : "No se encontraron mods.";
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int left = Math.max(8, (width - 470) / 2);
        int right = Math.min(width - 8, left + 470);
        // Draw the translucent panel first so it stays behind every interactive widget.
        graphics.fill(left, 12, right, height - 10, 0xB8000000);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(font, title, width / 2, 25, 0xFFFFFFFF);
        graphics.text(font, "Buscar mods", width / 2 - 210, 44, 0xFFFFFFFF);
        graphics.text(font, "Pulsa un mod para activarlo o desactivarlo. El archivo .jar se conserva.",
                width / 2 - 210, height - 52, 0xFFDDDDDD);
        if (!status.isBlank()) {
            graphics.centeredText(font, Component.literal(status), width / 2, height - 66, 0xFFFFD56A);
        }
        if (manager != null && manager.list(search, filter).isEmpty()) {
            graphics.centeredText(font, Component.literal("No hay resultados"), width / 2, 135, 0xFFFFFFFF);
        }
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(previousScreen);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
