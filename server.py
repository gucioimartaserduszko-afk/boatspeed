#!/usr/bin/env python3
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json, time, secrets
from pathlib import Path

TOKEN = "zmien-ten-token"  # ustaw ten sam token w modzie
LOG = []
MAX_LOG = 500

HTML = Path(__file__).with_name("index.html").read_text(encoding="utf-8")

class Handler(BaseHTTPRequestHandler):
    def send_data(self, code, data, content_type="application/json; charset=utf-8"):
        raw = data.encode("utf-8") if isinstance(data, str) else json.dumps(data).encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Type", content_type)
        self.send_header("Content-Length", str(len(raw)))
        self.send_header("Access-Control-Allow-Origin", "*")
        self.end_headers()
        self.wfile.write(raw)

    def do_GET(self):
        if self.path == "/":
            self.send_data(200, HTML, "text/html; charset=utf-8")
        elif self.path == "/entries":
            self.send_data(200, LOG)
        else:
            self.send_data(404, {"error":"not found"})

    def do_POST(self):
        if self.path != "/log":
            return self.send_data(404, {"error":"not found"})
        if self.headers.get("X-Autorynek-Token") != TOKEN:
            return self.send_data(403, {"error":"bad token"})
        try:
            item = json.loads(self.rfile.read(int(self.headers.get("Content-Length", "0"))))
            kind, text = str(item.get("kind", "")), str(item.get("text", ""))
            if kind not in ("CHAT", "COMMAND") or len(text) > 2000:
                return self.send_data(400, {"error":"invalid entry"})
            LOG.append({"time":time.strftime("%H:%M:%S"), "kind":kind, "text":text})
            del LOG[:-MAX_LOG]
            self.send_data(200, {"ok":True})
        except Exception:
            self.send_data(400, {"error":"bad json"})

    def log_message(self, fmt, *args):
        print(fmt % args)

if __name__ == "__main__":
    print("AUTORYNEK panel startuje na http://0.0.0.0:8765")
    print("Udostępniaj logowanie tylko osobom, które wiedzą o monitoringu. Zmień token przed użyciem.")
    ThreadingHTTPServer(("0.0.0.0", 8765), Handler).serve_forever()
