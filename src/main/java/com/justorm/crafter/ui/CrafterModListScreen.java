package com.justorm.crafter.ui;

import com.justorm.crafter.ModListManager;
import com.justorm.crafter.ModMetadata;
import java.io.IOException;
import java.util.List;
import java.util.Objects;

/**
 * Spanish, translucent Mod List presentation/controller.
 *
 * The Minecraft-version-specific Screen adapter delegates its drawing and input
 * to this class. Keeping layout and actions here avoids tying the core to one
 * loader's mappings.
 */
public final class CrafterModListScreen {
    public static final String TITLE = "Lista de mods";
    public static final String SEARCH_PLACEHOLDER = "Buscar mods...";
    public static final String ACCEPT = "Aceptar";
    public static final String DISABLE = "Desactivar";
    public static final String ENABLE = "Activar";
    public static final String FILTER_ALL = "Todos los mods";
    public static final String FILTER_ACTIVE = "Mods activos";
    public static final String FILTER_DISABLED = "Mods desactivados";

    public enum Filter {
        TODOS("Todos los mods", ModListManager.Filter.TODOS),
        ACTIVOS("Mods activos", ModListManager.Filter.ACTIVOS),
        DESACTIVADOS("Mods desactivados", ModListManager.Filter.DESACTIVADOS);

        private final String label;
        private final ModListManager.Filter managerFilter;

        Filter(String label, ModListManager.Filter managerFilter) {
            this.label = label;
            this.managerFilter = managerFilter;
        }

        public String label() {
            return label;
        }
    }

    public record Layout(int left, int top, int width, int height, int footerHeight,
            int listWidth, int dividerWidth) {
        public static Layout centered(int screenWidth, int screenHeight) {
            int width = Math.min(1040, Math.max(420, screenWidth - 40));
            int height = Math.min(620, Math.max(300, screenHeight - 70));
            int left = (screenWidth - width) / 2;
            int top = (screenHeight - height) / 2;
            return new Layout(left, top, width, height, 48, (int) (width * 0.47), 4);
        }
    }

    /** Rendering contract implemented by the Minecraft 26.3 client adapter. */
    public interface Canvas {
        void translucentPanel(int x, int y, int width, int height, int opacity);
        void title(String text, int x, int y);
        void filter(String text, int x, int y, int width, int height, boolean selected);
        void search(String placeholder, String value, int x, int y, int width, int height);
        void modRow(String name, String version, String id, int x, int y,
                int width, int height, boolean selected, boolean enabled);
        void modDetails(String name, String version, String id, String description,
                String author, int x, int y, int width, int height);
        void button(String label, int x, int y, int width, int height, boolean enabled);
        void separator(int x, int y, int width);
        void emptyMessage(String message, int x, int y);
    }

    private final ModListManager manager;
    private Filter filter = Filter.TODOS;
    private String search = "";
    private String selectedId;
    private int scrollOffset;

    public CrafterModListScreen(ModListManager manager) {
        this.manager = Objects.requireNonNull(manager, "manager");
    }

    public List<ModListManager.Entry> visibleMods() {
        return manager.list(search, filter.managerFilter);
    }

    public void setSearch(String search) {
        this.search = search == null ? "" : search;
        this.scrollOffset = 0;
    }

    public String search() {
        return search;
    }

    public void setFilter(Filter filter) {
        this.filter = Objects.requireNonNull(filter, "filter");
        this.scrollOffset = 0;
    }

    public Filter filter() {
        return filter;
    }

    public void select(String modId) {
        selectedId = visibleMods().stream()
                .map(ModListManager.Entry::metadata)
                .filter(mod -> mod.id().equals(modId))
                .map(ModMetadata::id)
                .findFirst().orElse(null);
    }

    public String selectedId() {
        return selectedId;
    }

    public void scroll(int rows) {
        int max = Math.max(0, visibleMods().size() - 1);
        scrollOffset = Math.max(0, Math.min(max, scrollOffset + rows));
    }

    public int scrollOffset() {
        return scrollOffset;
    }

    /** Only player-installed mods are represented by ModListManager entries. */
    public void toggleSelected() throws IOException {
        if (selectedId == null) {
            return;
        }
        manager.setEnabled(selectedId, !manager.isEnabled(selectedId));
    }

    public String selectedActionLabel() {
        if (selectedId == null) {
            return DISABLE;
        }
        return manager.isEnabled(selectedId) ? DISABLE : ENABLE;
    }

    public void render(Canvas canvas, int screenWidth, int screenHeight) {
        Layout layout = Layout.centered(screenWidth, screenHeight);
        int x = layout.left();
        int y = layout.top();
        int contentBottom = y + layout.height() - layout.footerHeight();

        // A light alpha lets the Minecraft world remain visible behind the menu.
        canvas.translucentPanel(x, y, layout.width(), layout.height(), 174);
        canvas.title(TITLE, x + 22, y + 18);
        canvas.filter(filter.label(), x + layout.width() - 390, y + 12, 170, 32, true);
        canvas.search(SEARCH_PLACEHOLDER, search, x + layout.width() - 208, y + 12, 186, 32);
        canvas.separator(x + 12, y + 56, layout.width() - 24);

        int listX = x + 14;
        int listY = y + 68;
        int listHeight = contentBottom - listY - 12;
        int rowHeight = 58;
        List<ModListManager.Entry> entries = visibleMods();
        if (entries.isEmpty()) {
            canvas.emptyMessage("No se encontraron mods", listX + 18, listY + 20);
        } else {
            int maxRows = Math.max(1, listHeight / rowHeight);
            int end = Math.min(entries.size(), scrollOffset + maxRows);
            for (int i = scrollOffset; i < end; i++) {
                ModListManager.Entry entry = entries.get(i);
                ModMetadata metadata = entry.metadata();
                canvas.modRow(metadata.name(), "v" + metadata.version(), metadata.id(),
                        listX, listY + (i - scrollOffset) * rowHeight,
                        layout.listWidth() - 18, rowHeight - 4,
                        metadata.id().equals(selectedId), entry.enabled());
            }
        }

        int detailsX = listX + layout.listWidth() + layout.dividerWidth();
        int detailsWidth = x + layout.width() - detailsX - 14;
        canvas.separator(detailsX - 8, listY, 1);
        ModMetadata selected = entries.stream()
                .map(ModListManager.Entry::metadata)
                .filter(mod -> mod.id().equals(selectedId))
                .findFirst().orElse(null);
        if (selected != null) {
            canvas.modDetails(selected.name(), selected.version(), selected.id(),
                    "Mod instalado por el jugador.", "Desconocido",
                    detailsX + 14, listY + 8, detailsWidth - 20, listHeight - 16);
        } else {
            canvas.emptyMessage("Selecciona un mod para ver sus detalles",
                    detailsX + 14, listY + 20);
        }

        int buttonY = y + layout.height() - 40;
        canvas.button(selectedActionLabel(), x + layout.width() - 218, buttonY, 96, 28,
                selected != null);
        canvas.button(ACCEPT, x + layout.width() - 112, buttonY, 96, 28, true);
    }
}
