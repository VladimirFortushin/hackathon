
package ru.hackathon.common.http;

import com.sun.net.httpserver.HttpExchange;
import ru.hackathon.common.database.TransactionManager;
import ru.hackathon.common.exception.ApiException;
import ru.hackathon.user.repository.UserRepository;

public final class UserContext {

    private static final String USER_ID_HEADER = "X-User-Id";

    private final TransactionManager transactionManager;

    private final UserRepository userRepository;

    public UserContext(
            TransactionManager transactionManager,
            UserRepository userRepository
    ) {
        this.transactionManager = transactionManager;
        this.userRepository = userRepository;
    }

    public long requireUserId(HttpExchange exchange) {

        String header = exchange.getRequestHeaders()
                .getFirst(USER_ID_HEADER);

        if (header == null || header.isBlank()) {
            throw unauthorized();
        }

        long userId;

        try {

            userId = Long.parseLong(header);

            if (userId <= 0) {
                throw unauthorized();
            }

        } catch (NumberFormatException e) {

            throw unauthorized();
        }

        boolean exists = transactionManager.execute(
                connection -> userRepository.existsById(
                        connection,
                        userId
                )
        );

        if (!exists) {
            throw unauthorized();
        }

        return userId;
    }

    private ApiException unauthorized() {

        return new ApiException(
                401,
                "UNAUTHORIZED",
                "Missing or invalid X-User-Id header"
        );
    }
}
