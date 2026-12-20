package env.api;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import env.bal.Services;
import env.dal.Json;
import env.shared.exceptions.BusinessException;
import env.shared.exceptions.DataAccessException;

import java.io.IOException;
import java.io.InputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** معالج كل مسارات /api/* (REST JSON + تصدير CSV + رفع صور الفواتير). */
final class ApiHandler implements HttpHandler {
    private final Services svc;

    ApiHandler(Services svc) {
        this.svc = svc;
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        addCors(ex);
        String method = ex.getRequestMethod().toUpperCase();
        if ("OPTIONS".equals(method)) {
            ex.sendResponseHeaders(204, -1);
            ex.close();
            return;
        }

        String path = ex.getRequestURI().getPath();
        Map<String, String> query = parseQuery(ex.getRequestURI().getRawQuery());

        try {
            if ("/api/health".equals(path) && "GET".equals(method)) {
                sendJson(ex, 200, Map.of("ok", true, "service", "enventoryProgram-java-api"));
                return;
            }
            if ("/api/bootstrap".equals(path) && "GET".equals(method)) {
                Map<String, Object> body = new LinkedHashMap<>();
                body.put("config", JsonMapper.toMap(svc.config.get()));
                body.put("supervisors", svc.master.listSupervisors().stream().map(JsonMapper::toMap).toList());
                body.put("products", svc.master.listProducts().stream().map(JsonMapper::toMap).toList());
                body.put("warehouses", svc.master.listWarehouses().stream().map(JsonMapper::toMap).toList());
                body.put("shifts", svc.master.listShifts().stream().map(JsonMapper::toMap).toList());
                sendJson(ex, 200, body);
                return;
            }
            if ("/api/config".equals(path)) {
                if ("GET".equals(method)) { sendJson(ex, 200, JsonMapper.toMap(svc.config.get())); return; }
                if ("PUT".equals(method)) {
                    var updated = svc.config.update(JsonMapper.fromConfigMap(readBodyMap(ex)));
                    sendJson(ex, 200, JsonMapper.toMap(updated));
                    return;
                }
            }
            if ("/api/invoices/upload".equals(path) && "POST".equals(method)) {
                Map<String, Object> body = readBodyMap(ex);
                String relPath = svc.audits.saveInvoiceImage(
                    Json.str(body, "fileName", "invoice.jpg"),
                    Json.str(body, "dataUrl", Json.str(body, "base64", ""))
                );
                sendJson(ex, 200, Map.of("ok", true, "invoiceImagePath", relPath));
                return;
            }
            if ("/api/import/zip".equals(path) && "POST".equals(method)) {
                byte[] zipBytes;
                String ct = ex.getRequestHeaders().getFirst("Content-Type");
                if (ct != null && ct.toLowerCase().contains("application/json")) {
                    Map<String, Object> body = readBodyMap(ex);
                    String raw = Json.str(body, "dataUrl", Json.str(body, "base64", ""));
                    int comma = raw.indexOf(',');
                    if (raw.startsWith("data:") && comma >= 0) raw = raw.substring(comma + 1);
                    zipBytes = java.util.Base64.getDecoder().decode(raw.replaceAll("\\s+", ""));
                } else {
                    try (InputStream is = ex.getRequestBody()) {
                        zipBytes = is.readAllBytes();
                    }
                }
                var res = svc.audits.importZip(zipBytes);
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("ok", true);
                out.put("auditsAdded", res.getAuditsAdded());
                out.put("auditsUpdated", res.getAuditsUpdated());
                out.put("imagesSaved", res.getImagesSaved());
                out.put("masterAdded", res.getMasterAdded());
                out.put("warnings", res.getWarnings());
                sendJson(ex, 200, out);
                return;
            }
            if ("/api/audits/summary".equals(path) && "GET".equals(method)) {
                sendJson(ex, 200, JsonMapper.toMap(svc.audits.summarize(query)));
                return;
            }
            if ("/api/audits/export.csv".equals(path) && "GET".equals(method)) {
                byte[] csv = svc.audits.exportCsv(query).getBytes(StandardCharsets.UTF_8);
                ex.getResponseHeaders().set("Content-Type", "text/csv; charset=utf-8");
                ex.getResponseHeaders().set("Content-Disposition", "attachment; filename=\"production-audits.csv\"");
                ex.sendResponseHeaders(200, csv.length);
                ex.getResponseBody().write(csv);
                ex.close();
                return;
            }
            if ("/api/audits".equals(path)) {
                if ("GET".equals(method)) {
                    List<Map<String, Object>> rows = svc.audits.list(query).stream().map(JsonMapper::toMap).toList();
                    sendJson(ex, 200, rows);
                    return;
                }
                if ("POST".equals(method)) {
                    var created = svc.audits.create(JsonMapper.fromAuditMap(readBodyMap(ex)));
                    sendJson(ex, 201, JsonMapper.toMap(created));
                    return;
                }
            }
            if (path.startsWith("/api/audits/")) {
                String id = path.substring("/api/audits/".length());
                if ("GET".equals(method)) {
                    var item = svc.audits.getById(id);
                    if (item == null) { sendError(ex, 404, "السجل غير موجود"); return; }
                    sendJson(ex, 200, JsonMapper.toMap(item));
                    return;
                }
                if ("PUT".equals(method)) {
                    var updated = svc.audits.update(id, JsonMapper.fromAuditMap(readBodyMap(ex)));
                    sendJson(ex, 200, JsonMapper.toMap(updated));
                    return;
                }
                if ("DELETE".equals(method)) {
                    boolean deleted = svc.audits.delete(id);
                    sendJson(ex, deleted ? 200 : 404, Map.of("ok", deleted));
                    return;
                }
            }
            if (path.startsWith("/api/master/")) {
                handleMaster(ex, method, path.substring("/api/master/".length()));
                return;
            }

            sendError(ex, 404, "المسار غير موجود: " + path);
        } catch (BusinessException bx) {
            sendError(ex, 400, bx.getMessage());
        } catch (DataAccessException dx) {
            sendError(ex, 500, dx.getMessage());
        } catch (Exception exx) {
            exx.printStackTrace();
            sendError(ex, 500, "خطأ داخلي في الخادم: " + exx.getMessage());
        }
    }

