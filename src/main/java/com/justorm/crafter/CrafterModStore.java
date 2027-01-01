package com.justorm.crafter;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

/**
 * Modrinth-backed catalogue and safe download staging for Crafter.
 * Downloads are placed in .crafter/store/pending, never activated automatically.
 */
public final class CrafterModStore {
    private static final String API = "https://api.modrinth.com/v2";
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private CrafterModStore() {
    }

    public record ModSearchResult(String projectId, String slug, String title,
            String description, int downloads, String iconUrl) {
    }

    public record StagedMod(String projectId, String versionId, String fileName,
            Path stagedPath, String sha512, String gameVersion, String loader) {
    }

    /** Searches public Modrinth projects. Pass an empty gameVersion to omit version filtering. */
    public static List<ModSearchResult> search(String query, String gameVersion, String loader)
            throws IOException, InterruptedException {
        if (query == null || query.isBlank()) {
            throw new IllegalArgumentException("Escribe qué mod quieres buscar.");
        }
        StringBuilder url = new StringBuilder(API).append("/search?query=")
                .append(encode(query.trim())).append("&limit=20");
        List<String> facets = new ArrayList<>();
        facets.add("[\"project_type:mod\"]");
        if (gameVersion != null && !gameVersion.isBlank()) {
            facets.add("[\"versions:" + escapeFacet(gameVersion.trim()) + "\"]");
        }
        if (loader != null && !loader.isBlank()) {
            facets.add("[\"categories:" + escapeFacet(loader.trim().toLowerCase(Locale.ROOT)) + "\"]");
        }
        url.append("&facets=").append(encode("[" + String.join(",", facets) + "]"));

        JsonObject root = getJson(URI.create(url.toString()));
        JsonArray hits = root.getAsJsonArray("hits");
        List<ModSearchResult> results = new ArrayList<>();
        for (JsonElement element : hits) {
            JsonObject hit = element.getAsJsonObject();
            results.add(new ModSearchResult(
                    string(hit, "project_id"), string(hit, "slug"), string(hit, "title"),
                    string(hit, "description"), hit.has("downloads") ? hit.get("downloads").getAsInt() : 0,
                    string(hit, "icon_url")));
        }
        return List.copyOf(results);
    }

