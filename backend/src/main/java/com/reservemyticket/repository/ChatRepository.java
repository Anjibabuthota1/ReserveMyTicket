package com.reservemyticket.repository;

import com.reservemyticket.config.DatabaseConfig;
import org.springframework.stereotype.Repository;

import java.sql.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
public final class ChatRepository {
    public long getOrCreateConversation(long userId) throws SQLException {
        try (Connection connection = DatabaseConfig.connect();
             PreparedStatement find = connection.prepareStatement(
                 "SELECT id FROM chat_conversations WHERE user_id = ? " +
                     "ORDER BY updated_at DESC LIMIT 1")) {
            find.setLong(1, userId);
            try (ResultSet result = find.executeQuery()) {
                if (result.next()) return result.getLong("id");
            }
        }

        try (Connection connection = DatabaseConfig.connect();
             PreparedStatement create = connection.prepareStatement(
                 "INSERT INTO chat_conversations(user_id) VALUES (?)",
                 Statement.RETURN_GENERATED_KEYS)) {
            create.setLong(1, userId);
            create.executeUpdate();
            try (ResultSet keys = create.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    public void addMessage(long conversationId, String sender, String message) throws SQLException {
        try (Connection connection = DatabaseConfig.connect();
             PreparedStatement statement = connection.prepareStatement(
                 "INSERT INTO chat_messages(conversation_id, sender, message) VALUES (?, ?, ?)")) {
            statement.setLong(1, conversationId);
            statement.setString(2, sender);
            statement.setString(3, message);
            statement.executeUpdate();
        }
    }

    public List<Map<String, Object>> history(long userId) throws SQLException {
        List<Map<String, Object>> messages = new ArrayList<>();
        try (Connection connection = DatabaseConfig.connect();
             PreparedStatement statement = connection.prepareStatement(
                 "SELECT m.sender, m.message, m.created_at FROM chat_messages m " +
                     "JOIN chat_conversations c ON c.id = m.conversation_id " +
                     "WHERE c.user_id = ? ORDER BY m.created_at ASC, m.id ASC")) {
            statement.setLong(1, userId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    Map<String, Object> message = new LinkedHashMap<>();
                    message.put("sender", result.getString("sender"));
                    message.put("message", result.getString("message"));
                    message.put("createdAt",
                        result.getTimestamp("created_at").toLocalDateTime().toString());
                    messages.add(message);
                }
            }
        }
        return messages;
    }

    public void clear(long userId) throws SQLException {
        try (Connection connection = DatabaseConfig.connect();
             PreparedStatement statement = connection.prepareStatement(
                 "DELETE c FROM chat_conversations c WHERE c.user_id = ?")) {
            statement.setLong(1, userId);
            statement.executeUpdate();
        }
    }

    public List<Map<String, Object>> movies() throws SQLException {
        return queryRows(
            "SELECT id, title, genre, duration_hours FROM movies ORDER BY title");
    }

    public List<Map<String, Object>> moviesByGenre(String genre) throws SQLException {
        return queryRows(
            "SELECT id, title, genre, duration_hours FROM movies " +
                "WHERE LOWER(genre) LIKE ? ORDER BY title",
            "%" + genre.toLowerCase() + "%");
    }

    public List<Map<String, Object>> theatres() throws SQLException {
        return queryRows(
            "SELECT name, location FROM theatres ORDER BY name");
    }

    public List<Map<String, Object>> findMovie(String title) throws SQLException {
        return queryRows(
            "SELECT id, title, genre, duration_hours, balcony_price, premium_price, normal_price " +
                "FROM movies WHERE LOWER(title) LIKE ? ORDER BY title LIMIT 5",
            "%" + title.toLowerCase() + "%");
    }

    public List<Map<String, Object>> showsForMovie(long movieId) throws SQLException {
        return queryRows(
            "SELECT s.id, s.start_time, t.name AS theatre_name, t.location " +
                "FROM show_times s JOIN theatres t ON t.id = s.theatre_id " +
                "WHERE s.movie_id = ? AND s.start_time >= NOW() " +
                "ORDER BY s.start_time",
            String.valueOf(movieId));
    }

    public List<Map<String, Object>> seatSummary(long showId) throws SQLException {
        return queryRows(
            "SELECT category, COUNT(*) AS total_seats, " +
                "SUM(CASE WHEN booked = FALSE THEN 1 ELSE 0 END) AS available_seats " +
                "FROM show_seats WHERE show_time_id = ? GROUP BY category",
            String.valueOf(showId));
    }

    public List<Map<String, Object>> latestBookings(long userId) throws SQLException {
        return queryRows(
            "SELECT b.id, b.status, b.total_amount, b.created_at, m.title, " +
                "t.name AS theatre_name, s.start_time " +
                "FROM bookings b JOIN show_times s ON s.id = b.show_time_id " +
                "JOIN movies m ON m.id = s.movie_id " +
                "JOIN theatres t ON t.id = s.theatre_id " +
                "WHERE b.user_id = ? ORDER BY b.created_at DESC LIMIT 5",
            String.valueOf(userId));
    }

    private List<Map<String, Object>> queryRows(String sql, Object... parameters)
        throws SQLException {
        List<Map<String, Object>> rows = new ArrayList<>();
        try (Connection connection = DatabaseConfig.connect();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int index = 0; index < parameters.length; index++) {
                statement.setObject(index + 1, parameters[index]);
            }
            try (ResultSet result = statement.executeQuery()) {
                ResultSetMetaData metadata = result.getMetaData();
                while (result.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (int index = 1; index <= metadata.getColumnCount(); index++) {
                        row.put(metadata.getColumnLabel(index), result.getObject(index));
                    }
                    rows.add(row);
                }
            }
        }
        return rows;
    }
}
