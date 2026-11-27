package com.ecosmart;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;

/**
 * EcoSmart Traffic Signal Backend Server (Java 11+ Zero-Dependency REST API)
 * Endpoints:
 *   GET  /api/health          - Server health & status
 *   GET  /api/scenarios       - Load traffic scenarios from CSV
 *   POST /api/simulate        - Run adaptive vs fixed signal decision engine
 *   GET  /api/pilots          - Retrieve submitted pilot requests
 *   POST /api/pilots          - Save new pilot request to CSV
 */
public class EcoSmartServer {

    private static final int PORT = 8080;
    private static final Path DATA_DIR = Paths.get("../data");
    private static final Path SCENARIOS_CSV = DATA_DIR.resolve("traffic_scenarios.csv");
    private static final Path PILOTS_CSV = DATA_DIR.resolve("pilot_requests.csv");
    private static final Path TELEMETRY_CSV = DATA_DIR.resolve("junction_telemetry_sample.csv");

    public static void main(String[] args) throws IOException {
        Files.createDirectories(DATA_DIR);
        ensurePilotsCsv();

        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);

        server.createContext("/api/health", exchange -> {
            if (handleCors(exchange)) return;
            sendJson(exchange, 200, "{"status":"UP","service":"EcoSmart Adaptive Signal Engine","timestamp":"" + Instant.now() + ""}");
        });

        server.createContext("/api/scenarios", exchange -> {
            if (handleCors(exchange)) return;
            List<Map<String, String>> rows = readCsv(SCENARIOS_CSV);
            sendJson(exchange, 200, toJsonArray(rows));
        });

        server.createContext("/api/telemetry", exchange -> {
            if (handleCors(exchange)) return;
            List<Map<String, String>> rows = readCsv(TELEMETRY_CSV);
            sendJson(exchange, 200, toJsonArray(rows));
        });

        server.createContext("/api/simulate", exchange -> {
            if (handleCors(exchange)) return;
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                sendJson(exchange, 405, "{"error":"Method Not Allowed"}");
                return;
            }
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            int nsQueue = extractInt(body, "nsQueue", 12);
            int ewQueue = extractInt(body, "ewQueue", 4);
            int timeInPhase = extractInt(body, "timeInPhase", 10);
            int currentPhase = extractInt(body, "currentPhase", 0); // 0 = N-S, 1 = E-W
            boolean emergencyNs = body.contains("\"emergencyNs\":true");
            boolean emergencyEw = body.contains("\"emergencyEw\":true");

            SignalDecision decision = SignalController.decideNextPhase(
                    currentPhase, timeInPhase, nsQueue, ewQueue, emergencyNs, emergencyEw
            );
            sendJson(exchange, 200, decision.toJson());
        });

        server.createContext("/api/pilots", exchange -> {
            if (handleCors(exchange)) return;
            if ("GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                List<Map<String, String>> rows = readCsv(PILOTS_CSV);
                sendJson(exchange, 200, toJsonArray(rows));
            } else if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                String name = sanitizeCsv(extractString(body, "name", "Unknown"));
                String org = sanitizeCsv(extractString(body, "organisation", "Unknown"));
                String email = sanitizeCsv(extractString(body, "email", "unknown@example.com"));
                String role = sanitizeCsv(extractString(body, "role", "General"));
                String line = String.join(",", Instant.now().toString(), name, org, email, role, "PENDING") + System.lineSeparator();
                Files.writeString(PILOTS_CSV, line, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
                sendJson(exchange, 201, "{"saved":true,"message":"Pilot request recorded in CSV"}");
            } else {
                sendJson(exchange, 405, "{"error":"Method Not Allowed"}");
            }
        });

        // Serve static frontend files on /
        server.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            if ("/".equals(path)) path = "/index.html";
            Path file = Paths.get("../frontend" + path).normalize();
            if (Files.exists(file) && !Files.isDirectory(file)) {
                String mime = path.endsWith(".css") ? "text/css" :
                              path.endsWith(".js") ? "application/javascript" :
                              path.endsWith(".csv") ? "text/csv" : "text/html; charset=utf-8";
                byte[] bytes = Files.readAllBytes(file);
                exchange.getResponseHeaders().set("Content-Type", mime);
                exchange.sendResponseHeaders(200, bytes.length);
                try (OutputStream os = exchange.getResponseBody()) { os.write(bytes); }
            } else {
                sendJson(exchange, 404, "{"error":"Not Found"}");
            }
        });

        server.setExecutor(null);
        server.start();
        System.out.println("====================================================");
        System.out.println(" EcoSmart Full-Stack Prototype Server Running!");
        System.out.println(" Frontend UI : http://localhost:" + PORT + "/");
        System.out.println(" Health API  : http://localhost:" + PORT + "/api/health");
        System.out.println(" Scenarios   : http://localhost:" + PORT + "/api/scenarios");
        System.out.println("====================================================");
    }

    private static void ensurePilotsCsv() throws IOException {
        if (!Files.exists(PILOTS_CSV)) {
            Files.writeString(PILOTS_CSV, "submitted_at,name,organisation,email,role,status" + System.lineSeparator());
        }
    }

    private static boolean handleCors(HttpExchange exchange) throws IOException {
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(204, -1);
            return true;
        }
        return false;
    }

    private static void sendJson(HttpExchange exchange, int code, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static List<Map<String, String>> readCsv(Path path) throws IOException {
        List<Map<String, String>> result = new ArrayList<>();
        if (!Files.exists(path)) return result;
        List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
        if (lines.size() < 2) return result;
        String[] headers = lines.get(0).split(",");
        for (int i = 1; i < lines.size(); i++) {
            if (lines.get(i).isBlank()) continue;
            String[] cols = lines.get(i).split(",", -1);
            Map<String, String> row = new LinkedHashMap<>();
            for (int j = 0; j < headers.length && j < cols.length; j++) {
                row.put(headers[j].trim(), cols[j].trim());
            }
            result.add(row);
        }
        return result;
    }

    private static String toJsonArray(List<Map<String, String>> rows) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < rows.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append("{");
            int colIdx = 0;
            for (Map.Entry<String, String> e : rows.get(i).entrySet()) {
                if (colIdx++ > 0) sb.append(",");
                sb.append("\"").append(escapeJson(e.getKey())).append("\":\"")
                  .append(escapeJson(e.getValue())).append("\"");
            }
            sb.append("}");
        }
        sb.append("]");
        return sb.toString();
    }

    private static String escapeJson(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static String sanitizeCsv(String s) {
        return "\"" + s.replace("\"", "'").replace("\n", " ").trim() + "\"";
    }

    private static int extractInt(String json, String key, int def) {
        try {
            int idx = json.indexOf("\"" + key + "\"");
            if (idx < 0) return def;
            int colon = json.indexOf(":", idx);
            String sub = json.substring(colon + 1).trim();
            StringBuilder num = new StringBuilder();
            for (char c : sub.toCharArray()) {
                if (Character.isDigit(c) || c == '-') num.append(c);
                else if (num.length() > 0) break;
            }
            return num.length() > 0 ? Integer.parseInt(num.toString()) : def;
        } catch (Exception e) {
            return def;
        }
    }

    private static String extractString(String json, String key, String def) {
        try {
            int idx = json.indexOf("\"" + key + "\"");
            if (idx < 0) return def;
            int q1 = json.indexOf("\"", json.indexOf(":", idx) + 1);
            int q2 = json.indexOf("\"", q1 + 1);
            return (q1 >= 0 && q2 > q1) ? json.substring(q1 + 1, q2) : def;
        } catch (Exception e) {
            return def;
        }
    }
}
