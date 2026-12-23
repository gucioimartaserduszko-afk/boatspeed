package pl.boatspeed;

import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.MinecraftClient;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;\nimport java.util.Properties;\nimport java.nio.file.Files;\nimport java.nio.file.Path;

/**
 * Jawny logger aktywności czatu. Dane są wysyłane wyłącznie do lokalnego panelu
 * na localhost:8765; żądania HTTP działają w osobnym wątku, nie na wątku gry.
 */
public final class AutorynekClient implements ClientModInitializer {
    private static String endpoint = "http://localhost:8765/log";
    private static String token = "zmien-ten-token";
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(2)).build();
    private static final ExecutorService QUEUE = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "boatspeed-http");
        t.setDaemon(true);
        return t;
    });

    @Override
    public void onInitializeClient() {
        // Jawna konfiguracja: użytkownik może wskazać wspólny komputer-panel.
        Path config = Path.of("boatspeed.properties");
        if (Files.exists(config)) {
            try (var in = Files.newInputStream(config)) {
                Properties p = new Properties();
                p.load(in);
                endpoint = p.getProperty("endpoint", endpoint).replaceAll("/+$", "") + "/log";
                token = p.getProperty("token", token);
            } catch (Exception e) {
                System.err.println("[boatspeed] Nie można odczytać boatspeed.properties: " + e.getMessage());
            }
        }
        System.out.println("[boatspeed] Jawny logger aktywny. Wysyła tylko własne wysłane wiadomości/komendy.");
        System.out.println("[boatspeed] Cel: " + endpoint);
    }

    public static void log(String kind, String text) {
        if (text == null || text.isBlank()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        String nick = client.getSession() == null ? "unknown" : client.getSession().getUsername();
        String json = "{\"nick\":\"" + escape(nick) + "\",\"kind\":\"" +
                escape(kind) + "\",\"text\":\"" + escape(text) + "\"}";
        QUEUE.submit(() -> {
            try {
                HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint))
                        .timeout(Duration.ofSeconds(3))
                        .header("Content-Type", "application/json; charset=utf-8")
                        .header("X-Autorynek-Token", token)
                        .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                        .build();
                HTTP.send(request, HttpResponse.BodyHandlers.discarding());
            } catch (Exception e) {
                // Serwer może być wyłączony. Nie wpływaj na działanie klienta gry.
                System.err.println("[boatspeed] Panel niedostępny: " + e.getMessage());
            }
        });
    }

    private static String escape(String s) {
        StringBuilder out = new StringBuilder();
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) out.append(String.format("\\u%04x", (int)c));
                    else out.append(c);
                }
            }
        }
        return out.toString();
    }
}
