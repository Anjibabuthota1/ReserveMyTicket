package com.reservemyticket.repository;

import com.reservemyticket.config.DatabaseConfig;

import java.sql.*;
import org.springframework.stereotype.Repository;

@Repository
public final class UserRepository {
    public record User(long id, String username, String email, String password) {}

    public long register(String username, String email, String phone, String password) throws SQLException {
        try (Connection connection = DatabaseConfig.connect();
             PreparedStatement statement = connection.prepareStatement(
                 "INSERT INTO users(username, email, phone, password) VALUES (?, ?, ?, ?)",
                 Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, username);
            statement.setString(2, email);
            statement.setString(3, phone);
            statement.setString(4, password);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    public User findByEmail(String email) throws SQLException {
        try (Connection connection = DatabaseConfig.connect();
             PreparedStatement statement = connection.prepareStatement(
                 "SELECT id, username, email, password FROM users WHERE email = ?")) {
            statement.setString(1, email);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) return null;
                return new User(
                    result.getLong("id"),
                    result.getString("username"),
                    result.getString("email"),
                    result.getString("password"));
            }
        }
    }
}
