
package ru.hackathon.integration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class FriendshipIntegrationTest extends AbstractIntegrationTest {

    private long sendRequest(
            long senderId,
            long receiverId
    ) throws Exception {

        var response = post(
                "/friend-requests",
                senderId,
                Map.of("receiverId", receiverId)
        );

        assertStatus(200, response);

        return json(response).get("id").asLong();
    }

    private String action(long requestId, String action) {

        return "/friend-requests/"
                + requestId
                + "/"
                + action;
    }

    @Test
    @DisplayName("Create pending friend request")
    void createFriendRequest() throws Exception {

        long requestId = sendRequest(1, 2);

        var incoming = get(
                "/friend-requests/incoming",
                2L
        );

        assertStatus(200, incoming);

        var body = json(incoming);

        assertEquals(1, body.size());

        assertEquals(
                requestId,
                body.get(0).get("id").asLong()
        );

        assertEquals(
                "pending",
                body.get(0).get("status").asText()
        );

        assertEquals(
                0,
                countRows("SELECT count(*) FROM friendships")
        );
    }

    @Test
    @DisplayName("Duplicate pending request is idempotent")
    void duplicatePendingRequest() throws Exception {

        long first = sendRequest(1, 2);
        long second = sendRequest(1, 2);

        assertEquals(first, second);

        assertEquals(
                1,
                countRows("SELECT count(*) FROM friend_requests")
        );
    }

    @Test
    @DisplayName("Opposite pending request returns 409")
    void oppositeRequest() throws Exception {

        sendRequest(1, 2);

        var response = post(
                "/friend-requests",
                2L,
                Map.of("receiverId", 1)
        );

        assertStatus(409, response);

        assertEquals(
                1,
                countRows("SELECT count(*) FROM friend_requests")
        );
    }

    @Test
    @DisplayName("Self request returns 400")
    void selfRequest() throws Exception {

        assertStatus(
                400,
                post(
                        "/friend-requests",
                        1L,
                        Map.of("receiverId", 1)
                )
        );
    }

    @Test
    @DisplayName("Unknown receiver returns 404")
    void unknownReceiver() throws Exception {

        assertStatus(
                404,
                post(
                        "/friend-requests",
                        1L,
                        Map.of("receiverId", 99999)
                )
        );
    }

    @Test
    @DisplayName("Accept creates symmetric friendship")
    void acceptCreatesFriendship() throws Exception {

        long requestId = sendRequest(1, 2);

        var accepted = post(
                action(requestId, "accept"),
                2L,
                null
        );

        assertStatus(200, accepted);

        assertEquals(
                "accepted",
                json(accepted).get("status").asText()
        );

        var firstFriends = get("/me/friends", 1L);
        var secondFriends = get("/me/friends", 2L);

        assertStatus(200, firstFriends);
        assertStatus(200, secondFriends);

        var first = json(firstFriends);
        var second = json(secondFriends);

        assertEquals(1, first.size());
        assertEquals(1, second.size());

        assertEquals(2, first.get(0).get("id").asLong());
        assertEquals(1, second.get(0).get("id").asLong());

        assertEquals(
                "U2",
                first.get(0).get("login").asText()
        );

        assertEquals(
                1,
                countRows("SELECT count(*) FROM friendships")
        );

        assertEquals(
                0,
                json(get("/friend-requests/incoming", 2L)).size()
        );
    }

    @Test
    @DisplayName("Repeated acceptance does not duplicate friendship")
    void repeatedAcceptance() throws Exception {

        long requestId = sendRequest(1, 2);

        assertStatus(
                200,
                post(action(requestId, "accept"), 2L, null)
        );

        assertStatus(
                200,
                post(action(requestId, "accept"), 2L, null)
        );

        assertEquals(
                1,
                countRows("SELECT count(*) FROM friendships")
        );
    }

    @Test
    @DisplayName("Reject closes request without friendship")
    void rejectRequest() throws Exception {

        long requestId = sendRequest(1, 2);

        var rejected = post(
                action(requestId, "reject"),
                2L,
                null
        );

        assertStatus(200, rejected);

        assertEquals(
                "rejected",
                json(rejected).get("status").asText()
        );

        assertStatus(
                200,
                post(action(requestId, "reject"), 2L, null)
        );

        assertEquals(
                0,
                countRows("SELECT count(*) FROM friendships")
        );

        assertEquals(
                0,
                json(get("/friend-requests/incoming", 2L)).size()
        );

        long newRequestId = sendRequest(1, 2);

        assertNotEquals(requestId, newRequestId);

        assertEquals(
                2,
                countRows("SELECT count(*) FROM friend_requests")
        );
    }

    @Test
    @DisplayName("Closed request cannot change decision")
    void closedRequestConflict() throws Exception {

        long acceptedId = sendRequest(1, 2);

        assertStatus(
                200,
                post(action(acceptedId, "accept"), 2L, null)
        );

        assertStatus(
                409,
                post(action(acceptedId, "reject"), 2L, null)
        );

        long rejectedId = sendRequest(3, 4);

        assertStatus(
                200,
                post(action(rejectedId, "reject"), 4L, null)
        );

        assertStatus(
                409,
                post(action(rejectedId, "accept"), 4L, null)
        );
    }

    @Test
    @DisplayName("Only receiver can accept or reject")
    void forbiddenDecision() throws Exception {

        long requestId = sendRequest(1, 2);

        assertStatus(
                403,
                post(action(requestId, "accept"), 1L, null)
        );

        assertStatus(
                403,
                post(action(requestId, "accept"), 3L, null)
        );

        assertStatus(
                403,
                post(action(requestId, "reject"), 1L, null)
        );

        assertStatus(
                403,
                post(action(requestId, "reject"), 3L, null)
        );

        assertEquals(
                1,
                countRows("""
                        SELECT count(*)
                        FROM friend_requests
                        WHERE status = 'pending'
                        """)
        );
    }

    @Test
    @DisplayName("Unknown request returns 404")
    void unknownRequest() throws Exception {

        assertStatus(
                404,
                post(action(99999, "accept"), 2L, null)
        );
    }

    @Test
    @DisplayName("Existing friends cannot send new request")
    void alreadyFriends() throws Exception {

        long requestId = sendRequest(1, 2);

        assertStatus(
                200,
                post(action(requestId, "accept"), 2L, null)
        );

        assertStatus(
                409,
                post(
                        "/friend-requests",
                        1L,
                        Map.of("receiverId", 2)
                )
        );

        assertStatus(
                409,
                post(
                        "/friend-requests",
                        2L,
                        Map.of("receiverId", 1)
                )
        );
    }

    @Test
    @DisplayName("Friendship deletion is symmetric and idempotent")
    void deleteFriendship() throws Exception {

        long requestId = sendRequest(1, 2);

        assertStatus(
                200,
                post(action(requestId, "accept"), 2L, null)
        );

        assertStatus(
                204,
                delete("/me/friends/1", 2L)
        );

        assertStatus(
                204,
                delete("/me/friends/2", 1L)
        );

        assertEquals(0, json(get("/me/friends", 1L)).size());
        assertEquals(0, json(get("/me/friends", 2L)).size());

        assertEquals(
                0,
                countRows("SELECT count(*) FROM friendships")
        );

        assertEquals(
                1,
                countRows("""
                        SELECT count(*)
                        FROM friend_requests
                        WHERE status = 'accepted'
                        """)
        );
    }

    @Test
    @DisplayName("Old accepted request cannot restore friendship")
    void oldRequestDoesNotRestoreFriendship() throws Exception {

        long requestId = sendRequest(1, 2);

        assertStatus(
                200,
                post(action(requestId, "accept"), 2L, null)
        );

        assertStatus(
                204,
                delete("/me/friends/2", 1L)
        );

        assertStatus(
                200,
                post(action(requestId, "accept"), 2L, null)
        );

        assertEquals(
                0,
                countRows("SELECT count(*) FROM friendships")
        );

        assertNotEquals(
                requestId,
                sendRequest(1, 2)
        );
    }

    @Test
    @DisplayName("Friendship deletion does not remove referral")
    void friendshipIndependentFromReferral() throws Exception {

        var registered = post(
                "/users",
                null,
                Map.of(
                        "login", "U6",
                        "referralCode", "DEMO0001"
                )
        );

        assertStatus(200, registered);

        long invitedId = json(registered).get("id").asLong();

        long requestId = sendRequest(1, invitedId);

        assertStatus(
                200,
                post(
                        action(requestId, "accept"),
                        invitedId,
                        null
                )
        );

        assertStatus(
                204,
                delete("/me/friends/" + invitedId, 1L)
        );

        assertEquals(
                0,
                countRows("SELECT count(*) FROM friendships")
        );

        assertEquals(
                1,
                countRows("SELECT count(*) FROM referrals")
        );

        var referrals = get("/me/referrals", 1L);

        assertStatus(200, referrals);

        assertEquals(
                1,
                json(referrals).get("total").asInt()
        );
    }

    @Test
    @DisplayName("Incoming and outgoing requests are isolated")
    void requestIsolation() throws Exception {

        sendRequest(1, 2);
        sendRequest(3, 2);

        assertEquals(
                2,
                json(get("/friend-requests/incoming", 2L)).size()
        );

        assertEquals(
                0,
                json(get("/friend-requests/incoming", 4L)).size()
        );

        assertEquals(
                1,
                json(get("/friend-requests/outgoing", 1L)).size()
        );

        assertEquals(
                0,
                json(get("/friend-requests/outgoing", 2L)).size()
        );
    }

    @Test
    @DisplayName("Sender can cancel pending request")
    void cancelRequest() throws Exception {

        long requestId = sendRequest(1, 2);

        assertStatus(
                403,
                post(action(requestId, "cancel"), 2L, null)
        );

        var cancelled = post(
                action(requestId, "cancel"),
                1L,
                null
        );

        assertStatus(200, cancelled);

        assertEquals(
                "cancelled",
                json(cancelled).get("status").asText()
        );

        assertStatus(
                200,
                post(action(requestId, "cancel"), 1L, null)
        );

        assertStatus(
                409,
                post(action(requestId, "accept"), 2L, null)
        );

        assertEquals(
                0,
                json(get("/friend-requests/outgoing", 1L)).size()
        );

        assertNotEquals(
                requestId,
                sendRequest(1, 2)
        );
    }

    @Test
    @DisplayName("Friendship endpoints require identity")
    void unauthorizedFriendshipAccess() throws Exception {

        assertStatus(401, get("/me/friends", null));

        assertStatus(
                401,
                get("/friend-requests/incoming", null)
        );

        assertStatus(
                401,
                post(
                        "/friend-requests",
                        null,
                        Map.of("receiverId", 2)
                )
        );
    }

    @Test
    @DisplayName("Concurrent opposite requests: one succeeds")
    void concurrentOppositeRequests() throws Exception {

        try (var executor =
                     Executors.newVirtualThreadPerTaskExecutor()) {

            CyclicBarrier barrier = new CyclicBarrier(2);

            var first = executor.submit(() -> {

                barrier.await(5, TimeUnit.SECONDS);

                return post(
                        "/friend-requests",
                        1L,
                        Map.of("receiverId", 2)
                );
            });

            var second = executor.submit(() -> {

                barrier.await(5, TimeUnit.SECONDS);

                return post(
                        "/friend-requests",
                        2L,
                        Map.of("receiverId", 1)
                );
            });

            var firstResponse = first.get(15, TimeUnit.SECONDS);

            var secondResponse = second.get(15, TimeUnit.SECONDS);

            List<Integer> statuses = List.of(
                    firstResponse.statusCode(),
                    secondResponse.statusCode()
            ).stream().sorted().toList();

            assertEquals(List.of(200, 409), statuses);

            assertEquals(
                    1,
                    countRows("""
                            SELECT count(*)
                            FROM friend_requests
                            WHERE status = 'pending'
                            """)
            );
        }
    }

    @Test
    @DisplayName("Concurrent identical requests return same ID")
    void concurrentIdenticalRequests() throws Exception {

        try (var executor =
                     Executors.newVirtualThreadPerTaskExecutor()) {

            CyclicBarrier barrier = new CyclicBarrier(2);

            var first = executor.submit(() -> {

                barrier.await(5, TimeUnit.SECONDS);

                return post(
                        "/friend-requests",
                        1L,
                        Map.of("receiverId", 2)
                );
            });

            var second = executor.submit(() -> {

                barrier.await(5, TimeUnit.SECONDS);

                return post(
                        "/friend-requests",
                        1L,
                        Map.of("receiverId", 2)
                );
            });

            var firstResponse = first.get(15, TimeUnit.SECONDS);

            var secondResponse = second.get(15, TimeUnit.SECONDS);

            assertStatus(200, firstResponse);
            assertStatus(200, secondResponse);

            assertEquals(
                    json(firstResponse).get("id").asLong(),
                    json(secondResponse).get("id").asLong()
            );

            assertEquals(
                    1,
                    countRows("SELECT count(*) FROM friend_requests")
            );
        }
    }

    @Test
    @DisplayName("Concurrent accept and reject are mutually exclusive")
    void concurrentAcceptAndReject() throws Exception {

        long requestId = sendRequest(1, 2);

        try (var executor =
                     Executors.newVirtualThreadPerTaskExecutor()) {

            CyclicBarrier barrier = new CyclicBarrier(2);

            var accept = executor.submit(() -> {

                barrier.await(5, TimeUnit.SECONDS);

                return post(
                        action(requestId, "accept"),
                        2L,
                        null
                );
            });

            var reject = executor.submit(() -> {

                barrier.await(5, TimeUnit.SECONDS);

                return post(
                        action(requestId, "reject"),
                        2L,
                        null
                );
            });

            var acceptResponse = accept.get(15, TimeUnit.SECONDS);

            var rejectResponse = reject.get(15, TimeUnit.SECONDS);

            var statuses = List.of(
                    acceptResponse.statusCode(),
                    rejectResponse.statusCode()
            ).stream().sorted().toList();

            assertEquals(List.of(200, 409), statuses);

            long expectedFriendships =
                    acceptResponse.statusCode() == 200 ? 1 : 0;

            assertEquals(
                    expectedFriendships,
                    countRows("SELECT count(*) FROM friendships")
            );

            assertEquals(
                    0,
                    countRows("""
                            SELECT count(*)
                            FROM friend_requests
                            WHERE status = 'pending'
                            """)
            );
        }
    }
}
