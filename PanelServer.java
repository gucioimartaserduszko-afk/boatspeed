import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Panel administracyjny — działa WYŁĄCZNIE na komputerze Twojego serwera.
 * Przyjmuje zdarzenia (czat / komendy) wysyłane przez wtyczkę serwerową
 * (patrz: plugin/) dla graczy POŁĄCZONYCH Z TYM SERWEREM.
 *
 * To NIE jest narzędzie instalowane u graczy — gracze niczego nie instalują.
 * Panel pokazuje dokładnie to, co i tak trafia do logów serwera
 * (logs/latest.log), tylko w czytelniejszej formie dla admina.
 */
public class PanelServer {

    // Ustaw ten sam token w pliku config.yml wtyczki serwerowej.
    static final String TOKEN = "ZMIEN_TEN_TOKEN";
    static final int PORT = 8765;

    // nick -> dane gracza
    static final Map<String, PlayerLog> players = new ConcurrentHashMap<>();

    static class PlayerLog {
        final List<String> messages = Collections.synchronizedList(new ArrayList<>());
        final List<String> commands = Collections.synchronizedList(new ArrayList<>());
    }

    public static void main(String[] args) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);
        server.createContext("/log", new LogHandler());
        server.createContext("/api/data", new DataHandler());
        server.createContext("/", new DashboardHandler());
        server.setExecutor(null);
        server.start();
        System.out.println("Panel dziala: http://localhost:" + PORT);
        System.out.println("Pamietaj, zeby ustawic wlasny TOKEN zamiast domyslnego!");
    }

    // Przyjmuje zdarzenia od wtyczki serwerowej: POST /log
    // body JSON: {"token":"...","nick":"...","type":"chat|command","text":"..."}
    static class LogHandler implements HttpHandler {
        public void handle(HttpExchange ex) throws IOException {
            if (!"POST".equals(ex.getRequestMethod())) {
                ex.sendResponseHeaders(405, -1);
                return;
            }
            String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            Map<String, String> data = parseFlatJson(body);

            if (!TOKEN.equals(data.getOrDefault("token", ""))) {
                ex.sendResponseHeaders(401, -1);
                return;
            }
            String nick = data.getOrDefault("nick", "nieznany");
            String type = data.getOrDefault("type", "chat");
            String text = data.getOrDefault("text", "");

            PlayerLog log = players.computeIfAbsent(nick, k -> new PlayerLog());
            if ("command".equals(type)) {
                log.commands.add(text);
            } else {
                log.messages.add(text);
            }
            byte[] resp = "OK".getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(200, resp.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(resp); }
        }
    }

    // Zwraca aktualne dane jako JSON — panel odpytuje to cyklicznie.
    static class DataHandler implements HttpHandler {
        public void handle(HttpExchange ex) throws IOException {
            StringBuilder sb = new StringBuilder("[");
            boolean first = true;
            for (Map.Entry<String, PlayerLog> e : players.entrySet()) {
                if (!first) sb.append(",");
                first = false;
                sb.append("{\"nick\":\"").append(esc(e.getKey())).append("\",");
                sb.append("\"messages\":[").append(joinJson(e.getValue().messages)).append("],");
                sb.append("\"commands\":[").append(joinJson(e.getValue().commands)).append("]}");
            }
            sb.append("]");
            byte[] resp = sb.toString().getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
            ex.sendResponseHeaders(200, resp.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(resp); }
        }
    }

    static class DashboardHandler implements HttpHandler {
        public void handle(HttpExchange ex) throws IOException {
            byte[] resp = DASHBOARD_HTML.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "text/html; charset=utf-8");
            ex.sendResponseHeaders(200, resp.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(resp); }
        }
    }

    static String esc(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n");
    }

    static String joinJson(List<String> list) {
        StringBuilder sb = new StringBuilder();
        synchronized (list) {
            for (int i = 0; i < list.size(); i++) {
                if (i > 0) sb.append(",");
                sb.append("\"").append(esc(list.get(i))).append("\"");
            }
        }
        return sb.toString();
    }

    // Bardzo prosty parser płaskiego JSON-a {"a":"b","c":"d"} — bez zależności zewnętrznych.
    static Map<String, String> parseFlatJson(String json) {
        Map<String, String> map = new HashMap<>();
        json = json.trim();
        if (json.startsWith("{")) json = json.substring(1);
        if (json.endsWith("}")) json = json.substring(0, json.length() - 1);
        int i = 0, n = json.length();
        while (i < n) {
            while (i < n && json.charAt(i) != '"') i++;
            if (i >= n) break;
            int keyStart = ++i;
            while (i < n && json.charAt(i) != '"') i++;
            String key = json.substring(keyStart, i);
            i++; // skip closing quote
            while (i < n && json.charAt(i) != ':') i++;
            i++; // skip colon
            while (i < n && Character.isWhitespace(json.charAt(i))) i++;
            if (i < n && json.charAt(i) == '"') {
                int valStart = ++i;
                StringBuilder val = new StringBuilder();
                while (i < n && json.charAt(i) != '"') {
                    if (json.charAt(i) == '\\' && i + 1 < n) {
                        val.append(json.charAt(i + 1));
                        i += 2;
                    } else {
                        val.append(json.charAt(i));
                        i++;
                    }
                }
                map.put(key, val.toString());
                i++;
            }
            while (i < n && json.charAt(i) != ',' && json.charAt(i) != '}') i++;
            i++;
        }
        return map;
    }

    static final String DASHBOARD_HTML = "<!DOCTYPE html><html lang='pl'><head><meta charset='UTF-8'>"
        + "<title>Panel serwera</title>"
        + "<style>"
        + "body{background:#0e1420;color:#e8edf5;font-family:sans-serif;margin:0;padding:24px;}"
        + "h1{color:#6fb4ff;font-size:20px;} input{background:#111a28;border:1px solid #2a3850;color:#e8edf5;"
        + "padding:10px 14px;border-radius:8px;width:100%;max-width:400px;margin-bottom:20px;font-size:14px;}"
        + ".grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(260px,1fr));gap:16px;}"
        + ".card{background:#1b2638;border:1px solid #2a3850;border-radius:10px;padding:18px;}"
        + ".nick{font-weight:700;font-size:16px;margin-bottom:10px;}"
        + ".title{color:#6fb4ff;font-weight:600;font-size:13px;margin:10px 0 4px;}"
        + ".title.cmd{color:#e0a84f;}"
        + ".line{font-size:14px;margin:2px 0;} .cmd{font-family:monospace;}"
        + "</style></head><body>"
        + "<h1>Nick gracza → wiadomości i komendy (Twój serwer)</h1>"
        + "<input id='search' placeholder='Szukaj po nicku, np. OLEK1212121'>"
        + "<div class='grid' id='grid'></div>"
        + "<script>"
        + "async function load(){const r=await fetch('/api/data');const data=await r.json();render(data);}"
        + "function render(data){const f=document.getElementById('search').value.toLowerCase();"
        + "const grid=document.getElementById('grid');grid.innerHTML='';"
        + "data.filter(p=>p.nick.toLowerCase().includes(f)).forEach(p=>{"
        + "const c=document.createElement('div');c.className='card';"
        + "let msg=p.messages.length?p.messages.map(m=>`<div class='line'>${esc(m)}</div>`).join(''):'<div class=\"line\">Brak</div>';"
        + "let cmd=p.commands.length?p.commands.map(m=>`<div class='line cmd'>${esc(m)}</div>`).join(''):'<div class=\"line\">Brak</div>';"
        + "c.innerHTML=`<div class='nick'>Nick: ${esc(p.nick)}</div>`+"
        + "`<div class='title'>Wiadomosci</div>${msg}`+"
        + "`<div class='title cmd'>Komendy</div>${cmd}`;"
        + "grid.appendChild(c);});}"
        + "function esc(s){const d=document.createElement('div');d.textContent=s;return d.innerHTML;}"
        + "document.getElementById('search').addEventListener('input',()=>load());"
        + "load();setInterval(load,2000);"
        + "</script></body></html>";
}
