
package ru.hackathon.user.controller;

import com.sun.net.httpserver.HttpExchange;
import ru.hackathon.common.http.JsonUtils;
import ru.hackathon.common.http.Router;
import ru.hackathon.common.http.UserContext;
import ru.hackathon.user.dto.RegisterRequest;
import ru.hackathon.user.dto.RegisterResponse;
import ru.hackathon.user.dto.UserResponse;
import ru.hackathon.user.service.UserService;

import java.io.IOException;
import java.util.Map;

public final class UserController {

    private final UserService userService;

    private final UserContext userContext;

    public UserController(
            UserService userService,
            UserContext userContext
    ) {
        this.userService = userService;
        this.userContext = userContext;
    }

    public void registerRoutes(Router router) {

        router.post(
                "/api/v1/users",
                this::register
        );

        router.get(
                "/api/v1/me",
                this::getMe
        );
    }

    public void register(
            HttpExchange exchange,
            Map<String, String> pathParams
    ) throws IOException {

        RegisterRequest request =
                JsonUtils.read(exchange, RegisterRequest.class);

        RegisterResponse response =
                userService.register(request);

        JsonUtils.write(exchange, 200, response);
    }

    public void getMe(
            HttpExchange exchange,
            Map<String, String> pathParams
    ) throws IOException {

        long userId = userContext.requireUserId(exchange);

        UserResponse response =
                userService.getUser(userId);

        JsonUtils.write(exchange, 200, response);
    }
}
