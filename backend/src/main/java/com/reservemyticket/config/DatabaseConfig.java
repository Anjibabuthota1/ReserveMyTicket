package com.reservemyticket.config;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class DatabaseConfig {
    private static final Map<String, String> ENV = loadEnv();
    private static final String DB_NAME = getEnv("DB_NAME", "reserve_my_ticket");
    private static final String URL = getEnv(
        "DB_URL",
        "jdbc:mysql://localhost:3306/" + DB_NAME + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC");
    private static final String USER = getEnv("DB_USERNAME", "root");
    private static final String PASSWORD = getEnv("DB_PASSWORD", "admin");

    private static Map<String, String> loadEnv() {
        Map<String, String> values = new HashMap<>();
        Path[] candidates = {
            Path.of(".env"),
            Path.of("backend/.env"),
            Path.of("../.env")
        };

        for (Path path : candidates) {
            if (!Files.isRegularFile(path)) continue;
            try {
                for (String line : Files.readAllLines(path)) {
                    String trimmed = line.trim();
                    if (trimmed.isEmpty() || trimmed.startsWith("#") || !trimmed.contains("=")) continue;
                    int separator = trimmed.indexOf('=');
                    String key = trimmed.substring(0, separator).trim();
                    String value = trimmed.substring(separator + 1).trim();
                    if ((value.startsWith("\"") && value.endsWith("\""))
                        || (value.startsWith("'") && value.endsWith("'"))) {
                        value = value.substring(1, value.length() - 1);
                    }
                    values.put(key, value);
                }
                break;
            } catch (Exception exception) {
                throw new IllegalStateException("Unable to read environment file: " + path, exception);
            }
        }
        return values;
    }

    private static String getEnv(String key, String defaultValue) {
        String systemValue = System.getenv(key);
        if (systemValue != null && !systemValue.isBlank()) return systemValue;
        String fileValue = ENV.get(key);
        if (fileValue != null && !fileValue.isBlank()) return fileValue;
        return defaultValue;
    }

    private DatabaseConfig() {}

    public static Connection connect() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }

    public static void initialize() throws SQLException {
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            for (String ddl : TABLES) statement.execute(ddl);
        }
        seed();
    }

    private static final List<String> TABLES = List.of(
        """
        CREATE TABLE IF NOT EXISTS users (
          id BIGINT PRIMARY KEY AUTO_INCREMENT,
          username VARCHAR(100) NOT NULL,
          email VARCHAR(150) NOT NULL UNIQUE,
          phone VARCHAR(10) NOT NULL UNIQUE,
          password VARCHAR(255) NOT NULL,
          role VARCHAR(20) NOT NULL DEFAULT 'USER'
        ) ENGINE=InnoDB
        """,
        """
        CREATE TABLE IF NOT EXISTS movies (
          id BIGINT PRIMARY KEY AUTO_INCREMENT,
          title VARCHAR(150) NOT NULL,
          genre VARCHAR(100),
          poster VARCHAR(500),
          duration_hours DOUBLE,
          balcony_price DECIMAL(10,2),
          premium_price DECIMAL(10,2),
          normal_price DECIMAL(10,2)
        ) ENGINE=InnoDB
        """,
        """
        CREATE TABLE IF NOT EXISTS theatres (
          id BIGINT PRIMARY KEY AUTO_INCREMENT,
          name VARCHAR(150) NOT NULL,
          location VARCHAR(150)
        ) ENGINE=InnoDB
        """,
        """
        CREATE TABLE IF NOT EXISTS show_times (
          id BIGINT PRIMARY KEY AUTO_INCREMENT,
          movie_id BIGINT NOT NULL,
          theatre_id BIGINT NOT NULL,
          start_time DATETIME NOT NULL,
          FOREIGN KEY (movie_id) REFERENCES movies(id),
          FOREIGN KEY (theatre_id) REFERENCES theatres(id)
        ) ENGINE=InnoDB
        """,
        """
        CREATE TABLE IF NOT EXISTS show_seats (
          id BIGINT PRIMARY KEY AUTO_INCREMENT,
          show_time_id BIGINT NOT NULL,
          seat_number VARCHAR(10) NOT NULL,
          category VARCHAR(20) NOT NULL,
          booked BOOLEAN NOT NULL DEFAULT FALSE,
          UNIQUE (show_time_id, seat_number),
          FOREIGN KEY (show_time_id) REFERENCES show_times(id)
        ) ENGINE=InnoDB
        """,
        """
        CREATE TABLE IF NOT EXISTS bookings (
          id BIGINT PRIMARY KEY AUTO_INCREMENT,
          user_id BIGINT NOT NULL,
          show_time_id BIGINT NOT NULL,
          total_amount DECIMAL(10,2) NOT NULL,
          status VARCHAR(20) NOT NULL,
          created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
          FOREIGN KEY (user_id) REFERENCES users(id),
          FOREIGN KEY (show_time_id) REFERENCES show_times(id)
        ) ENGINE=InnoDB
        """,
        """
        CREATE TABLE IF NOT EXISTS booking_seats (
          id BIGINT PRIMARY KEY AUTO_INCREMENT,
          booking_id BIGINT NOT NULL,
          show_seat_id BIGINT NOT NULL,
          UNIQUE (show_seat_id),
          FOREIGN KEY (booking_id) REFERENCES bookings(id),
          FOREIGN KEY (show_seat_id) REFERENCES show_seats(id)
        ) ENGINE=InnoDB
        """,
        """
        CREATE TABLE IF NOT EXISTS payments (
          id BIGINT PRIMARY KEY AUTO_INCREMENT,
          booking_id BIGINT NOT NULL UNIQUE,
          method VARCHAR(30) NOT NULL,
          amount DECIMAL(10,2) NOT NULL,
          status VARCHAR(20) NOT NULL,
          created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
          FOREIGN KEY (booking_id) REFERENCES bookings(id)
        ) ENGINE=InnoDB
        """,
        """
        CREATE TABLE IF NOT EXISTS chat_conversations (
          id BIGINT PRIMARY KEY AUTO_INCREMENT,
          user_id BIGINT NOT NULL,
          created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
          updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
          FOREIGN KEY (user_id) REFERENCES users(id)
        ) ENGINE=InnoDB
        """,
        """
        CREATE TABLE IF NOT EXISTS chat_messages (
          id BIGINT PRIMARY KEY AUTO_INCREMENT,
          conversation_id BIGINT NOT NULL,
          sender VARCHAR(20) NOT NULL,
          message TEXT NOT NULL,
          created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
          FOREIGN KEY (conversation_id) REFERENCES chat_conversations(id) ON DELETE CASCADE
        ) ENGINE=InnoDB
        """
    );

    private static void seed() throws SQLException {
        try (Connection connection = connect()) {
            connection.setAutoCommit(false);
            try {
                long pvrId = insertTheatre(connection, "PVR", "Hyderabad");
                long ambId = insertTheatre(connection, "AMB", "Hyderabad");
                long inoxId = insertTheatre(connection, "INOX", "Hyderabad");
                long cinepolisId = insertTheatre(connection, "Cinepolis", "Hyderabad");

                seedMovieIfMissing(connection, "Mirai", "Fantasy",
                    "https://images.unsplash.com/photo-1489599849927-2ee91cede3ba",
                    2.50, 300, 200, 100, pvrId);
                seedMovieIfMissing(connection, "Beauty", "Romance",
                    "https://images.unsplash.com/photo-1485846234645-a62644f84728",
                    2.45, 350, 250, 150, ambId);
                seedMovieIfMissing(connection, "Spider-Man", "Action",
                    "https://images.unsplash.com/photo-1509347528160-9a9e33742cdb",
                    2.35, 300, 175, 125, pvrId);
                seedMovieIfMissing(connection, "Avengers", "Sci-Fi",
                    "https://images.unsplash.com/photo-1533928298208-27ff66555d8d",
                    2.30, 250, 200, 100, ambId);
                seedMovieIfMissing(connection, "Kantara", "Action Drama",
                    "https://images.unsplash.com/photo-1440404653325-ab127d49abc1",
                    2.40, 320, 220, 140, inoxId);
                seedMovieIfMissing(connection, "Pushpa 2", "Action",
                    "https://images.unsplash.com/photo-1489599849927-2ee91cede3ba",
                    3.00, 380, 260, 160, cinepolisId);
                seedMovieIfMissing(connection, "Kalki 2898 AD", "Sci-Fi",
                    "https://images.unsplash.com/photo-1446776811953-b23d57bd21aa",
                    3.10, 400, 280, 180, pvrId);
                seedMovieIfMissing(connection, "Interstellar", "Sci-Fi",
                    "https://images.unsplash.com/photo-1446776877081-d282a0f896e2",
                    2.55, 360, 240, 150, ambId);
                seedMovieIfMissing(connection, "Jawan", "Thriller",
                    "https://images.unsplash.com/photo-1489599849927-2ee91cede3ba",
                    2.50, 330, 230, 130, inoxId);
                seedMovieIfMissing(connection, "3 Idiots", "Comedy Drama",
                    "https://images.unsplash.com/photo-1485846234645-a62644f84728",
                    2.45, 300, 210, 120, cinepolisId);
                connection.commit();
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    private static long insertTheatre(Connection connection, String name, String location) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
            "SELECT id FROM theatres WHERE name = ? AND location = ? LIMIT 1")) {
            statement.setString(1, name);
            statement.setString(2, location);
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) return result.getLong(1);
            }
        }

        try (PreparedStatement statement = connection.prepareStatement(
            "INSERT INTO theatres(name, location) VALUES (?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, name);
            statement.setString(2, location);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    private static void seedMovieIfMissing(Connection connection, String title, String genre, String poster,
                                           double duration, double balcony, double premium, double normal,
                                           long theatreId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
            "SELECT id FROM movies WHERE title = ? LIMIT 1")) {
            statement.setString(1, title);
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    ensureUpcomingShows(connection, result.getLong("id"), theatreId);
                    return;
                }
            }
        }

        seedMovie(connection, title, genre, poster, duration, balcony, premium, normal, theatreId);
    }

    private static void ensureUpcomingShows(Connection connection, long movieId, long theatreId)
        throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
            "SELECT COUNT(*) FROM show_times " +
                "WHERE movie_id = ? AND theatre_id = ? AND start_time >= NOW()")) {
            statement.setLong(1, movieId);
            statement.setLong(2, theatreId);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                if (result.getLong(1) >= 3) return;
            }
        }

        for (int day = 0; day < 3; day++) {
            LocalDateTime start = LocalDateTime.now().plusDays(day)
                .withHour(10 + day * 3).withMinute(30).withSecond(0).withNano(0);

            try (PreparedStatement statement = connection.prepareStatement(
                "SELECT id FROM show_times " +
                    "WHERE movie_id = ? AND theatre_id = ? AND start_time = ? LIMIT 1")) {
                statement.setLong(1, movieId);
                statement.setLong(2, theatreId);
                statement.setTimestamp(3, Timestamp.valueOf(start));
                try (ResultSet result = statement.executeQuery()) {
                    if (result.next()) continue;
                }
            }

            long showId;
            try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO show_times(movie_id, theatre_id, start_time) VALUES (?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
                statement.setLong(1, movieId);
                statement.setLong(2, theatreId);
                statement.setTimestamp(3, Timestamp.valueOf(start));
                statement.executeUpdate();
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    keys.next();
                    showId = keys.getLong(1);
                }
            }
            insertSeats(connection, showId, "BALCONY", "B", 10);
            insertSeats(connection, showId, "PREMIUM", "P", 18);
            insertSeats(connection, showId, "NORMAL", "N", 32);
        }
    }

    private static void seedMovie(Connection connection, String title, String genre, String poster,
                                  double duration, double balcony, double premium, double normal,
                                  long theatreId) throws SQLException {
        long movieId;
        try (PreparedStatement statement = connection.prepareStatement(
            "INSERT INTO movies(title, genre, poster, duration_hours, balcony_price, premium_price, normal_price) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, title);
            statement.setString(2, genre);
            statement.setString(3, poster);
            statement.setDouble(4, duration);
            statement.setBigDecimal(5, BigDecimal.valueOf(balcony));
            statement.setBigDecimal(6, BigDecimal.valueOf(premium));
            statement.setBigDecimal(7, BigDecimal.valueOf(normal));
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                keys.next();
                movieId = keys.getLong(1);
            }
        }

        for (int day = 0; day < 3; day++) {
            LocalDateTime start = LocalDateTime.now().plusDays(day)
                .withHour(10 + day * 3).withMinute(30).withSecond(0).withNano(0);
            long showId;
            try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO show_times(movie_id, theatre_id, start_time) VALUES (?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
                statement.setLong(1, movieId);
                statement.setLong(2, theatreId);
                statement.setTimestamp(3, Timestamp.valueOf(start));
                statement.executeUpdate();
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    keys.next();
                    showId = keys.getLong(1);
                }
            }
            insertSeats(connection, showId, "BALCONY", "B", 10);
            insertSeats(connection, showId, "PREMIUM", "P", 18);
            insertSeats(connection, showId, "NORMAL", "N", 32);
        }
    }

    private static void insertSeats(Connection connection, long showId, String category,
                                    String prefix, int count) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
            "INSERT INTO show_seats(show_time_id, seat_number, category, booked) VALUES (?, ?, ?, FALSE)")) {
            for (int number = 1; number <= count; number++) {
                statement.setLong(1, showId);
                statement.setString(2, prefix + number);
                statement.setString(3, category);
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }
}
