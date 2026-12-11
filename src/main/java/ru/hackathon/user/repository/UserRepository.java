
package ru.hackathon.user.repository;

import ru.hackathon.user.model.User;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

public final class UserRepository {

    public Optional<User> findById(
            Connection connection,
            long id
    ) throws SQLException {

        String sql = """
                SELECT id, login, referral_code
                FROM users
                WHERE id = ?
                """;

        try (var statement = connection.prepareStatement(sql)) {

            statement.setLong(1, id);

            try (var resultSet = statement.executeQuery()) {

                return resultSet.next()
                        ? Optional.of(mapUser(resultSet))
                        : Optional.empty();
            }
        }
    }

    public Optional<User> findByLogin(
            Connection connection,
            String login
    ) throws SQLException {

        String sql = """
                SELECT id, login, referral_code
                FROM users
                WHERE login = ?
                """;

        try (var statement = connection.prepareStatement(sql)) {

            statement.setString(1, login);

            try (var resultSet = statement.executeQuery()) {

                return resultSet.next()
                        ? Optional.of(mapUser(resultSet))
                        : Optional.empty();
            }
        }
    }

    public Optional<User> findByReferralCode(
            Connection connection,
            String referralCode
    ) throws SQLException {

        String sql = """
                SELECT id, login, referral_code
                FROM users
                WHERE referral_code = ?
                """;

        try (var statement = connection.prepareStatement(sql)) {

            statement.setString(1, referralCode);

            try (var resultSet = statement.executeQuery()) {

                return resultSet.next()
                        ? Optional.of(mapUser(resultSet))
                        : Optional.empty();
            }
        }
    }

    public boolean existsById(
            Connection connection,
            long id
    ) throws SQLException {

        String sql = """
                SELECT 1
                FROM users
                WHERE id = ?
                """;

        try (var statement = connection.prepareStatement(sql)) {

            statement.setLong(1, id);

            try (var resultSet = statement.executeQuery()) {

                return resultSet.next();
            }
        }
    }

    public Optional<User> insert(
            Connection connection,
            String login,
            String referralCode
    ) throws SQLException {

        String sql = """
                INSERT INTO users (login, referral_code)
                VALUES (?, ?)
                ON CONFLICT DO NOTHING
                RETURNING id, login, referral_code
                """;

        try (var statement = connection.prepareStatement(sql)) {

            statement.setString(1, login);
            statement.setString(2, referralCode);

            try (var resultSet = statement.executeQuery()) {

                return resultSet.next()
                        ? Optional.of(mapUser(resultSet))
                        : Optional.empty();
            }
        }
    }

    public void lockPair(
            Connection connection,
            long firstUserId,
            long secondUserId
    ) throws SQLException {

        String sql = """
                SELECT id
                FROM users
                WHERE id IN (?, ?)
                ORDER BY id
                FOR UPDATE
                """;

        try (var statement = connection.prepareStatement(sql)) {

            statement.setLong(1, firstUserId);
            statement.setLong(2, secondUserId);

            try (var resultSet = statement.executeQuery()) {

                while (resultSet.next()) {
                    // Acquire row locks.
                }
            }
        }
    }

    private User mapUser(ResultSet resultSet)
            throws SQLException {

        return new User(
                resultSet.getLong("id"),
                resultSet.getString("login"),
                resultSet.getString("referral_code")
        );
    }
}
