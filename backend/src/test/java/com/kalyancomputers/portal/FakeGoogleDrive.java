package com.kalyancomputers.portal;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/** Answers like Google Drive, on this computer only. Tests never reach the real one. */
final class FakeGoogleDrive {

    static final String CLIENT_SECRET = "test-drive-client-key";
    static final String REFRESH_TOKEN = "test-drive-refresh-key";
    static final String ACCESS_TOKEN = "test-drive-access-key";
    static final String UPLOAD_KEY = "test-drive-upload-key";

    final Map<String, byte[]> files = new ConcurrentHashMap<>();
    /** The names of all uploads, as Google Drive got them. */
    final List<String> names = new CopyOnWriteArrayList<>();
    volatile boolean loginEnded;
    volatile boolean full;
    /** Accepts the access token only after a new one was fetched. */
    volatile boolean accessTokenRejected;
    volatile Runnable duringUpload;

    private final AtomicInteger lastId = new AtomicInteger();
    private final HttpServer server;

    FakeGoogleDrive() {
        try {
            server = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        server.createContext("/", this::answer);
        server.start();
    }

    String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    void reset() {
        files.clear();
        names.clear();
        loginEnded = false;
        full = false;
        accessTokenRejected = false;
        duringUpload = null;
    }

    private void answer(HttpExchange exchange) throws IOException {
        byte[] body = exchange.getRequestBody().readAllBytes();
        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod();
        if (path.equals("/token")) {
            accessTokenRejected = false;
            boolean valid = new String(body, StandardCharsets.UTF_8).contains("refresh_token=" + REFRESH_TOKEN);
            if (loginEnded || !valid) {
                send(exchange, 400, "{\"error\":\"invalid_grant\"}");
            } else {
                send(exchange, 200, "{\"access_token\":\"" + ACCESS_TOKEN + "\",\"expires_in\":3599}");
            }
        } else if (path.equals("/upload-session")) {
            if (full) {
                send(exchange, 403, "{\"error\":{\"errors\":[{\"reason\":\"storageQuotaExceeded\"}]}}");
                return;
            }
            if (duringUpload != null) {
                duringUpload.run();
            }
            String id = nextId();
            files.put(id, body);
            send(exchange, 200, "{\"id\":\"" + id + "\"}");
        } else if (accessTokenRejected
                || !("Bearer " + ACCESS_TOKEN).equals(exchange.getRequestHeaders().getFirst("Authorization"))) {
            send(exchange, 401, "{\"error\":{\"errors\":[{\"reason\":\"authError\"}]}}");
        } else if (path.equals("/upload/drive/v3/files")) {
            names.add(new String(body, StandardCharsets.UTF_8).replaceAll(".*\"name\":\"([^\"]*)\".*", "$1"));
            exchange.getResponseHeaders().add("Location", url() + "/upload-session?upload_id=" + UPLOAD_KEY);
            send(exchange, 200, "");
        } else if (path.equals("/drive/v3/files")) {
            send(exchange, 200, method.equals("GET") ? "{\"files\":[]}" : "{\"id\":\"" + nextId() + "\"}");
        } else if (path.startsWith("/drive/v3/files/")) {
            String id = path.substring(path.lastIndexOf('/') + 1);
            byte[] file = method.equals("DELETE") ? files.remove(id) : files.get(id);
            if (file == null) {
                send(exchange, 404, "{\"error\":{\"errors\":[{\"reason\":\"notFound\"}]}}");
            } else if (method.equals("DELETE")) {
                send(exchange, 204, "");
            } else {
                exchange.getResponseHeaders().add("Content-Type", "application/pdf");
                send(exchange, 200, file);
            }
        } else {
            send(exchange, 200, "{}");
        }
    }

    private String nextId() {
        return "drive-" + lastId.incrementAndGet() + "-" + System.nanoTime();
    }

    private static void send(HttpExchange exchange, int status, String json) throws IOException {
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        send(exchange, status, json.getBytes(StandardCharsets.UTF_8));
    }

    private static void send(HttpExchange exchange, int status, byte[] body) throws IOException {
        exchange.sendResponseHeaders(status, body.length == 0 ? -1 : body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }
}
