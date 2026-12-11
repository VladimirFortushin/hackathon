
package ru.hackathon.referral.repository;

import ru.hackathon.user.dto.UserResponse;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public final class ReferralRepository {

    public void insert(
            Connection connection,
            long inviterId,
            long invitedId
    ) throws SQLException {

        String sql = """
                INSERT INTO referrals (
                    inviter_id,
                    invited_id
                )
                VALUES (?, ?)
                """;

        try (var statement = connection.prepareStatement(sql)) {

            statement.setLong(1, inviterId);
            statement.setLong(2, invitedId);

            statement.executeUpdate();
        }
    }

    public List<UserResponse> findInvitedUsers(
            Connection connection,
            long inviterId
    ) throws SQLException {

        String sql = """
                SELECT u.id, u.login
                FROM referrals r
                JOIN users u ON u.id = r.invited_id
                WHERE r.inviter_id = ?
                ORDER BY r.id
                """;

        List<UserResponse> users = new ArrayList<>();

        try (var statement = connection.prepareStatement(sql)) {

            statement.setLong(1, inviterId);

            try (var resultSet = statement.executeQuery()) {

                while (resultSet.next()) {

                    users.add(new UserResponse(
                            resultSet.getLong("id"),
                            resultSet.getString("login")
                    ));
                }
            }
        }

        return users;
    }
}
