
package ru.hackathon.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.testcontainers.containers.PostgreSQLContainer;
import ru.hackathon.common.database.TransactionManager;
import ru.hackathon.common.http.JsonUtils;
import ru.hackathon.common.http.Router;
import ru.hackathon.common.http.UserContext;
import ru.hackathon.friendship.controller.FriendshipController;
import ru.hackathon.friendship.repository.FriendRequestRepository;
import ru.hackathon.friendship.repository.FriendshipRepository;
import ru.hackathon.friendship.service.FriendshipService;
import ru.hackathon.referral.controller.ReferralController;
import ru.hackathon.referral.repository.ReferralRepository;
import ru.hackathon.referral.service.ReferralService;
import ru.hackathon.user.controller.UserController;
import ru.hackathon.user.repository.UserRepository;
import ru.hackathon.user.service.ReferralCodeGenerator;
import ru.hackathon.user.service.UserService;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;

public abstract class AbstractIntegrationTest {

    private static PostgreSQLContainer<?> postgres;
    protected static HikariDataSource dataSource;
    private static HttpServer server;
    private static ExecutorService executor;
    protected static String baseUrl;
    protected static final ObjectMapper mapper = new ObjectMapper();
    protected static final HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(5))
                    .build();

    @BeforeAll
    static void startInfrastructure() throws Exception {
        postgres = new PostgreSQLContainer<>("postgres:17-alpine")
                .withDatabaseName("friends_test")
                .withUsername("test")
                .withPassword("test");

        postgres.start();

        HikariConfig config = new HikariConfig();

        config.setJdbcUrl(postgres.getJdbcUrl());
        config.setUsername(postgres.getUsername());
        config.setPassword(postgres.getPassword());
        config.setMaximumPoolSize(10);
        config.setMinimumIdle(1);

        dataSource = new HikariDataSource(config);

        Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .load()
                .migrate();

        TransactionManager transactionManager =
                new TransactionManager(dataSource);

        // Repositories

        UserRepository userRepository =
                new UserRepository();

        ReferralRepository referralRepository =
                new ReferralRepository();

        FriendRequestRepository friendRequestRepository =
                new FriendRequestRepository();

        FriendshipRepository friendshipRepository =
                new FriendshipRepository();

        // Services

        UserService userService = new UserService(
                transactionManager,
                userRepository,
                referralRepository,
                new ReferralCodeGenerator()
        );

        ReferralService referralService = new ReferralService(
                transactionManager,
                userRepository,
                referralRepository
        );

        FriendshipService friendshipService =
                new FriendshipService(
                        transactionManager,
                        userRepository,
                        friendRequestRepository,
                        friendshipRepository
                );

        // HTTP infrastructure

        Router router = new Router();

        UserContext userContext = new UserContext(
                transactionManager,
                userRepository
        );

        new UserController(
                userService,
                userContext
        ).registerRoutes(router);

        new ReferralController(
                referralService,
                userContext
        ).registerRoutes(router);

        new FriendshipController(
                friendshipService,
                userContext
        ).registerRoutes(router);

        router.get("/health", (exchange, params) ->
                JsonUtils.write(
                        exchange,
                        200,
                        Map.of("status", "UP")
                )
        );

        // Random available HTTP port

        server = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0),
                0
        );

        executor = Executors.newVirtualThreadPerTaskExecutor();

        server.setExecutor(executor);
        server.createContext("/", router);
        server.start();

        baseUrl = "http://127.0.0.1:"
                + server.getAddress().getPort()
                + "/api/v1";
    }

    @BeforeEach
    void resetDatabase() throws Exception {

        try (var connection = dataSource.getConnection();
             var statement = connection.createStatement()) {

            statement.execute("""
                    TRUNCATE TABLE
                        friendships,
                        friend_requests,
                        referrals,
                        users
                    RESTART IDENTITY CASCADE
                    """);

            statement.execute("""
                    INSERT INTO users (login, referral_code)
                    VALUES
                        ('U1', 'DEMO0001'),
                        ('U2', 'DEMO0002'),
                        ('U3', 'DEMO0003'),
                        ('U4', 'DEMO0004'),
                        ('U5', 'DEMO0005')
                    """);
        }
    }

    @AfterAll
    static void stopInfrastructure() {

        if (server != null) {
            server.stop(0);
        }

        if (executor != null) {
            executor.close();
        }

        if (dataSource != null) {
            dataSource.close();
        }

        if (postgres != null) {
            postgres.stop();
        }
    }

    protected HttpResponse<String> request(
            String method,
            String path,
            Long userId,
            Object body
    ) throws Exception {

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(10));

        if (userId != null) {

            builder.header(
                    "X-User-Id",
                    String.valueOf(userId)
            );
        }

        if (body != null) {

            builder.header(
                    "Content-Type",
                    "application/json"
            );

            builder.method(
                    method,
                    HttpRequest.BodyPublishers.ofString(
                            mapper.writeValueAsString(body)
                    )
            );

        } else {

            builder.method(
                    method,
                    HttpRequest.BodyPublishers.noBody()
            );
        }

        return client.send(
                builder.build(),
                HttpResponse.BodyHandlers.ofString()
        );
    }

    protected HttpResponse<String> get(
            String path,
            Long userId
    ) throws Exception {

        return request("GET", path, userId, null);
    }

    protected HttpResponse<String> post(
            String path,
            Long userId,
            Object body
    ) throws Exception {

        return request("POST", path, userId, body);
    }

    protected HttpResponse<String> delete(
            String path,
            Long userId
    ) throws Exception {

        return request("DELETE", path, userId, null);
    }

    protected JsonNode json(
            HttpResponse<String> response
    ) throws Exception {

        return mapper.readTree(response.body());
    }

    protected void assertStatus(
            int expected,
            HttpResponse<String> response
    ) {

        assertEquals(
                expected,
                response.statusCode(),
                response.body()
        );
    }

    protected long countRows(String sql) throws Exception {

        try (var connection = dataSource.getConnection();
             var statement = connection.createStatement();
             var resultSet = statement.executeQuery(sql)) {

            resultSet.next();

            return resultSet.getLong(1);
        }
    }
}
