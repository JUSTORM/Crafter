package com.justorm.crafter;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Checks GitHub Releases on request; it never downloads or installs updates automatically. */
public final class CrafterUpdateManager {
    private static final URI LATEST_RELEASE =
            URI.create("https://api.github.com/repos/JUSTORM/Crafter/releases/latest");
    private static final Pattern TAG = Pattern.compile("\\\"tag_name\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"");
    private static final Pattern URL = Pattern.compile("\\\"html_url\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"");

    private CrafterUpdateManager() {
    }

    public static Optional<Update> checkLatest(Duration timeout) throws IOException, InterruptedException {
        HttpClient client = HttpClient.newBuilder().connectTimeout(timeout).build();
        HttpRequest request = HttpRequest.newBuilder(LATEST_RELEASE)
                .timeout(timeout)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "Crafter-ModLoader")
                .GET()
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() == 404) {
            return Optional.empty(); // No published release yet.
        }
        if (response.statusCode() != 200) {
            throw new IOException("GitHub respondió HTTP " + response.statusCode());
        }
        Matcher tag = TAG.matcher(response.body());
        Matcher url = URL.matcher(response.body());
        if (!tag.find() || !url.find()) {
            throw new IOException("La respuesta de GitHub no contiene los datos de la versión.");
        }
        String latest = tag.group(1).replaceFirst("^[vV]", "");
        String current = Crafter.VERSION.replaceFirst("^[vV]", "");
        return compareVersions(latest, current) > 0
                ? Optional.of(new Update(current, latest, url.group(1)))
                : Optional.empty();
    }

    private static int compareVersions(String left, String right) {
        String[] a = left.split("[^0-9]+");
        String[] b = right.split("[^0-9]+");
        int count = Math.max(a.length, b.length);
        for (int index = 0; index < count; index++) {
            long first = numberAt(a, index);
            long second = numberAt(b, index);
            int comparison = Long.compare(first, second);
            if (comparison != 0) {
                return comparison;
            }
        }
        return left.compareToIgnoreCase(right);
    }

    private static long numberAt(String[] parts, int index) {
        if (index >= parts.length || parts[index].isEmpty()) {
            return 0;
        }
        try {
            return Long.parseLong(parts[index]);
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    public record Update(String currentVersion, String latestVersion, String releaseUrl) {
    }
}
