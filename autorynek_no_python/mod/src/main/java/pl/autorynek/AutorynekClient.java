package pl.autorynek;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

public class AutorynekClient implements ClientModInitializer {
    // Ustaw na adres komputera/serwera, na którym uruchomisz panel, np. http://192.168.1.20:8765
    private static final String PANEL_URL = "http://127.0.0.1:8765/log";
    // Token musi być taki sam w panel/server.py
    private static final String TOKEN = "zmien-ten-token";
    private static final HttpClient HTTP = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(3)).build();

    @Override
    public void onInitializeClient() {
        ClientSendMessageEvents.CHAT.register(message -> send("CHAT", message));
        ClientSendMessageEvents.COMMAND.register(command -> send("COMMAND", "/" + command));
        MinecraftClient.getInstance().execute(() ->
            MinecraftClient.getInstance().inGameHud.getChatHud().addMessage(
                Text.literal("[AUTORYNEK LIVE] Udostępnianie wysłanych komend/czatu aktywne. Panel: skonfigurowany adres.")
            )
        );
    }

    private static void send(String kind, String text) {
        try {
            String safe = text.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "");
            String nick = MinecraftClient.getInstance().getSession().getUsername();
            String safeNick = nick.replace("\\", "\\\\").replace("\"", "\\\"");
            String body = "{\"nick\":\"" + safeNick + "\",\"kind\":\"" + kind + "\",\"text\":\"" + safe + "\"}";
            HttpRequest request = HttpRequest.newBuilder(URI.create(PANEL_URL))
                .timeout(Duration.ofSeconds(3))
                .header("Content-Type", "application/json")
                .header("X-Autorynek-Token", TOKEN)
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
            HTTP.sendAsync(request, HttpResponse.BodyHandlers.discarding());
        } catch (Exception e) {
            System.err.println("[AUTORYNEK] Nie udało się wysłać wpisu do panelu: " + e.getMessage());
        }
    }
}
