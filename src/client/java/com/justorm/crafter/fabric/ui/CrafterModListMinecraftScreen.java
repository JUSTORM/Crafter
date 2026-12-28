package com.justorm.crafter.fabric.ui;

import com.justorm.crafter.ModListManager;
import com.justorm.crafter.ModMetadata;
import com.justorm.crafter.fabric.FabricModCatalog;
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
    private static final int MAX_ROWS_PER_PAGE = 7;
    private static final int ROW_HEIGHT = 29;

    private final Screen previousScreen;
    private ModListManager manager;
    private EditBox searchBox;
    private Button filterButton;
    private Button previousPageButton;
    private Button nextPageButton;
    private Button closeButton;
    private final List<Button> modButtons = new ArrayList<>();
    private ModListManager.Filter filter = ModListManager.Filter.TODOS;
    private String search = "";
    private String status = "";
    private int page;
    private int pageCount = 1;
    private int rowsPerPage = MAX_ROWS_PER_PAGE;
    private int contentLeft;
    private int contentWidth;
    private int listTop;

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
        int panelWidth = Math.max(240, Math.min(470, width - 16));
        contentLeft = (width - panelWidth) / 2 + 18;
        contentWidth = panelWidth - 36;
        listTop = 96;
        rowsPerPage = Math.max(1, Math.min(MAX_ROWS_PER_PAGE, (height - 190) / ROW_HEIGHT));

        int gap = 8;
        int searchWidth = Math.max(100, (contentWidth - gap) * 3 / 5);
        int filterWidth = contentWidth - searchWidth - gap;

        searchBox = new EditBox(font, contentLeft, 58, searchWidth, 20,
                Component.literal("Buscar mods"));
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
        }).bounds(contentLeft + searchWidth + gap, 58, filterWidth, 20).build());

        int footerY = height - 34;
        int navWidth = Math.min(104, Math.max(72, (contentWidth - 12) / 3));
        previousPageButton = addRenderableWidget(Button.builder(Component.literal("< Anterior"), button -> {
            page = Math.max(0, page - 1);
            refreshModButtons();
        }).bounds(contentLeft, footerY, navWidth, 20).build());

        nextPageButton = addRenderableWidget(Button.builder(Component.literal("Siguiente >"), button -> {
            page = Math.min(pageCount - 1, page + 1);
            refreshModButtons();
        }).bounds(contentLeft + contentWidth - navWidth, footerY, navWidth, 20).build());

        int closeWidth = Math.max(70, contentWidth - (navWidth * 2) - 12);
        closeButton = addRenderableWidget(Button.builder(Component.literal("Cerrar"), button -> onClose())
                .bounds(contentLeft + (contentWidth - closeWidth) / 2, footerY, closeWidth, 20).build());

        refreshModButtons();
    }

    private Component filterLabel() {
        String label = switch (filter) {
            case TODOS -> "Todos";
            case ACTIVOS -> "Activos";
            case DESACTIVADOS -> "Desactivados";
        };
        return Component.literal("Filtro: " + label);
    }

    private void refreshModButtons() {
        for (Button button : modButtons) {
            removeWidget(button);
        }
        modButtons.clear();

        if (manager == null) {
            pageCount = 1;
            updateNavigation();
            return;
        }

        List<ModListManager.Entry> entries = manager.list(search, filter);
        pageCount = Math.max(1, (entries.size() + rowsPerPage - 1) / rowsPerPage);
        page = Math.min(page, pageCount - 1);
        int first = page * rowsPerPage;
        int last = Math.min(entries.size(), first + rowsPerPage);

        for (int index = first; index < last; index++) {
            ModListManager.Entry entry = entries.get(index);
            ModMetadata metadata = entry.metadata();
            String action = entry.enabled() ? "Desactivar" : "Activar";
            String label = metadata.name() + "  v" + metadata.version() + "   [" + action + "]";
            int row = index - first;
            Button button = Button.builder(Component.literal(label), pressed -> {
                try {
                    manager.setEnabled(metadata.id(), !manager.isEnabled(metadata.id()));
                    status = metadata.name() + (manager.isEnabled(metadata.id())
                            ? " activado." : " desactivado.");
                } catch (IOException exception) {
                    status = "No se pudo guardar: " + exception.getMessage();
                } catch (IllegalArgumentException exception) {
                    status = exception.getMessage();
                }
                refreshModButtons();
            }).bounds(contentLeft, listTop + row * ROW_HEIGHT, contentWidth, 24).build();
            modButtons.add(addRenderableWidget(button));
        }

        // Fabric Loader owns the lifecycle of Fabric mods. Show the mods it
        // really loaded, but do not pretend Crafter can unload them live.
        List<FabricModCatalog.Entry> fabricMods = FabricModCatalog.loadedMods().stream()
                .filter(mod -> !mod.id().equals("crafter"))
                .filter(mod -> search.isBlank()
                        || mod.name().toLowerCase(java.util.Locale.ROOT).contains(search.toLowerCase(java.util.Locale.ROOT))
                        || mod.id().toLowerCase(java.util.Locale.ROOT).contains(search.toLowerCase(java.util.Locale.ROOT)))
                .toList();
        int remainingRows = Math.max(0, rowsPerPage - (last - first));
        int fabricStart = listTop + (last - first) * ROW_HEIGHT;
        for (int index = 0; index < Math.min(remainingRows, fabricMods.size()); index++) {
            FabricModCatalog.Entry mod = fabricMods.get(index);
            String label = mod.name() + "  v" + mod.version() + "   [Fabric]";
            Button row = Button.builder(Component.literal(label), pressed -> {
                status = "Fabric gestiona este mod. Su estado cambia al modificar el perfil y reiniciar.";
            }).bounds(contentLeft, fabricStart + index * ROW_HEIGHT, contentWidth, 24).build();
            row.active = false;
            modButtons.add(addRenderableWidget(row));
        }

        if (entries.isEmpty() && fabricMods.isEmpty()) {
            status = search.isBlank()
                    ? "No se encontraron mods cargados por Fabric ni mods Crafter."
                    : "No se encontraron mods para esa búsqueda.";
        } else if (status.startsWith("No se encontraron mods")) {
            status = "";
        }

        updateNavigation();
    }

    private void updateNavigation() {
        if (previousPageButton != null) {
            previousPageButton.active = page > 0;
        }
        if (nextPageButton != null) {
            nextPageButton.active = page + 1 < pageCount;
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int panelWidth = Math.max(240, Math.min(470, width - 16));
        int left = (width - panelWidth) / 2;
        int right = left + panelWidth;

        // Translucent panel is drawn before the widgets so controls remain crisp and clickable.
        graphics.fill(left, 12, right, height - 10, 0xB8000000);
        graphics.fill(left + 1, 12, right - 1, 13, 0x55FFFFFF);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        graphics.centeredText(font, title, width / 2, 25, 0xFFFFFFFF);
        graphics.text(font, "Buscar mods", contentLeft, 44, 0xFFFFFFFF);
        graphics.text(font, "Mods Crafter y mods cargados por Fabric.", contentLeft, 84, 0xFFDDDDDD);
        graphics.text(font, "Los mods [Fabric] los administra Fabric Loader.", contentLeft, 96, 0xFFBDBDBD);
        graphics.text(font, "Los archivos .jar no se eliminan.", contentLeft, height - 52, 0xFFBDBDBD);

        if (manager != null && manager.list(search, filter).isEmpty()) {
            graphics.centeredText(font, Component.literal("No hay resultados"), width / 2, 137, 0xFFFFFFFF);
        }
        if (pageCount > 1) {
            graphics.centeredText(font, Component.literal("Página " + (page + 1) + " de " + pageCount),
                    width / 2, height - 66, 0xFFDDDDDD);
        }
        if (!status.isBlank()) {
            graphics.centeredText(font, Component.literal(status), width / 2, height - 78, 0xFFFFD56A);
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
