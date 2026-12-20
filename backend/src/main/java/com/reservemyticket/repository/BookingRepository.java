package com.reservemyticket.repository;

import com.reservemyticket.config.DatabaseConfig;
import com.reservemyticket.util.ApiException;

import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Repository;

@Repository
public final class BookingRepository {
    record SeatRecord(long id, String number) {}

    public Map<String, Object> create(long userId, long showId, String paymentMethod,
                                List<String> seatNumbers) throws SQLException {
        try (Connection connection = DatabaseConfig.connect()) {
            connection.setAutoCommit(false);
            try {
                long movieId;
                try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT movie_id FROM show_times WHERE id = ? FOR UPDATE")) {
                    statement.setLong(1, showId);
                    try (ResultSet result = statement.executeQuery()) {
                        if (!result.next()) throw new ApiException(404, "Show not found");
                        movieId = result.getLong("movie_id");
                    }
                }

                BigDecimal total = BigDecimal.ZERO;
                List<SeatRecord> selected = new ArrayList<>();
                for (String seatNumber : seatNumbers) {
                    try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT id, category, booked FROM show_seats " +
                            "WHERE show_time_id = ? AND seat_number = ? FOR UPDATE")) {
                        statement.setLong(1, showId);
                        statement.setString(2, seatNumber);
                        try (ResultSet result = statement.executeQuery()) {
                            if (!result.next()) {
                                throw new ApiException(400, "Seat " + seatNumber + " does not exist");
                            }
                            if (result.getBoolean("booked")) {
                                throw new ApiException(409,
                                    "Seat " + seatNumber + " is already booked");
                            }
                            selected.add(new SeatRecord(
                                result.getLong("id"), seatNumber));
                            total = total.add(seatPrice(
                                connection, movieId, result.getString("category")));
                        }
                    }
                }

                long bookingId;
                try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO bookings(user_id, show_time_id, total_amount, status) " +
                        "VALUES (?, ?, ?, 'CONFIRMED')",
                    Statement.RETURN_GENERATED_KEYS)) {
                    statement.setLong(1, userId);
                    statement.setLong(2, showId);
                    statement.setBigDecimal(3, total);
                    statement.executeUpdate();
                    try (ResultSet keys = statement.getGeneratedKeys()) {
                        keys.next();
                        bookingId = keys.getLong(1);
                    }
                }

                try (PreparedStatement update = connection.prepareStatement(
                         "UPDATE show_seats SET booked = TRUE WHERE id = ?");
                     PreparedStatement insert = connection.prepareStatement(
                         "INSERT INTO booking_seats(booking_id, show_seat_id) VALUES (?, ?)")) {
                    for (SeatRecord seat : selected) {
                        update.setLong(1, seat.id());
                        update.addBatch();
                        insert.setLong(1, bookingId);
                        insert.setLong(2, seat.id());
                        insert.addBatch();
                    }
                    update.executeBatch();
                    insert.executeBatch();
                }

                new PaymentRepository().create(connection, bookingId, paymentMethod, total);

                connection.commit();
                return Map.of(
                    "bookingId", bookingId,
                    "status", "CONFIRMED",
                    "totalAmount", total,
                    "seatNumbers", seatNumbers);
            } catch (Exception exception) {
                connection.rollback();
                if (exception instanceof ApiException apiException) throw apiException;
                if (exception instanceof SQLException sqlException) throw sqlException;
                throw new SQLException("Booking failed", exception);
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    private BigDecimal seatPrice(Connection connection, long movieId,
                                 String category) throws SQLException {
        String column = switch (category) {
            case "BALCONY" -> "balcony_price";
            case "PREMIUM" -> "premium_price";
            case "NORMAL" -> "normal_price";
            default -> throw new ApiException(400, "Seat category is invalid");
        };
        try (PreparedStatement statement = connection.prepareStatement(
            "SELECT " + column + " FROM movies WHERE id = ?")) {
            statement.setLong(1, movieId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) throw new ApiException(404, "Movie not found");
                return result.getBigDecimal(1);
            }
        }
    }

    public List<Map<String, Object>> findByUser(long userId) throws SQLException {
        List<Map<String, Object>> bookings = new ArrayList<>();
        try (Connection connection = DatabaseConfig.connect();
             PreparedStatement statement = connection.prepareStatement(
                 "SELECT b.id, b.total_amount, b.status, b.created_at, " +
                     "s.id AS show_id, s.start_time, m.id AS movie_id, m.title, m.genre, m.poster, " +
                     "m.duration_hours, m.balcony_price, m.premium_price, m.normal_price, " +
                     "t.id AS theatre_id, t.name AS theatre_name, t.location " +
                     "FROM bookings b JOIN show_times s ON s.id = b.show_time_id " +
                     "JOIN movies m ON m.id = s.movie_id JOIN theatres t ON t.id = s.theatre_id " +
                     "WHERE b.user_id = ? ORDER BY b.created_at DESC")) {
            statement.setLong(1, userId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    Map<String, Object> movie = new LinkedHashMap<>();
                    movie.put("id", result.getLong("movie_id"));
                    movie.put("title", result.getString("title"));
                    movie.put("genre", result.getString("genre"));
                    movie.put("poster", result.getString("poster"));
                    movie.put("durationHours", result.getDouble("duration_hours"));
                    movie.put("balconyPrice", result.getBigDecimal("balcony_price"));
                    movie.put("premiumPrice", result.getBigDecimal("premium_price"));
                    movie.put("normalPrice", result.getBigDecimal("normal_price"));

                    Map<String, Object> theatre = new LinkedHashMap<>();
                    theatre.put("id", result.getLong("theatre_id"));
                    theatre.put("name", result.getString("theatre_name"));
                    theatre.put("location", result.getString("location"));

                    Map<String, Object> show = new LinkedHashMap<>();
                    show.put("id", result.getLong("show_id"));
                    show.put("movie", movie);
                    show.put("theatre", theatre);
                    show.put("startTime",
                        result.getTimestamp("start_time").toLocalDateTime().toString());

                    Map<String, Object> booking = new LinkedHashMap<>();
                    booking.put("id", result.getLong("id"));
                    booking.put("totalAmount", result.getBigDecimal("total_amount"));
                    booking.put("status", result.getString("status"));
                    booking.put("createdAt",
                        result.getTimestamp("created_at").toLocalDateTime().toString());
                    booking.put("showTime", show);
                    bookings.add(booking);
                }
            }
        }
        return bookings;
    }
}
