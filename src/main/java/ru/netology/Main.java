package ru.netology;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

public class Main {
    public static void main(String[] args) {
        final var server = new Server();

        // добавление хендлеров (обработчиков)
        server.addHandler("GET", "/messages", (request, responseStream) -> {
            String responseBody = "GET messages handler: " + request.getQueryParams();
            sendResponse(responseStream, 200, "OK", "text/plain", responseBody);
        });

        server.addHandler("POST", "/messages", (request, responseStream) -> {
            String responseBody = "POST messages handler. Body: " + request.getBody();
            sendResponse(responseStream, 200, "OK", "text/plain", responseBody);
        });

        // Пример с параметрами
        server.addHandler("GET", "/users/{id}", (request, responseStream) -> {
            String userId = request.getPath().split("/")[2]; // простой способ получить ID
            String responseBody = "User ID: " + userId + ", Query: " + request.getQueryParams();
            sendResponse(responseStream, 200, "OK", "text/plain", responseBody);
        });

        server.listen(9999);
    }

    private static void sendResponse(BufferedOutputStream out, int statusCode, String statusText,
                                     String contentType, String body) throws IOException {
        byte[] content = body.getBytes(StandardCharsets.UTF_8);
        String response = String.format(
                "HTTP/1.1 %d %s\r\n" +
                        "Content-Type: %s; charset=utf-8\r\n" +
                        "Content-Length: %d\r\n" +
                        "Connection: close\r\n" +
                        "\r\n" +
                        "%s",
                statusCode, statusText, contentType, content.length, body
        );
        out.write(response.getBytes(StandardCharsets.UTF_8));
        out.flush();
    }
}



