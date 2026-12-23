import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class Server {
  static final String TOKEN = "zmien-ten-token";
  static final List<Map<String,String>> LOG = new ArrayList<>();
  static final int MAX = 500;
  static byte[] read(InputStream in) throws IOException { return in.readAllBytes(); }
  static String esc(String s) { return s.replace("\\\\","\\\\\\\\").replace("\"","\\\\\"").replace("\\n","\\\\n").replace("\\r",""); }
  static void send(HttpExchange x, int code, String type, String body) throws IOException {
    byte[] b=body.getBytes(StandardCharsets.UTF_8); x.getResponseHeaders().set("Content-Type",type);
    x.getResponseHeaders().set("Access-Control-Allow-Origin","*"); x.sendResponseHeaders(code,b.length);
    x.getResponseBody().write(b); x.close();
  }
  static String field(String json,String key) {
    var m=java.util.regex.Pattern.compile("\""+key+"\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"").matcher(json);
    if(!m.find()) return "";
    return m.group(1).replace("\\n","\n").replace("\\r","").replace("\\\"","\"").replace("\\\\","\\");
  }
  public static void main(String[] args) throws Exception {
    HttpServer s=HttpServer.create(new InetSocketAddress("0.0.0.0",8765),0);
    s.createContext("/",x->{String path=x.getRequestURI().getPath();
      if(x.getRequestMethod().equals("GET") && path.equals("/")){
        send(x,200,"text/html; charset=utf-8",Files.readString(Path.of("index.html"))); return;
      }
      if(x.getRequestMethod().equals("GET") && path.equals("/entries")){
        StringBuilder b=new StringBuilder("[");
        synchronized(LOG){ for(int i=0;i<LOG.size();i++){var a=LOG.get(i);if(i>0)b.append(",");b.append("{\"time\":\"").append(esc(a.get("time"))).append("\",\"nick\":\"").append(esc(a.get("nick"))).append("\",\"kind\":\"").append(esc(a.get("kind"))).append("\",\"text\":\"").append(esc(a.get("text"))).append("\"}");}}
        send(x,200,"application/json; charset=utf-8",b+"]"); return;
      }
      if(x.getRequestMethod().equals("POST") && path.equals("/log")){
        if(!TOKEN.equals(x.getRequestHeaders().getFirst("X-Autorynek-Token"))){send(x,403,"application/json","{\"error\":\"bad token\"}");return;}
        String json=new String(read(x.getRequestBody()),StandardCharsets.UTF_8), nick=field(json,"nick"), kind=field(json,"kind"), text=field(json,"text");
        if(nick.isBlank()) nick="Nieznany";
        if(!(kind.equals("CHAT")||kind.equals("COMMAND"))||text.length()>2000){send(x,400,"application/json","{\"error\":\"invalid entry\"}");return;}
        Map<String,String> a=new HashMap<>();a.put("time",LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")));a.put("nick",nick);a.put("kind",kind);a.put("text",text);
        synchronized(LOG){LOG.add(a);while(LOG.size()>MAX)LOG.remove(0);}
        send(x,200,"application/json","{\"ok\":true}");return;
      }
      send(x,404,"application/json","{\"error\":\"not found\"}");
    });
    System.out.println("AUTORYNEK panel działa: http://localhost:8765");
    System.out.println("Zostaw to okno otwarte. Wymaga Java 21.");
    s.start();
  }
}