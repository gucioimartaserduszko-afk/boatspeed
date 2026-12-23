package pl.autorynek;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Wtyczka SERWEROWA (Paper/Spigot) — instalujesz ją raz, na SWOIM serwerze,
 * w folderze /plugins. Gracze nic nie instalują u siebie.
 *
 * Loguje czat i komendy graczy POŁĄCZONYCH Z TYM SERWEREM — czyli dokładnie
 * to, co i tak zapisuje się w logs/latest.log serwera. Dane trafiają do
 * lokalnego panelu (PanelServer.java), uruchomionego na tym samym komputerze
 * co serwer.
 */
public class AutorynekServerPlugin extends JavaPlugin implements Listener {

    // Ustaw adres panelu działającego NA TYM SAMYM komputerze co serwer,
    // chyba że świadomie uruchamiasz panel gdzie indziej w swojej sieci LAN.
    private static final String PANEL_URL = "http://localhost:8765/log";
    // Musi być identyczny jak TOKEN w panel/PanelServer.java
    private static final String TOKEN = "ZMIEN_TEN_TOKEN";

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("Autorynek: logowanie czatu/komend na TYM serwerze wlaczone.");
    }

    @EventHandler
    public void onChat(AsyncPlayerChatEvent event) {
        send(event.getPlayer(), "chat", event.getMessage());
    }

    @EventHandler
    public void onCommand(PlayerCommandPreprocessEvent event) {
        send(event.getPlayer(), "command", event.getMessage());
    }

    private void send(Player player, String type, String text) {
        // Wysyłka asynchroniczna, żeby nie blokować serwera.
        getServer().getScheduler().runTaskAsynchronously(this, () -> {
            try {
                String json = "{\"token\":\"" + esc(TOKEN) + "\","
                        + "\"nick\":\"" + esc(player.getName()) + "\","
                        + "\"type\":\"" + esc(type) + "\","
                        + "\"text\":\"" + esc(text) + "\"}";
                URL url = new URL(PANEL_URL);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                conn.setDoOutput(true);
                conn.setConnectTimeout(2000);
                conn.setReadTimeout(2000);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(json.getBytes(StandardCharsets.UTF_8));
                }
                conn.getResponseCode(); // trigger send
                conn.disconnect();
            } catch (Exception e) {
                getLogger().warning("Nie udalo sie wyslac logu do panelu: " + e.getMessage());
            }
        });
    }

    private static String esc(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }
}
