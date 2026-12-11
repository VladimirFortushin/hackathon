package ru.hackathon.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class UserIntegrationTest extends AbstractIntegrationTest {

    @Test
    @DisplayName("Registration without referral code")
    void registerWithoutReferralCode() throws Exception {

        var response = post(
                "/users",
                null,
                Map.of("login", "U6")
        );

        assertStatus(200, response);

        var body = json(response);

        assertTrue(body.get("id").asLong() > 0);
        assertEquals("U6", body.get("login").asText());

        assertTrue(
                body.get("referralCode")
                        .asText()
                        .matches("[A-Z0-9]{8}")
        );

        assertTrue(body.get("inviterId").isNull());

        assertEquals(
                6,
                countRows("SELECT count(*) FROM users")
        );

        assertEquals(
                0,
                countRows("SELECT count(*) FROM referrals")
        );
    }

    @Test
    @DisplayName("Registration with valid referral code")
    void registerWithReferralCode() throws Exception {

        var response = post(
                "/users",
                null,
                Map.of(
                        "login", "U6",
                        "referralCode", "DEMO0001"
                )
        );

        assertStatus(200, response);

        var body = json(response);

        assertEquals(1, body.get("inviterId").asLong());

        assertNotEquals(
                "DEMO0001",
                body.get("referralCode").asText()
        );

        assertEquals(
                1,
                countRows("SELECT count(*) FROM referrals")
        );

        assertEquals(
                0,
                countRows("SELECT count(*) FROM friendships")
        );
    }

    @Test
    @DisplayName("Duplicate login returns 409")
    void duplicateLogin() throws Exception {

        var response = post(
                "/users",
                null,
                Map.of("login", "U1")
        );

        assertStatus(409, response);

        assertEquals(
                "LOGIN_ALREADY_EXISTS",
                json(response).get("code").asText()
        );

        assertEquals(
                5,
                countRows("SELECT count(*) FROM users")
        );
    }

    @Test
    @DisplayName("Invalid referral code does not create user")
    void invalidReferralCode() throws Exception {

        var response = post(
                "/users",
                null,
                Map.of(
                        "login", "U6",
                        "referralCode", "ZZZZZZZZ"
                )
        );

        assertStatus(400, response);

        assertEquals(
                5,
                countRows("SELECT count(*) FROM users")
        );

        assertEquals(
                0,
                countRows("SELECT count(*) FROM referrals")
        );
    }

    @Test
    @DisplayName("Referral code can be reused")
    void reusableReferralCode() throws Exception {

        var first = post(
                "/users",
                null,
                Map.of(
                        "login", "U6",
                        "referralCode", "DEMO0001"
                )
        );

        var second = post(
                "/users",
                null,
                Map.of(
                        "login", "U7",
                        "referralCode", "DEMO0001"
                )
        );

        assertStatus(200, first);
        assertStatus(200, second);

        assertEquals(
                1,
                json(first).get("inviterId").asLong()
        );

        assertEquals(
                1,
                json(second).get("inviterId").asLong()
        );

        assertNotEquals(
                json(first).get("referralCode").asText(),
                json(second).get("referralCode").asText()
        );

        var referrals = get("/me/referrals", 1L);

        assertStatus(200, referrals);

        var body = json(referrals);

        assertEquals(2, body.get("total").asInt());
        assertEquals(2, body.get("items").size());

        assertEquals(
                "U6",
                body.get("items").get(0).get("login").asText()
        );

        assertEquals(
                "U7",
                body.get("items").get(1).get("login").asText()
        );
    }

    @Test
    @DisplayName("Personal referral code is permanent")
    void permanentReferralCode() throws Exception {

        var first = get("/me/referral-code", 1L);
        var second = get("/me/referral-code", 1L);

        assertStatus(200, first);
        assertStatus(200, second);

        assertEquals(
                "DEMO0001",
                json(first).get("referralCode").asText()
        );

        assertEquals(json(first), json(second));
    }

    @Test
    @DisplayName("User sees only own referrals")
    void referralIsolation() throws Exception {

        assertStatus(
                200,
                post(
                        "/users",
                        null,
                        Map.of(
                                "login", "U6",
                                "referralCode", "DEMO0001"
                        )
                )
        );

        var first = get("/me/referrals", 1L);
        var second = get("/me/referrals", 2L);

        assertStatus(200, first);
        assertStatus(200, second);

        assertEquals(1, json(first).get("total").asInt());
        assertEquals(0, json(second).get("total").asInt());
        assertEquals(0, json(second).get("items").size());
    }

    @Test
    @DisplayName("Missing or unknown identity returns 401")
    void unauthorizedAccess() throws Exception {

        assertStatus(401, get("/me", null));

        assertStatus(401, get("/me", 99999L));

        assertStatus(401, get("/me/referral-code", null));

        assertStatus(401, get("/me/referrals", null));
    }

    @Test
    @DisplayName("Blank login returns 400")
    void invalidLogin() throws Exception {

        assertStatus(
                400,
                post(
                        "/users",
                        null,
                        Map.of("login", "   ")
                )
        );

        assertEquals(
                5,
                countRows("SELECT count(*) FROM users")
        );
    }

    @Test
    @DisplayName("Concurrent duplicate registration")
    void concurrentRegistration() throws Exception {

        try (var executor =
                     java.util.concurrent.Executors
                             .newVirtualThreadPerTaskExecutor()) {

            var barrier =
                    new java.util.concurrent.CyclicBarrier(2);

            var first = executor.submit(() -> {

                barrier.await(
                        5,
                        java.util.concurrent.TimeUnit.SECONDS
                );

                return post(
                        "/users",
                        null,
                        Map.of("login", "U6")
                );
            });

            var second = executor.submit(() -> {

                barrier.await(
                        5,
                        java.util.concurrent.TimeUnit.SECONDS
                );

                return post(
                        "/users",
                        null,
                        Map.of("login", "U6")
                );
            });

            var statuses = java.util.List.of(
                    first.get().statusCode(),
                    second.get().statusCode()
            ).stream().sorted().toList();

            assertEquals(
                    java.util.List.of(200, 409),
                    statuses
            );

            assertEquals(
                    1,
                    countRows("""
                            SELECT count(*)
                            FROM users
                            WHERE login = 'U6'
                            """)
            );
        }
    }
}
