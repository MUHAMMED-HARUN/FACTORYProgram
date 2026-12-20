package env.api;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/** يقدم الملفات الثابتة للواجهة الأمامية (frontend/) وصور الفواتير (images/). */
final class StaticHandler implements HttpHandler {
    private static final Map<String, String> MIME = Map.ofEntries(
        Map.entry("html", "text/html; charset=utf-8"),
        Map.entry("css", "text/css; charset=utf-8"),
        Map.entry("js", "application/javascript; charset=utf-8"),
        Map.entry("json", "application/json; charset=utf-8"),
        Map.entry("svg", "image/svg+xml"),
        Map.entry("png", "image/png"),
        Map.entry("jpg", "image/jpeg"),
        Map.entry("jpeg", "image/jpeg"),
        Map.entry("webp", "image/webp"),
        Map.entry("ico", "image/x-icon")
    );

    private final Path baseDir;
    private final String urlPrefix;

    StaticHandler(Path baseDir, String urlPrefix) {
        this.baseDir = baseDir.toAbsolutePath().normalize();
        this.urlPrefix = urlPrefix;
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        String reqPath = ex.getRequestURI().getPath();
        if (!reqPath.startsWith(urlPrefix)) {
            notFound(ex);
            return;
        }
        String rel = reqPath.substring(urlPrefix.length());
        if (rel.startsWith("/")) rel = rel.substring(1);
        if (rel.isEmpty() && "/".equals(urlPrefix)) rel = "index.html";

        Path target = baseDir.resolve(rel).normalize();
        if (!target.startsWith(baseDir) || !Files.exists(target) || Files.isDirectory(target)) {
            notFound(ex);
            return;
        }

        String name = target.getFileName().toString();
        String ext = name.contains(".") ? name.substring(name.lastIndexOf('.') + 1).toLowerCase() : "";
        byte[] bytes = Files.readAllBytes(target);
        ex.getResponseHeaders().set("Content-Type", MIME.getOrDefault(ext, "application/octet-stream"));
        ex.sendResponseHeaders(200, bytes.length);
        ex.getResponseBody().write(bytes);
        ex.close();
    }

    private static void notFound(HttpExchange ex) throws IOException {
        byte[] msg = "404 Not Found".getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        ex.sendResponseHeaders(404, msg.length);
        ex.getResponseBody().write(msg);
        ex.close();
    }
}
