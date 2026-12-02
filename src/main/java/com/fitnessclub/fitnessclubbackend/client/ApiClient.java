package com.fitnessclub.fitnessclubbackend.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

/**
 * Отвечает только за общение с сервером: отправляет HTTP-запросы с логином и паролем (Basic)
 * и возвращает ответ в виде JSON. Меню и вывод на экран здесь не нужны.
 * Если сервер вернул ошибку, бросает ApiException с понятным текстом.
 */
public class ApiClient {

    private final String baseUrl;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    private final ObjectMapper mapper = new ObjectMapper();
    private String authHeader;

    public ApiClient(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    /** Запоминает логин и пароль, они отправляются с каждым запросом */
    public void setCredentials(String email, String password) {
        String raw = email + ":" + password;
        authHeader = "Basic " + Base64.getEncoder().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    public JsonNode get(String path) {
        return send("GET", path, null);
    }

    /** body - любой объект (например Map), он превратится в JSON; для запросов без тела передаётся null */
    public JsonNode post(String path, Object body) {
        return send("POST", path, body);
    }

    public JsonNode delete(String path) {
        return send("DELETE", path, null);
    }

    private JsonNode send(String method, String path, Object body) {
        try {
            HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl + path))
                    .timeout(Duration.ofSeconds(15))
                    .header("Accept", "application/json");
            if (authHeader != null) {
                builder.header("Authorization", authHeader);
            }
            if (body == null) {
                builder.method(method, HttpRequest.BodyPublishers.noBody());
            } else {
                builder.header("Content-Type", "application/json; charset=UTF-8");
                builder.method(method, HttpRequest.BodyPublishers.ofString(
                        mapper.writeValueAsString(body), StandardCharsets.UTF_8));
            }
            HttpResponse<String> response = httpClient.send(
                    builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            return handle(response);
        } catch (IOException e) {
            throw new ApiException("Нет связи с сервером " + baseUrl + ". Проверь, что он запущен");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiException("Запрос прерван");
        }
    }

    private JsonNode handle(HttpResponse<String> response) throws IOException {
        int status = response.statusCode();
        if (status >= 200 && status < 300) {
            return mapper.readTree(response.body());
        }
        throw new ApiException(errorText(status, response.body()));
    }

    // Сервер присылает ошибки в JSON с полем message (на 401 тела нет совсем)
    private String errorText(int status, String body) {
        if (status == 401) {
            return "Неверный логин или пароль";
        }
        try {
            String message = mapper.readTree(body).path("message").asText();
            if (!message.isEmpty()) {
                return message;
            }
        } catch (IOException ignored) {
            // тело не в формате JSON, покажем только код ответа
        }
        return "Сервер вернул код " + status;
    }

    /** Ошибка общения с сервером: нет связи или сервер ответил отказом */
    public static class ApiException extends RuntimeException {
        public ApiException(String message) {
            super(message);
        }
    }
}