
package ru.hackathon.friendship.controller;

import com.sun.net.httpserver.HttpExchange;
import ru.hackathon.common.http.JsonUtils;
import ru.hackathon.common.http.Router;
import ru.hackathon.common.http.UserContext;
import ru.hackathon.friendship.dto.SendFriendRequest;
import ru.hackathon.friendship.service.FriendshipService;

import java.io.IOException;
import java.util.Map;

public final class FriendshipController {

    private final FriendshipService friendshipService;
    private final UserContext userContext;

    public FriendshipController(FriendshipService friendshipService, UserContext userContext) {
        this.friendshipService = friendshipService;
        this.userContext = userContext;
    }

    public void registerRoutes(Router router) {
        router.post("/api/v1/friend-requests", this::sendRequest);
        router.get("/api/v1/friend-requests/incoming", this::getIncoming);
        router.get("/api/v1/friend-requests/outgoing", this::getOutgoing);
        router.post("/api/v1/friend-requests/{id}/accept", this::accept);
        router.post("/api/v1/friend-requests/{id}/reject", this::reject);
        router.post("/api/v1/friend-requests/{id}/cancel", this::cancel);
        router.get("/api/v1/me/friends", this::getFriends);
        router.delete("/api/v1/me/friends/{id}", this::deleteFriend);
    }

    public void sendRequest(HttpExchange exchange, Map<String, String> pathParams) throws IOException {
        long userId = userContext.requireUserId(exchange);
        SendFriendRequest request = JsonUtils.read(exchange, SendFriendRequest.class);
        JsonUtils.write(exchange, 200, friendshipService.sendRequest(userId, request));
    }

    public void getIncoming(HttpExchange exchange, Map<String, String> pathParams) throws IOException {
        long userId = userContext.requireUserId(exchange);
        JsonUtils.write(exchange,200, friendshipService.getIncoming(userId));
    }

    public void getOutgoing(HttpExchange exchange, Map<String, String> pathParams) throws IOException {
        long userId = userContext.requireUserId(exchange);
        JsonUtils.write(exchange, 200, friendshipService.getOutgoing(userId));
    }

    public void accept(HttpExchange exchange, Map<String, String> pathParams) throws IOException {
        long userId = userContext.requireUserId(exchange);
        long requestId = Router.requireLongParam(pathParams, "id");
        JsonUtils.write(exchange, 200, friendshipService.accept(userId, requestId));
    }

    public void reject(HttpExchange exchange, Map<String, String> pathParams) throws IOException {
        long userId = userContext.requireUserId(exchange);
        long requestId = Router.requireLongParam(pathParams, "id");

        JsonUtils.write(exchange, 200, friendshipService.reject(userId, requestId));
    }

    public void cancel(HttpExchange exchange, Map<String, String> pathParams) throws IOException {
        long userId = userContext.requireUserId(exchange);
        long requestId = Router.requireLongParam(pathParams, "id");
        JsonUtils.write(exchange, 200, friendshipService.cancel(userId, requestId));
    }

    public void getFriends(HttpExchange exchange, Map<String, String> pathParams) throws IOException {

        long userId = userContext.requireUserId(exchange);
        JsonUtils.write(exchange, 200, friendshipService.getFriends(userId));
    }

    public void deleteFriend(HttpExchange exchange, Map<String, String> pathParams) throws IOException {
        long userId = userContext.requireUserId(exchange);
        long friendId = Router.requireLongParam(pathParams, "id");
        friendshipService.deleteFriend(userId, friendId);
        JsonUtils.write(exchange, 204, null);
    }
}
