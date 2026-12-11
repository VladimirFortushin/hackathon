
package ru.hackathon.friendship.repository;

import ru.hackathon.user.dto.UserResponse;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public final class FriendshipRepository {

    public boolean exists(Connection connection, long firstUserId, long secondUserId) throws SQLException {

        String sql = """
                SELECT 1
                FROM friendships
                WHERE user_id_1 = ?
                  AND user_id_2 = ?
                """;

        try (var statement = connection.prepareStatement(sql)) {

            statement.setLong(1, Math.min(firstUserId, secondUserId));

            statement.setLong(2, Math.max(firstUserId, secondUserId));
            try (var resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    public void insert(Connection connection, long firstUserId, long secondUserId) throws SQLException {

        String sql = """
                INSERT INTO friendships (
                    user_id_1,
                    user_id_2
                )
                VALUES (?, ?)
                ON CONFLICT DO NOTHING
                """;

        try (var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, Math.min(firstUserId, secondUserId));

            statement.setLong(2, Math.max(firstUserId, secondUserId));

            statement.executeUpdate();
        }
    }

    public void delete(Connection connection, long firstUserId, long secondUserId) throws SQLException {

        String sql = """
                DELETE FROM friendships
                WHERE user_id_1 = ?
                  AND user_id_2 = ?
                """;

        try (var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, Math.min(firstUserId, secondUserId));

            statement.setLong(2, Math.max(firstUserId, secondUserId));

            statement.executeUpdate();
        }
    }

    public List<UserResponse> findFriends(Connection connection, long userId) throws SQLException {

        String sql = """
                SELECT u.id, u.login
                FROM friendships f
                JOIN users u ON u.id = f.user_id_2
                WHERE f.user_id_1 = ?

                UNION ALL

                SELECT u.id, u.login
                FROM friendships f
                JOIN users u ON u.id = f.user_id_1
                WHERE f.user_id_2 = ?

                ORDER BY id
                """;

        List<UserResponse> friends = new ArrayList<>();

        try (var statement = connection.prepareStatement(sql)) {

            statement.setLong(1, userId);
            statement.setLong(2, userId);

            try (var resultSet = statement.executeQuery()) {

                while (resultSet.next()) {
                    friends.add(new UserResponse(
                            resultSet.getLong("id"),
                            resultSet.getString("login")
                    ));
                }
            }
        }

        return friends;
    }
}
