
package ru.hackathon.friendship.repository;

import ru.hackathon.friendship.model.FriendRequest;
import ru.hackathon.friendship.model.FriendRequestStatus;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class FriendRequestRepository {

    public FriendRequest insert(Connection connection, long senderId, long receiverId) throws SQLException {

        String sql = """
                INSERT INTO friend_requests (
                    sender_id,
                    receiver_id,
                    status
                )
                VALUES (?, ?, 'pending')
                RETURNING *
                """;

        try (var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, senderId);
            statement.setLong(2, receiverId);
            try (var resultSet = statement.executeQuery()) {

                if (!resultSet.next()) {
                    throw new SQLException(
                            "Failed to create friend request"
                    );
                }

                return mapRequest(resultSet);
            }
        }
    }

    public Optional<FriendRequest> findById(Connection connection, long requestId) throws SQLException {

        String sql = """
                SELECT *
                FROM friend_requests
                WHERE id = ?
                """;

        try (var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, requestId);
            try (var resultSet = statement.executeQuery()) {
                return resultSet.next()
                        ? Optional.of(mapRequest(resultSet))
                        : Optional.empty();
            }
        }
    }

    public Optional<FriendRequest> findPendingBetween(Connection connection, long firstUserId, long secondUserId)
            throws SQLException {

        String sql = """
                SELECT *
                FROM friend_requests
                WHERE LEAST(sender_id, receiver_id) = ?
                  AND GREATEST(sender_id, receiver_id) = ?
                  AND status = 'pending'
                """;

        try (var statement = connection.prepareStatement(sql)) {

            statement.setLong(1, Math.min(firstUserId, secondUserId));

            statement.setLong(2, Math.max(firstUserId, secondUserId));

            try (var resultSet = statement.executeQuery()) {
                return resultSet.next()
                        ? Optional.of(mapRequest(resultSet))
                        : Optional.empty();
            }
        }
    }

    public FriendRequest updateStatus(Connection connection, long requestId, FriendRequestStatus status)
            throws SQLException {

        String sql = """
                UPDATE friend_requests
                SET status = ?,
                    updated_at = clock_timestamp()
                WHERE id = ?
                  AND status = 'pending'
                RETURNING *
                """;

        try (var statement = connection.prepareStatement(sql)) {

            statement.setString(1, status.toDbValue());
            statement.setLong(2, requestId);

            try (var resultSet = statement.executeQuery()) {

                if (!resultSet.next()) {
                    throw new SQLException(
                            "Failed to update friend request status"
                    );
                }

                return mapRequest(resultSet);
            }
        }
    }

    public List<FriendRequest> findIncoming(
            Connection connection,
            long userId
    ) throws SQLException {

        String sql = """
                SELECT *
                FROM friend_requests
                WHERE receiver_id = ?
                  AND status = 'pending'
                ORDER BY id
                """;

        return findRequests(connection, sql, userId);
    }

    public List<FriendRequest> findOutgoing(
            Connection connection,
            long userId
    ) throws SQLException {

        String sql = """
                SELECT *
                FROM friend_requests
                WHERE sender_id = ?
                  AND status = 'pending'
                ORDER BY id
                """;

        return findRequests(connection, sql, userId);
    }

    private List<FriendRequest> findRequests(
            Connection connection,
            String sql,
            long userId
    ) throws SQLException {

        List<FriendRequest> requests = new ArrayList<>();

        try (var statement = connection.prepareStatement(sql)) {

            statement.setLong(1, userId);

            try (var resultSet = statement.executeQuery()) {

                while (resultSet.next()) {
                    requests.add(mapRequest(resultSet));
                }
            }
        }

        return requests;
    }

    private FriendRequest mapRequest(
            ResultSet resultSet
    ) throws SQLException {

        return new FriendRequest(
                resultSet.getLong("id"),
                resultSet.getLong("sender_id"),
                resultSet.getLong("receiver_id"),
                FriendRequestStatus.fromDbValue(
                        resultSet.getString("status")
                ),
                resultSet.getObject(
                        "created_at",
                        OffsetDateTime.class
                ),
                resultSet.getObject(
                        "updated_at",
                        OffsetDateTime.class
                )
        );
    }
}