    /**
     * Downloads the first compatible Modrinth version and verifies its SHA-512.
     * The JAR remains staged and is not copied to mods or enabled by this method.
     */
    public static StagedMod downloadToPending(String projectId, String gameVersion,
            String loader, Path gameDirectory) throws IOException, InterruptedException {
        if (projectId == null || !projectId.matches("[A-Za-z0-9_-]{2,64}")) {
            throw new IllegalArgumentException("ID de proyecto Modrinth no válido.");
        }
        if (gameVersion == null || gameVersion.isBlank()
                || loader == null || loader.isBlank()) {
            throw new IllegalArgumentException("Indica la versión de Minecraft y el modloader.");
        }

        String url = API + "/project/" + encode(projectId) + "/version?game_versions="
                + encode("[\"" + escapeFacet(gameVersion.trim()) + "\"]")
                + "&loaders=" + encode("[\"" + escapeFacet(loader.trim().toLowerCase(Locale.ROOT)) + "\"]");
        JsonArray versions = getArray(URI.create(url));
        if (versions.isEmpty()) {
            throw new IOException("Modrinth no encontró una versión compatible con Minecraft "
                    + gameVersion + " y " + loader + ".");
        }

        JsonObject selected = versions.get(0).getAsJsonObject();
        JsonArray files = selected.getAsJsonArray("files");
        JsonObject chosen = null;
        for (JsonElement element : files) {
            JsonObject file = element.getAsJsonObject();
            if (file.has("primary") && file.get("primary").getAsBoolean()) {
                chosen = file;
                break;
            }
        }
        if (chosen == null && !files.isEmpty()) {
            chosen = files.get(0).getAsJsonObject();
        }
        if (chosen == null) {
            throw new IOException("La versión seleccionada no contiene archivos descargables.");
        }

        String downloadUrl = string(chosen, "url");
        URI downloadUri = URI.create(downloadUrl);
        if (!"https".equalsIgnoreCase(downloadUri.getScheme())
                || !"cdn.modrinth.com".equalsIgnoreCase(downloadUri.getHost())) {
            throw new IOException("Se rechazó un dominio de descarga no permitido.");
        }
        String fileName = safeJarName(string(chosen, "filename"));
        JsonObject hashes = chosen.getAsJsonObject("hashes");
        String expectedHash = hashes == null ? "" : string(hashes, "sha512");
        if (expectedHash.isBlank()) {
            throw new IOException("Modrinth no proporcionó SHA-512 para verificar el archivo.");
        }

        HttpRequest request = HttpRequest.newBuilder(downloadUri)
                .timeout(Duration.ofSeconds(60))
                .header("User-Agent", "Crafter-ModLoader/0.2.0 (Mod Store)")
                .GET().build();
        HttpResponse<byte[]> response = HTTP.send(request, HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() != 200) {
            throw new IOException("La descarga falló (HTTP " + response.statusCode() + ").");
        }
        byte[] bytes = response.body();
        if (bytes.length == 0 || bytes.length > 250L * 1024 * 1024) {
            throw new IOException("El archivo está vacío o supera el límite de 250 MB.");
        }
        String actualHash = HexFormat.of().formatHex(
                digest("SHA-512").digest(bytes));
        if (!actualHash.equalsIgnoreCase(expectedHash)) {
            throw new IOException("La verificación SHA-512 falló. El archivo no se guardó.");
        }

        Path pending = gameDirectory.toAbsolutePath().normalize()
                .resolve(".crafter").resolve("store").resolve("pending");
        Files.createDirectories(pending);
        Path destination = pending.resolve(fileName).normalize();
        if (!destination.getParent().equals(pending)) {
            throw new IOException("Nombre de archivo no permitido.");
        }
        Path temporary = Files.createTempFile(pending, "download-", ".part");
        try {
            Files.write(temporary, bytes);
            try {
                Files.move(temporary, destination, StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }

        return new StagedMod(projectId, string(selected, "id"), fileName, destination,
                actualHash, gameVersion, loader);
    }

    private static JsonObject getJson(URI uri) throws IOException, InterruptedException {
        HttpResponse<String> response = sendGet(uri);
        return JsonParser.parseString(response.body()).getAsJsonObject();
    }

    private static JsonArray getArray(URI uri) throws IOException, InterruptedException {
        HttpResponse<String> response = sendGet(uri);
        return JsonParser.parseString(response.body()).getAsJsonArray();
    }

    private static HttpResponse<String> sendGet(URI uri) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(20))
                .header("User-Agent", "Crafter-ModLoader/0.2.0 (Mod Store)")
                .header("Accept", "application/json").GET().build();
        HttpResponse<String> response = HTTP.send(request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() != 200) {
            throw new IOException("Modrinth respondió HTTP " + response.statusCode() + ".");
        }
        return response;
    }

    private static String string(JsonObject object, String key) {
        return object.has(key) && !object.get(key).isJsonNull()
                ? object.get(key).getAsString() : "";
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static String escapeFacet(String value) {
        return value.replace("\\", "").replace("\"", "");
    }

    private static String safeJarName(String value) throws IOException {
        String name = Path.of(value).getFileName().toString();
        if (!name.toLowerCase(Locale.ROOT).endsWith(".jar")
                || name.contains("..") || name.isBlank()) {
            throw new IOException("Nombre de archivo JAR no válido.");
        }
        return name;
    }

    private static MessageDigest digest(String algorithm) throws IOException {
        try {
            return MessageDigest.getInstance(algorithm);
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IOException("Este Java no admite " + algorithm + ".", impossible);
        }
    }
}
