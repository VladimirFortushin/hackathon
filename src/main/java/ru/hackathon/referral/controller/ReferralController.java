package ru.hackathon.referral.controller;

import com.sun.net.httpserver.HttpExchange;
import ru.hackathon.common.http.JsonUtils;
import ru.hackathon.common.http.Router;
import ru.hackathon.common.http.UserContext;
import ru.hackathon.referral.dto.ReferralCodeResponse;
import ru.hackathon.referral.dto.ReferralListResponse;
import ru.hackathon.referral.service.ReferralService;

import java.io.IOException;
import java.util.Map;

public final class ReferralController {

    private final ReferralService referralService;

    private final UserContext userContext;

    public ReferralController(
            ReferralService referralService,
            UserContext userContext
    ) {
        this.referralService = referralService;
        this.userContext = userContext;
    }

    public void registerRoutes(Router router) {

        router.get(
                "/api/v1/me/referral-code",
                this::getReferralCode
        );

        router.get(
                "/api/v1/me/referrals",
                this::getReferrals
        );
    }

    public void getReferralCode(
            HttpExchange exchange,
            Map<String, String> pathParams
    ) throws IOException {

        long userId = userContext.requireUserId(exchange);

        ReferralCodeResponse response =
                referralService.getReferralCode(userId);

        JsonUtils.write(exchange, 200, response);
    }

    public void getReferrals(
            HttpExchange exchange,
            Map<String, String> pathParams
    ) throws IOException {

        long userId = userContext.requireUserId(exchange);

        ReferralListResponse response =
                referralService.getReferrals(userId);

        JsonUtils.write(exchange, 200, response);
    }
}
