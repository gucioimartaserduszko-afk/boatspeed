import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;

/** Prosty lokalny panel i endpoint loggera. Wymaga JDK 21 lub nowszego. */
public class Server {
    private static final String TOKEN = "zmien-ten-token";
    private static final int MAX_ENTRIES = 1000;
    private static final List<Map<String,String>> ENTRIES =
            Collections.synchronizedList(new ArrayList<>());

    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("0.0.0.0", 8765), 0);
        server.setExecutor(Executors.newCachedThreadPool());
        server.createContext("/", Server::handleRoot);
        server.createContext("/entries", Server::handleEntries);
        server.createContext("/log", Server::handleLog);
        server.start();
        System.out.println("boatspeed panel działa: http://localhost:8765/");
        System.out.println("Nasłuch: 0.0.0.0:8765 (token ustawiony w Server.java i modzie)");
    }

    private static void handleRoot(HttpExchange ex) throws IOException {
        if (!"GET".equals(ex.getRequestMethod())) { method(ex, "GET"); return; }
        try {
            byte[] data = Files.readAllBytes(Path.of("index.html"));
            respond(ex, 200, "text/html; charset=utf-8", data);
        } catch (IOException e) {
            respond(ex, 500, "text/plain; charset=utf-8",
                    "Nie można odczytać index.html. Uruchom START.bat w folderze projektu.".getBytes(StandardCharsets.UTF_8));
        }
    }

    private static void handleEntries(HttpExchange ex) throws IOException {
        cors(ex);
        if ("OPTIONS".equals(ex.getRequestMethod())) { respond(ex, 204, "text/plain", new byte[0]); return; }
        if (!"GET".equals(ex.getRequestMethod())) { method(ex, "GET"); return; }
        List<Map<String,String>> snapshot;
        synchronized (ENTRIES) { snapshot = new ArrayList<>(ENTRIES); }
        StringBuilder json = new StringBuilder("[");
        for (int i=0; i<snapshot.size(); i++) {
            if (i > 0) json.append(',');
            Map<String,String> e = snapshot.get(i);
            json.append("{\"nick\":\"").append(escape(e.get("nick"))).append("\",")
                .append("\"kind\":\"").append(escape(e.get("kind"))).append("\",")
                .append("\"text\":\"").append(escape(e.get("text"))).append("\",")
                .append("\"time\":\"").append(escape(e.get("time"))).append("\"}");
        }
        json.append(']');
        respond(ex, 200, "application/json; charset=utf-8", json.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static void handleLog(HttpExchange ex) throws IOException {
        cors(ex);
        if ("OPTIONS".equals(ex.getRequestMethod())) { respond(ex, 204, "text/plain", new byte[0]); return; }
        if (!"POST".equals(ex.getRequestMethod())) { method(ex, "POST"); return; }
        if (!TOKEN.equals(ex.getRequestHeaders().getFirst("X-Autorynek-Token"))) {
            respond(ex, 401, "application/json; charset=utf-8", "{\"error\":\"invalid token\"}".getBytes(StandardCharsets.UTF_8)); return;
        }
        String body = new String(ex.getRequestBody().readNBytes(8192), StandardCharsets.UTF_8);
        String nick = field(body, "nick"), serverName = field(body, "server"),
                kind = field(body, "kind"), text = field(body, "text");
        if (nick == null || nick.isBlank() || nick.length() > 64 ||
            serverName == null || serverName.isBlank() || serverName.length() > 200 ||
            text == null || text.isBlank() || text.length() > 2000 ||
            !("CHAT".equals(kind) || "COMMAND".equals(kind))) {
            respond(ex, 400, "application/json; charset=utf-8", "{\"error\":\"invalid fields\"}".getBytes(StandardCharsets.UTF_8)); return;
        }
        Map<String,String> entry = new LinkedHashMap<>();
        entry.put("nick", nick); entry.put("server", serverName); entry.put("kind", kind); entry.put("text", text);
        entry.put("time", java.time.LocalTime.now().withNano(0).toString());
        synchronized (ENTRIES) {
            ENTRIES.add(entry);
            while (ENTRIES.size() > MAX_ENTRIES) ENTRIES.remove(0);
        }
        System.out.printf("[%s] nick=%s | serwer=%s | %s=%s%n",
                entry.get("time"), nick, serverName,
                "CHAT".equals(kind) ? "wiadomość" : "komenda", text);
        respond(ex, 200, "application/json; charset=utf-8", "{\"ok\":true}".getBytes(StandardCharsets.UTF_8));
    }

    // Obsługuje prosty JSON string, w tym podstawowe sekwencje escape.
    private static String field(String json, String name) {
        Pattern p = Pattern.compile("\"" + Pattern.quote(name) + "\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"");
        Matcher m = p.matcher(json);
        if (!m.find()) return null;
        return m.group(1).replace("\\n", "\n").replace("\\r", "\r")
                .replace("\\t", "\t").replace("\\\"", "\"").replace("\\\\", "\\");
    }
    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t");
    }
    private static void cors(HttpExchange ex) {
        Headers h = ex.getResponseHeaders();
        h.set("Access-Control-Allow-Origin", "http://localhost:8765");
        h.set("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        h.set("Access-Control-Allow-Headers", "Content-Type, X-Autorynek-Token");
    }
    private static void method(HttpExchange ex, String allowed) throws IOException {
        ex.getResponseHeaders().set("Allow", allowed + ", OPTIONS");
        respond(ex, 405, "text/plain; charset=utf-8", "Method Not Allowed".getBytes(StandardCharsets.UTF_8));
    }
    private static void respond(HttpExchange ex, int code, String type, byte[] data) throws IOException {
        ex.getResponseHeaders().set("Content-Type", type);
        ex.sendResponseHeaders(code, data.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(data); }
    }
}
