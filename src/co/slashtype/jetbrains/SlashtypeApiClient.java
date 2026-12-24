package co.slashtype.jetbrains;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

/**
 * Minimal HTTPS client for Slashtype's public /api/v1/snippets API using JDK stdlib HttpClient.
 */
public final class SlashtypeApiClient {
    private final String baseUrl;
    private final HttpClient http;

    public SlashtypeApiClient() {
        this(SlashtypeCore.DEFAULT_BASE_URL);
    }

    public SlashtypeApiClient(String baseUrl) {
        this.baseUrl = baseUrl.replaceAll("/+$", "");
        this.http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    }

    public List<SlashtypeCore.Snippet> fetchSnippets(String apiKey) throws IOException, InterruptedException {
        HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create(baseUrl + "/api/v1/snippets"))
            .timeout(Duration.ofSeconds(15))
            .header("Authorization", "Bearer " + apiKey)
            .header("Accept", "application/json")
            .header("User-Agent", "Slashtype-JetBrains/1.0.0")
            .GET()
            .build();
        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() < 200 || res.statusCode() >= 300) {
            throw new IOException("Slashtype API returned HTTP " + res.statusCode());
        }
        return SlashtypeCore.parseSnippetsJson(res.body());
    }

    public void createSnippet(String apiKey, SlashtypeCore.Snippet snippet) throws IOException, InterruptedException {
        HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create(baseUrl + "/api/v1/snippets"))
            .timeout(Duration.ofSeconds(15))
            .header("Authorization", "Bearer " + apiKey)
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .header("User-Agent", "Slashtype-JetBrains/1.0.0")
            .POST(HttpRequest.BodyPublishers.ofString(SlashtypeCore.toCreateJson(snippet)))
            .build();
        HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() < 200 || res.statusCode() >= 300) {
            throw new IOException("Slashtype API returned HTTP " + res.statusCode());
        }
    }
}