    private void handleMaster(HttpExchange ex, String method, String tail) throws IOException {
        String[] parts = tail.split("/", 2);
        String type = parts[0];
        String id = parts.length > 1 ? parts[1] : "";

        switch (type) {
            case "supervisors":
                if ("GET".equals(method)) { sendJson(ex, 200, svc.master.listSupervisors().stream().map(JsonMapper::toMap).toList()); return; }
                if ("POST".equals(method) || "PUT".equals(method)) {
                    var s = JsonMapper.fromSupervisorMap(readBodyMap(ex));
                    if (!id.isBlank()) s.setId(id);
                    sendJson(ex, "POST".equals(method) ? 201 : 200, JsonMapper.toMap(svc.master.upsertSupervisor(s)));
                    return;
                }
                if ("DELETE".equals(method) && !id.isBlank()) { sendJson(ex, 200, Map.of("ok", svc.master.deleteSupervisor(id))); return; }
                break;

            case "products":
                if ("GET".equals(method)) { sendJson(ex, 200, svc.master.listProducts().stream().map(JsonMapper::toMap).toList()); return; }
                if ("POST".equals(method) || "PUT".equals(method)) {
                    var p = JsonMapper.fromProductMap(readBodyMap(ex));
                    if (!id.isBlank()) p.setId(id);
                    sendJson(ex, "POST".equals(method) ? 201 : 200, JsonMapper.toMap(svc.master.upsertProduct(p)));
                    return;
                }
                if ("DELETE".equals(method) && !id.isBlank()) { sendJson(ex, 200, Map.of("ok", svc.master.deleteProduct(id))); return; }
                break;

            case "warehouses":
                if ("GET".equals(method)) { sendJson(ex, 200, svc.master.listWarehouses().stream().map(JsonMapper::toMap).toList()); return; }
                if ("POST".equals(method) || "PUT".equals(method)) {
                    var w = JsonMapper.fromWarehouseMap(readBodyMap(ex));
                    if (!id.isBlank()) w.setId(id);
                    sendJson(ex, "POST".equals(method) ? 201 : 200, JsonMapper.toMap(svc.master.upsertWarehouse(w)));
                    return;
                }
                if ("DELETE".equals(method) && !id.isBlank()) { sendJson(ex, 200, Map.of("ok", svc.master.deleteWarehouse(id))); return; }
                break;

            case "shifts":
                if ("GET".equals(method)) { sendJson(ex, 200, svc.master.listShifts().stream().map(JsonMapper::toMap).toList()); return; }
                if ("POST".equals(method) || "PUT".equals(method)) {
                    var sh = JsonMapper.fromShiftMap(readBodyMap(ex));
                    if (!id.isBlank()) sh.setId(id);
                    sendJson(ex, "POST".equals(method) ? 201 : 200, JsonMapper.toMap(svc.master.upsertShift(sh)));
                    return;
                }
                if ("DELETE".equals(method) && !id.isBlank()) { sendJson(ex, 200, Map.of("ok", svc.master.deleteShift(id))); return; }
                break;
        }
        sendError(ex, 404, "نوع بيانات أساسية غير مدعوم: " + type);
    }

    private static Map<String, Object> readBodyMap(HttpExchange ex) throws IOException {
        try (InputStream is = ex.getRequestBody()) {
            String text = new String(is.readAllBytes(), StandardCharsets.UTF_8);
            if (text.isBlank()) return new LinkedHashMap<>();
            return Json.map(Json.parse(text));
        }
    }

    private static Map<String, String> parseQuery(String raw) {
        Map<String, String> map = new LinkedHashMap<>();
        if (raw == null || raw.isBlank()) return map;
        for (String pair : raw.split("&")) {
            int eq = pair.indexOf('=');
            if (eq < 0) continue;
            String k = URLDecoder.decode(pair.substring(0, eq), StandardCharsets.UTF_8);
            String v = URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
            map.put(k, v);
        }
        return map;
    }

    private static void sendJson(HttpExchange ex, int status, Object payload) throws IOException {
        byte[] bytes = Json.write(payload).getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.sendResponseHeaders(status, bytes.length);
        ex.getResponseBody().write(bytes);
        ex.close();
    }

    private static void sendError(HttpExchange ex, int status, String message) throws IOException {
        sendJson(ex, status, Map.of("ok", false, "error", message == null ? "error" : message));
    }

    private static void addCors(HttpExchange ex) {
        ex.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        ex.getResponseHeaders().set("Access-Control-Allow-Methods", "GET,POST,PUT,DELETE,OPTIONS");
        ex.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
    }
}
