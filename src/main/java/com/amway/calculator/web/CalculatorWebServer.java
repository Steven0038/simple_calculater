package com.amway.calculator.web;

import com.amway.calculator.Calculator;
import com.amway.calculator.Operation;
import com.amway.calculator.exception.CalculatorException;
import com.amway.calculator.exception.InvalidOperandException;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 零外部框架相依的純 JDK 21 互動試玩 HTTP 伺服器（使用 {@link HttpServer}）。
 * 同時支援根路徑 ({@code /}) 與子路徑 ({@code /calculator})，便於與其他微服務共用同一顆 AWS ALB。
 */
public final class CalculatorWebServer {

    private static final int MAX_SESSIONS = 500;
    private static final Pattern JSON_FIELD = Pattern.compile("\"([a-zA-Z0-9_]+)\"\\s*:\\s*\"([^\"]*)\"");

    private final HttpServer server;
    private final byte[] htmlBytes;
    private final ConcurrentHashMap<String, SessionHolder> sessions = new ConcurrentHashMap<>();

    private static final class SessionHolder {
        final Calculator calculator = new Calculator();
        volatile Instant lastAccessed = Instant.now();
    }

    public CalculatorWebServer(int port) throws IOException {
        this.htmlBytes = loadHtmlResource();
        this.server = HttpServer.create(new InetSocketAddress(port), 0);
        this.server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        this.server.createContext("/", this::handleRequest);
    }

    public void start() {
        server.start();
    }

    public void stop() {
        server.stop(0);
    }

    public int getPort() {
        return server.getAddress().getPort();
    }

    public static void main(String[] args) throws IOException {
        String envPort = System.getenv("PORT");
        int port = (envPort != null && !envPort.isBlank()) ? Integer.parseInt(envPort.trim()) : 8081;
        CalculatorWebServer webServer = new CalculatorWebServer(port);
        Runtime.getRuntime().addShutdownHook(new Thread(webServer::stop));
        webServer.start();
        System.out.println("Simple Calculator Web Demo listening on port " + webServer.getPort());
    }

    private void handleRequest(HttpExchange exchange) throws IOException {
        try {
            addSecurityHeaders(exchange.getResponseHeaders());
            String method = exchange.getRequestMethod().toUpperCase(Locale.ROOT);
            String path = normalizePath(exchange.getRequestURI().getPath());

            if ("GET".equals(method) && ("/health".equals(path) || "/actuator/health/readiness".equals(path))) {
                sendJson(exchange, 200, "{\"status\":\"UP\"}");
                return;
            }
            if ("GET".equals(method) && ("/".equals(path) || "/index.html".equals(path))) {
                sendBytes(exchange, 200, "text/html; charset=UTF-8", htmlBytes);
                return;
            }

            String sessionId = resolveSessionId(exchange);
            if ("POST".equals(method) && "/api/reset".equals(path)) {
                sessions.put(sessionId, new SessionHolder());
                SessionHolder fresh = getOrCreateSession(sessionId);
                synchronized (fresh) {
                    sendJson(exchange, 200, buildStateJson(fresh.calculator));
                }
                return;
            }

            SessionHolder holder = getOrCreateSession(sessionId);
            synchronized (holder) {
                holder.lastAccessed = Instant.now();
                Calculator calc = holder.calculator;

                if ("GET".equals(method) && "/api/state".equals(path)) {
                    sendJson(exchange, 200, buildStateJson(calc));
                    return;
                }
                if ("POST".equals(method) && "/api/calculate".equals(path)) {
                    Map<String, String> body = parseSimpleJsonObject(readBody(exchange));
                    Operation op = parseOperation(body.get("op"));
                    calc.calculate(body.get("left"), op, body.get("right"));
                    sendJson(exchange, 200, buildStateJson(calc));
                    return;
                }
                if ("POST".equals(method) && "/api/apply".equals(path)) {
                    Map<String, String> body = parseSimpleJsonObject(readBody(exchange));
                    Operation op = parseOperation(body.get("op"));
                    applyOperation(calc, op, body.get("operand"));
                    sendJson(exchange, 200, buildStateJson(calc));
                    return;
                }
                if ("POST".equals(method) && "/api/clear".equals(path)) {
                    calc.clear();
                    sendJson(exchange, 200, buildStateJson(calc));
                    return;
                }
                if ("POST".equals(method) && "/api/undo".equals(path)) {
                    calc.undo();
                    sendJson(exchange, 200, buildStateJson(calc));
                    return;
                }
                if ("POST".equals(method) && "/api/redo".equals(path)) {
                    calc.redo();
                    sendJson(exchange, 200, buildStateJson(calc));
                    return;
                }
            }

            sendJson(exchange, 404, "{\"error\":\"Endpoint not found\"}");
        } catch (CalculatorException ex) {
            sendJson(exchange, 400, "{\"error\":\"" + escapeJson(ex.getMessage()) + "\"}");
        } catch (Exception ex) {
            sendJson(exchange, 500, "{\"error\":\"Internal server error\"}");
        } finally {
            exchange.close();
        }
    }

