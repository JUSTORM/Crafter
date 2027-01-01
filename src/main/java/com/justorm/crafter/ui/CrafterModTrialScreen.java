package com.justorm.crafter.ui;

import com.justorm.crafter.CrafterModTrial;
import com.justorm.crafter.CrafterModTrial.Status;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Objects;

/** Presentation/controller contract for the five-minute monthly Mod Trial. */
public final class CrafterModTrialScreen {
    public static final String TITLE = "Crafter Mod Trial";
    public static final String DESCRIPTION =
            "Prueba mods durante un máximo de 5 minutos por mes. El tiempo no se acumula.";
    public static final String START = "Iniciar prueba";
    public static final String STOP = "Terminar prueba";

    public interface Canvas {
        void panel(int x, int y, int width, int height, int opacity);
        void title(String text, int x, int y);
        void description(String text, int x, int y, int width);
        void timeRemaining(String label, long seconds, int x, int y);
        void status(String text, int x, int y);
        void button(String label, int x, int y, int width, int height, boolean enabled);
    }

    private final Path gameDirectory;
    private Status status;
    private Path selectedPendingJar;

    public CrafterModTrialScreen(Path gameDirectory) throws IOException {
        this.gameDirectory = Objects.requireNonNull(gameDirectory, "gameDirectory");
        this.status = CrafterModTrial.status(gameDirectory);
    }

    /** Only accepts a JAR from Mod Store's pending download folder. */
    public void selectPendingMod(Path jar) {
        selectedPendingJar = Objects.requireNonNull(jar, "jar");
    }

    public Status refresh() throws IOException {
        status = CrafterModTrial.status(gameDirectory);
        return status;
    }

    public Status start() throws IOException, InterruptedException {
        if (selectedPendingJar == null) {
            throw new IllegalStateException("Primero selecciona un mod descargado desde Crafter Mod Store.");
        }
        status = CrafterModTrial.start(selectedPendingJar, gameDirectory);
        return status;
    }

    public Status stop() throws IOException {
        status = CrafterModTrial.stop();
        return status;
    }

    public Status status() {
        return status;
    }

    public void render(Canvas canvas, int screenWidth, int screenHeight) {
        int width = Math.min(560, screenWidth - 32);
        int height = 300;
        int x = (screenWidth - width) / 2;
        int y = (screenHeight - height) / 2;
        canvas.panel(x, y, width, height, 190);
        canvas.title(TITLE, x + 22, y + 20);
        canvas.description(DESCRIPTION, x + 22, y + 62, width - 44);
        canvas.timeRemaining("Tiempo disponible este mes",
                status.remainingSeconds(), x + 22, y + 130);
        String label = status.running()
                ? "Prueba activa"
                : status.exhausted() ? "Límite mensual alcanzado" : "Listo para probar";
        canvas.status(label, x + 22, y + 176);
        canvas.button(status.running() ? STOP : START,
                x + width - 170, y + height - 54, 148, 32,
                status.running() || (!status.exhausted() && selectedPendingJar != null));
    }
}
