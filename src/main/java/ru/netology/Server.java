package ru.netology;

import java.io.*;
import java.net.Socket;
import java.net.ServerSocket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

class Server {
    private final Map<String, Map<String, Handler>> handlers;
    private ExecutorService threadPool;
    private volatile boolean isRunning;

    public Server() {
        this.handlers = new ConcurrentHashMap<>();
        this.isRunning = false;
    }

    public void addHandler(String method, String path, Handler handler) {
        handlers.computeIfAbsent(method.toUpperCase(), k -> new ConcurrentHashMap<>())
                .put(path, handler);
    }

    public void listen(int port) {
        this.threadPool = Executors.newFixedThreadPool(64);
        this.isRunning = true;

        System.out.println("Server starting on port " + port);

        try (final var serverSocket = new ServerSocket(port)) {
            while (isRunning) {
                try {
                    final var socket = serverSocket.accept();
                    threadPool.submit(() -> handleConnection(socket));
                } catch (IOException e) {
                    if (isRunning) {
                        System.err.println("Error accepting connection: " + e.getMessage());
                    }
                }
            }
        } catch (IOException e) {
            System.err.println("Server error: " + e.getMessage());
        } finally {
            stop();
        }
    }

    public void stop() {
        isRunning = false;
        if (threadPool != null) {
            threadPool.shutdown();
            System.out.println("Server stopped");
        }
    }

    private void handleConnection(Socket socket) {
        try (
                socket;
                final var in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                final var out = new BufferedOutputStream(socket.getOutputStream());
        ) {
            processRequest(in, out);
        } catch (IOException e) {
            System.err.println("Error handling connection: " + e.getMessage());
        }
    }

    private void processRequest(BufferedReader in, BufferedOutputStream out) throws IOException {
        final var requestLine = in.readLine();
        if (requestLine == null || requestLine.isEmpty()) {
            return;
        }

        final var parts = requestLine.split(" ");
        if (parts.length != 3) {
            sendErrorResponse(out, 400, "Bad Request");
            return;
        }

        final var method = parts[0].toUpperCase();
        final var path = parts[1];

        // Парсим запрос
        Request request = parseRequest(in, method, path);

        // Ищем подходящий обработчик
        Handler handler = findHandler(method, request.getPath());
        if (handler != null) {
            try {
                handler.handle(request, out);
            } catch (Exception e) {
                System.err.println("Handler error: " + e.getMessage());
                sendErrorResponse(out, 500, "Internal Server Error");
            }
        } else {
            sendErrorResponse(out, 404, "Not Found");
        }
    }

    private Handler findHandler(String method, String path) {
        Map<String, Handler> methodHandlers = handlers.get(method);
        if (methodHandlers != null) {
            // Сначала ищем точное совпадение
            Handler exactHandler = methodHandlers.get(path);
            if (exactHandler != null) {
                return exactHandler;
            }

            // Затем ищем по паттернам (простая реализация)
            for (Map.Entry<String, Handler> entry : methodHandlers.entrySet()) {
                if (matchesPattern(entry.getKey(), path)) {
                    return entry.getValue();
                }
            }
        }
        return null;
    }

    private boolean matchesPattern(String pattern, String path) {
        // Простая реализация сопоставления паттернов
        // Можно улучшить для поддержки сложных паттернов типа /users/{id}/posts/{postId}
        if (pattern.contains("{") && pattern.contains("}")) {
            String[] patternParts = pattern.split("/");
            String[] pathParts = path.split("/");

            if (patternParts.length != pathParts.length) {
                return false;
            }

            for (int i = 0; i < patternParts.length; i++) {
                if (!patternParts[i].startsWith("{") && !patternParts[i].endsWith("}") &&
                        !patternParts[i].equals(pathParts[i])) {
                    return false;
                }
            }
            return true;
        }

        return pattern.equals(path);
    }

    private Request parseRequest(BufferedReader in, String method, String path) throws IOException {
        Request request = new Request(method, path);

        // Парсим заголовки
        String line;
        while ((line = in.readLine()) != null && !line.isEmpty()) {
            int colonIndex = line.indexOf(":");
            if (colonIndex > 0) {
                String headerName = line.substring(0, colonIndex).trim();
                String headerValue = line.substring(colonIndex + 1).trim();
                request.addHeader(headerName, headerValue);
            }
        }

        // Парсим query parameters из URL
        int queryIndex = path.indexOf("?");
        if (queryIndex > 0) {
            String queryString = path.substring(queryIndex + 1);
            parseQueryParams(queryString, request);
            request.setPath(path.substring(0, queryIndex));
        }

        // Парсим тело запроса
        String contentLengthHeader = request.getHeader("Content-Length");
        if (contentLengthHeader != null) {
            try {
                int contentLength = Integer.parseInt(contentLengthHeader);
                if (contentLength > 0) {
                    char[] bodyChars = new char[contentLength];
                    int bytesRead = in.read(bodyChars, 0, contentLength);
                    if (bytesRead > 0) {
                        String body = new String(bodyChars, 0, bytesRead);
                        request.setBody(body);

                        // Если это форма, парсим параметры из тела
                        String contentType = request.getHeader("Content-Type");
                        if (contentType != null && contentType.contains("application/x-www-form-urlencoded")) {
                            parseQueryParams(body, request);
                        }
                    }
                }
            } catch (NumberFormatException e) {
                // Игнорируем неверный Content-Length
            }
        }

        return request;
    }

    private void parseQueryParams(String queryString, Request request) {
        String[] pairs = queryString.split("&");
        for (String pair : pairs) {
            int idx = pair.indexOf("=");
            if (idx > 0) {
                try {
                    String key = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8.name());
                    String value = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8.name());
                    request.addQueryParam(key, value);
                } catch (UnsupportedEncodingException e) {
                    // ignore malformed parameters
                }
            }
        }
    }

    private void sendErrorResponse(BufferedOutputStream out, int statusCode, String statusText) throws IOException {
        String response = String.format(
                "HTTP/1.1 %d %s\r\n" +
                        "Content-Length: 0\r\n" +
                        "Connection: close\r\n" +
                        "\r\n",
                statusCode, statusText
        );
        out.write(response.getBytes(StandardCharsets.UTF_8));
        out.flush();
    }
}