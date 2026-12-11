package ru.hackathon;

import com.sun.net.httpserver.HttpServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.hackathon.common.config.AppConfig;
import ru.hackathon.common.database.Database;
import ru.hackathon.common.database.TransactionManager;
import ru.hackathon.common.http.JsonUtils;
import ru.hackathon.common.http.Router;
import ru.hackathon.common.http.UserContext;
import ru.hackathon.referral.controller.ReferralController;
import ru.hackathon.referral.repository.ReferralRepository;
import ru.hackathon.referral.service.ReferralService;
import ru.hackathon.user.controller.UserController;
import ru.hackathon.user.repository.UserRepository;
import ru.hackathon.user.service.ReferralCodeGenerator;
import ru.hackathon.user.service.UserService;

import ru.hackathon.friendship.controller.FriendshipController;
import ru.hackathon.friendship.repository.FriendRequestRepository;
import ru.hackathon.friendship.repository.FriendshipRepository;
import ru.hackathon.friendship.service.FriendshipService;

import java.net.InetSocketAddress;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class Application {

    private static final Logger log =
            LoggerFactory.getLogger(Application.class);

    public static void main(String[] args) throws Exception {

        AppConfig config = new AppConfig();
        Database database = new Database(config);
        TransactionManager transactionManager = new TransactionManager(database.getDataSource());
        UserRepository userRepository = new UserRepository();
        ReferralRepository referralRepository = new ReferralRepository();
        FriendRequestRepository friendRequestRepository = new FriendRequestRepository();
        FriendshipRepository friendshipRepository = new FriendshipRepository();
        ReferralCodeGenerator referralCodeGenerator = new ReferralCodeGenerator();

        FriendshipService friendshipService = new FriendshipService(transactionManager, userRepository,
                friendRequestRepository, friendshipRepository);

        UserService userService = new UserService(transactionManager, userRepository, referralRepository, referralCodeGenerator        );
        ReferralService referralService = new ReferralService(transactionManager, userRepository, referralRepository);

        UserContext userContext = new UserContext(transactionManager, userRepository);
        UserController userController = new UserController(userService, userContext);
        FriendshipController friendshipController = new FriendshipController(friendshipService, userContext);
        ReferralController referralController = new ReferralController(referralService, userContext);

        Router router = new Router();
        friendshipController.registerRoutes(router);
        router.get("/health", (exchange, params) -> {
            JsonUtils.write(exchange,200, Map.of("status", "UP"));
        });
        friendshipController.registerRoutes(router);
        userController.registerRoutes(router);
        referralController.registerRoutes(router);

        ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

        HttpServer server;

        try {
            server = HttpServer.create(new InetSocketAddress(config.get("server.host"), config.getInt("server.port")),
                    0);

        } catch (Exception e) {
            executor.close();
            database.close();
            throw e;
        }

        server.setExecutor(executor);

        server.createContext("/", router);

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log.info("Stopping application");
            server.stop(2);
            executor.close();
            database.close();
        }));

        server.start();

        log.info("Application started on port {}", config.getInt("server.port"));
    }
}