    private static void applyOperation(Calculator calc, Operation op, String operand) {
        switch (op) {
            case ADD -> calc.add(operand);
            case SUBTRACT -> calc.subtract(operand);
            case MULTIPLY -> calc.multiply(operand);
            case DIVIDE -> calc.divide(operand);
        }
    }

    private static Operation parseOperation(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidOperandException("運算子 (op) 不可為空");
        }
        try {
            return Operation.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new InvalidOperandException("不支援的運算子: " + raw, ex);
        }
    }

    private SessionHolder getOrCreateSession(String sessionId) {
        if (sessions.size() >= MAX_SESSIONS && !sessions.containsKey(sessionId)) {
            sessions.entrySet().stream()
                    .min(Comparator.comparing(e -> e.getValue().lastAccessed))
                    .map(Map.Entry::getKey)
                    .ifPresent(sessions::remove);
        }
        return sessions.computeIfAbsent(sessionId, k -> new SessionHolder());
    }

    private static String resolveSessionId(HttpExchange exchange) {
        String header = exchange.getRequestHeaders().getFirst("X-Session-Id");
        if (header != null && !header.isBlank() && header.length() <= 64) {
            return header.trim();
        }
        return "default";
    }

    static String normalizePath(String rawPath) {
        if (rawPath == null || rawPath.isEmpty()) {
            return "/";
        }
        String path = rawPath;
        if (path.equals("/calculator") || path.equals("/calculator/")) {
            return "/";
        }
        if (path.startsWith("/calculator/")) {
            path = path.substring("/calculator".length());
        }
        return path;
    }

    static Map<String, String> parseSimpleJsonObject(String json) {
        Map<String, String> result = new HashMap<>();
        if (json == null || json.isBlank()) {
            return result;
        }
        Matcher matcher = JSON_FIELD.matcher(json);
        while (matcher.find()) {
            result.put(matcher.group(1), matcher.group(2));
        }
        return result;
    }

    private static String buildStateJson(Calculator calc) {
        StringBuilder sb = new StringBuilder(256);
        sb.append('{');
        sb.append("\"result\":\"").append(escapeJson(calc.getResult().toPlainString())).append("\",");
        sb.append("\"displayResult\":\"").append(escapeJson(calc.getDisplayResult())).append("\",");
        sb.append("\"fixedScaleDisplayResult\":\"").append(escapeJson(calc.getFixedScaleDisplayResult())).append("\",");
        sb.append("\"canUndo\":").append(calc.canUndo()).append(',');
        sb.append("\"canRedo\":").append(calc.canRedo()).append(',');
        sb.append("\"undoCount\":").append(calc.undoHistorySize()).append(',');
        sb.append("\"redoCount\":").append(calc.redoHistorySize()).append(',');
        sb.append("\"history\":[");
        List<String> descriptions = calc.getUndoHistoryDescriptions();
        for (int i = 0; i < descriptions.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append('"').append(escapeJson(descriptions.get(i))).append('"');
        }
        sb.append("]}");
        return sb.toString();
    }

    private static String escapeJson(String input) {
        if (input == null) {
            return "";
        }
        return input.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }

    private static String readBody(HttpExchange exchange) throws IOException {
        try (InputStream is = exchange.getRequestBody()) {
            return new String(is.readNBytes(4096), StandardCharsets.UTF_8);
        }
    }

    private static void addSecurityHeaders(Headers headers) {
        headers.set("X-Content-Type-Options", "nosniff");
        headers.set("X-Frame-Options", "DENY");
        headers.set("Cache-Control", "no-store");
    }

    private static void sendJson(HttpExchange exchange, int status, String json) throws IOException {
        sendBytes(exchange, status, "application/json; charset=UTF-8", json.getBytes(StandardCharsets.UTF_8));
    }

    private static void sendBytes(HttpExchange exchange, int status, String contentType, byte[] body) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(status, body.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(body);
        }
    }

    private static byte[] loadHtmlResource() throws IOException {
        try (InputStream is = CalculatorWebServer.class.getResourceAsStream("/static/calculator.html")) {
            if (is == null) {
                throw new IOException("Missing resource /static/calculator.html");
            }
            return is.readAllBytes();
        }
    }
}
