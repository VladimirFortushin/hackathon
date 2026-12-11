package ru.hackathon.common.http;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.hackathon.common.exception.ApiException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class Router implements HttpHandler {

    private static final Logger log =
            LoggerFactory.getLogger(Router.class);

    private final List<Route> routes = new ArrayList<>();

    @FunctionalInterface
    public interface RouteHandler {

        void handle(
                HttpExchange exchange,
                Map<String, String> pathParams
        ) throws Exception;
    }

    private record Route(
            String method,
            String path,
            RouteHandler handler
    ) {
    }

    public record ErrorResponse(
            int status,
            String code,
            String message
    ) {
    }

    public void get(String path, RouteHandler handler) {
        register("GET", path, handler);
    }

    public void post(String path, RouteHandler handler) {
        register("POST", path, handler);
    }

    public void delete(String path, RouteHandler handler) {
        register("DELETE", path, handler);
    }

    public void register(
            String method,
            String path,
            RouteHandler handler
    ) {
        routes.add(new Route(method, path, handler));
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {

        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();

        long startedAt = System.nanoTime();

        try {
            dispatch(exchange, method, path);

        } catch (ApiException e) {

            if (exchange.getResponseCode() == -1) {
                JsonUtils.write(
                        exchange,
                        e.getStatus(),
                        new ErrorResponse(
                                e.getStatus(),
                                e.getCode(),
                                e.getMessage()
                        )
                );
            }

        } catch (Exception e) {

            log.error("Unhandled error: {} {}", method, path, e);

            if (exchange.getResponseCode() == -1) {
                JsonUtils.write(
                        exchange,
                        500,
                        new ErrorResponse(
                                500,
                                "INTERNAL_SERVER_ERROR",
                                "Internal server error"
                        )
                );
            }

        } finally {

            long durationMs =
                    (System.nanoTime() - startedAt) / 1_000_000;

            log.info(
                    "{} {} -> {} ({} ms)",
                    method,
                    path,
                    exchange.getResponseCode(),
                    durationMs
            );

            exchange.close();
        }
    }

    private void dispatch(
            HttpExchange exchange,
            String method,
            String path
    ) throws Exception {

        Set<String> allowedMethods = new LinkedHashSet<>();

        for (Route route : routes) {

            Map<String, String> params =
                    match(route.path(), path);

            if (params == null) {
                continue;
            }

            allowedMethods.add(route.method());

            if (route.method().equals(method)) {
                route.handler().handle(exchange, params);
                return;
            }
        }

        if (!allowedMethods.isEmpty()) {

            exchange.getResponseHeaders().set(
                    "Allow",
                    String.join(", ", allowedMethods)
            );

            throw new ApiException(
                    405,
                    "METHOD_NOT_ALLOWED",
                    "HTTP method is not allowed"
            );
        }

        throw new ApiException(
                404,
                "ENDPOINT_NOT_FOUND",
                "Endpoint not found"
        );
    }

    private Map<String, String> match(
            String template,
            String path
    ) {

        String[] templateParts = template.split("/", -1);
        String[] pathParts = path.split("/", -1);

        if (templateParts.length != pathParts.length) {
            return null;
        }

        Map<String, String> params = new HashMap<>();

        for (int i = 0; i < templateParts.length; i++) {

            String expected = templateParts[i];
            String actual = pathParts[i];

            if (expected.startsWith("{")
                    && expected.endsWith("}")) {

                if (actual.isEmpty()) {
                    return null;
                }

                String name = expected.substring(
                        1,
                        expected.length() - 1
                );

                params.put(name, actual);

            } else if (!expected.equals(actual)) {

                return null;
            }
        }

        return params;
    }

    public static long requireLongParam(
            Map<String, String> params,
            String name
    ) {
        try {
            long value = Long.parseLong(params.get(name));

            if (value <= 0) {
                throw new NumberFormatException();
            }

            return value;

        } catch (NumberFormatException e) {

            throw new ApiException(
                    400,
                    "INVALID_PATH_PARAMETER",
                    "Invalid path parameter: " + name
            );
        }
    }
}
