package com.justorm.crafter.ui;

import com.justorm.crafter.CrafterCustomizer;
import com.justorm.crafter.CrafterCustomizer.Preset;
import com.justorm.crafter.CrafterCustomizer.Settings;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Objects;

/**
 * UI-facing controller contract for the Crafter Customizer.
 * A Minecraft-version-specific screen can render these values without
 * coupling the core customization model to Minecraft mappings.
 */
public final class CrafterCustomizerScreen {
    public static final String TITLE = "Personalizar Crafter";
    public static final String ACCENT_LABEL = "Color principal";
    public static final String PANEL_LABEL = "Color del panel";
    public static final String OPACITY_LABEL = "Transparencia";
    public static final String SCALE_LABEL = "Tamaño de interfaz";
    public static final String TRANSPARENCY_LABEL = "Paneles transparentes";
    public static final String SAVE_LABEL = "Guardar";
    public static final String RESET_LABEL = "Restablecer";

    public interface Canvas {
        void panel(int x, int y, int width, int height, int rgb, int opacity);
        void title(String text, int x, int y);
        void colorOption(String label, int rgb, int x, int y, int width);
        void slider(String label, double value, double minimum, double maximum,
                int x, int y, int width);
        void toggle(String label, boolean value, int x, int y);
        void preset(String label, int x, int y, boolean selected);
        void button(String label, int x, int y, int width, int height, boolean enabled);
        void preview(String label, Settings settings, int x, int y, int width, int height);
    }

    private final Path gameDirectory;
    private Settings settings;
    private Preset selectedPreset;

    public CrafterCustomizerScreen(Path gameDirectory) throws IOException {
        this.gameDirectory = Objects.requireNonNull(gameDirectory, "gameDirectory");
        this.settings = CrafterCustomizer.load(gameDirectory);
        this.selectedPreset = null;
    }

    public Settings settings() {
        return settings;
    }

    public void applyPreset(Preset preset) {
        selectedPreset = Objects.requireNonNull(preset, "preset");
        settings = preset.settings();
    }

    public void setAccentColor(int rgb) {
        settings = new Settings(rgb, settings.panelColor(), settings.panelOpacity(),
                settings.uiScale(), settings.useTransparentPanels());
        selectedPreset = null;
    }

    public void setPanelColor(int rgb) {
        settings = new Settings(settings.accentColor(), rgb, settings.panelOpacity(),
                settings.uiScale(), settings.useTransparentPanels());
        selectedPreset = null;
    }

    public void setPanelOpacity(int opacity) {
        settings = new Settings(settings.accentColor(), settings.panelColor(), opacity,
                settings.uiScale(), settings.useTransparentPanels());
        selectedPreset = null;
    }

    public void setUiScale(double scale) {
        settings = new Settings(settings.accentColor(), settings.panelColor(),
                settings.panelOpacity(), scale, settings.useTransparentPanels());
        selectedPreset = null;
    }

    public void setTransparentPanels(boolean enabled) {
        settings = new Settings(settings.accentColor(), settings.panelColor(),
                settings.panelOpacity(), settings.uiScale(), enabled);
        selectedPreset = null;
    }

    public void reset() {
        settings = Settings.defaults();
        selectedPreset = Preset.CRAFTER;
    }

    public void save() throws IOException {
        CrafterCustomizer.save(gameDirectory, settings);
    }

    public void render(Canvas canvas, int screenWidth, int screenHeight) {
        int width = Math.min(760, screenWidth - 32);
        int height = Math.min(520, screenHeight - 32);
        int x = (screenWidth - width) / 2;
        int y = (screenHeight - height) / 2;
        canvas.panel(x, y, width, height, settings.panelColor(), settings.panelOpacity());
        canvas.title(TITLE, x + 20, y + 18);

        int left = x + 24;
        int row = y + 66;
        canvas.colorOption(ACCENT_LABEL, settings.accentColor(), left, row, 300);
        canvas.colorOption(PANEL_LABEL, settings.panelColor(), left, row + 48, 300);
        canvas.slider(OPACITY_LABEL, settings.panelOpacity(), 80, 255, left, row + 108, 300);
        canvas.slider(SCALE_LABEL, settings.uiScale(), 0.75, 1.5, left, row + 168, 300);
        canvas.toggle(TRANSPARENCY_LABEL, settings.useTransparentPanels(), left, row + 228);

        int presetX = x + width - 220;
        int presetY = row;
        for (Preset preset : Preset.values()) {
            canvas.preset(preset.name(), presetX, presetY,
                    selectedPreset == preset);
            presetY += 38;
        }
        canvas.preview("Vista previa", settings, presetX, presetY + 10, 184, 100);
        canvas.button(RESET_LABEL, x + width - 210, y + height - 48, 88, 28, true);
        canvas.button(SAVE_LABEL, x + width - 112, y + height - 48, 88, 28, true);
    }
}
