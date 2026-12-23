package pl.autorynek;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;

public class AutorynekClient implements ClientModInitializer {
    // Domyślnie wyłączone; gracz musi świadomie włączyć zapis.
    private static boolean loggingEnabled = false;
    private static final Path LOG = MinecraftClient.getInstance().runDirectory.toPath()
        .resolve("autorynek-chat-log.txt");

    @Override
    public void onInitializeClient() {
        ClientSendMessageEvents.CHAT.register(message -> {
            if (loggingEnabled) record("CHAT", message);
        });
        ClientSendMessageEvents.COMMAND.register(command -> {
            if (loggingEnabled) record("COMMAND", "/" + command);
        });
        MinecraftClient.getInstance().execute(() ->
            MinecraftClient.getInstance().inGameHud.getChatHud().addMessage(
                Text.literal("[AUTORYNEK] Lokalny zapis wysłanych wiadomości jest domyślnie wyłączony.")
            )
        );
    }

    private static void record(String type, String content) {
        try {
            Files.writeString(LOG, LocalDateTime.now() + " [" + type + "] " + content
                + System.lineSeparator(), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            System.err.println("[AUTORYNEK] Nie można zapisać logu: " + e.getMessage());
        }
    }
}
