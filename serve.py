import http.server
import socketserver
import os

PORT = 5500
DIRECTORY = os.path.join(os.path.dirname(os.path.abspath(__file__)), "frontend")

class NoCacheHTTPRequestHandler(http.server.SimpleHTTPRequestHandler):
    def __init__(self, *args, **kwargs):
        super().__init__(*args, directory=DIRECTORY, **kwargs)

    def end_headers(self):
        self.send_header("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0")
        self.send_header("Pragma", "no-cache")
        self.send_header("Expires", "0")
        self.send_header("Access-Control-Allow-Origin", "http://localhost:5500")
        super().end_headers()

socketserver.TCPServer.allow_reuse_address = True
# Bind to "" (0.0.0.0) so requests to http://localhost:5500 are accepted properly
with socketserver.TCPServer(("", PORT), NoCacheHTTPRequestHandler) as httpd:
    print(f"SHSU Airlines frontend server running on http://localhost:{PORT}")
    httpd.serve_forever()
