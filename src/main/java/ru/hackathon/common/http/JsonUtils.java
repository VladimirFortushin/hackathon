package ru.hackathon.common.http;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.sun.net.httpserver.HttpExchange;
import ru.hackathon.common.exception.ApiException;

import java.io.IOException;

public final class JsonUtils {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private static final int MAX_BODY_SIZE = 64 * 1024;

    private JsonUtils() {
    }

    public static <T> T read(
            HttpExchange exchange,
            Class<T> type
    ) throws IOException {

        byte[] body = exchange.getRequestBody()
                .readNBytes(MAX_BODY_SIZE + 1);

        if (body.length > MAX_BODY_SIZE) {
            throw new ApiException(
                    413,
                    "PAYLOAD_TOO_LARGE",
                    "Request body is too large"
            );
        }

        if (body.length == 0) {
            throw new ApiException(
                    400,
                    "EMPTY_REQUEST_BODY",
                    "Request body is required"
            );
        }

        try {
            T result = MAPPER.readValue(body, type);

            if (result == null) {
                throw new ApiException(
                        400,
                        "INVALID_JSON",
                        "Request body must not be null"
                );
            }

            return result;

        } catch (JsonProcessingException e) {
            throw new ApiException(
                    400,
                    "INVALID_JSON",
                    "Invalid JSON request body"
            );
        }
    }

    public static void write(
            HttpExchange exchange,
            int status,
            Object body
    ) throws IOException {

        if (status == 204) {
            exchange.sendResponseHeaders(204, -1);
            return;
        }

        byte[] response = MAPPER.writeValueAsBytes(body);

        exchange.getResponseHeaders().set(
                "Content-Type",
                "application/json; charset=UTF-8"
        );

        exchange.sendResponseHeaders(status, response.length);

        exchange.getResponseBody().write(response);
    }
}
