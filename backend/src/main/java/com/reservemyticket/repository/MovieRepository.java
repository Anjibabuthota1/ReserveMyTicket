package com.reservemyticket.repository;

import com.reservemyticket.config.DatabaseConfig;
import com.reservemyticket.util.ApiException;

import java.sql.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Repository;

@Repository
public final class MovieRepository {
    public List<Map<String, Object>> findAll() throws SQLException {
        List<Map<String, Object>> movies = new ArrayList<>();
        try (Connection connection = DatabaseConfig.connect();
             PreparedStatement statement = connection.prepareStatement(
                 "SELECT id, title, genre, poster, duration_hours, balcony_price, premium_price, normal_price " +
                     "FROM movies ORDER BY id");
             ResultSet result = statement.executeQuery()) {
            while (result.next()) movies.add(movieMap(result));
        }
        return movies;
    }

    public Map<String, Object> findById(long id) throws SQLException {
        try (Connection connection = DatabaseConfig.connect();
             PreparedStatement statement = connection.prepareStatement(
                 "SELECT id, title, genre, poster, duration_hours, balcony_price, premium_price, normal_price " +
                     "FROM movies WHERE id = ?")) {
            statement.setLong(1, id);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) return null;
                return movieMap(result);
            }
        }
    }

    public List<Map<String, Object>> findShows(long movieId) throws SQLException {
        List<Map<String, Object>> shows = new ArrayList<>();
        Map<String, Object> movie = findById(movieId);
        if (movie == null) throw new ApiException(404, "Movie not found");

        try (Connection connection = DatabaseConfig.connect();
             PreparedStatement statement = connection.prepareStatement(
                 "SELECT s.id, s.start_time, t.id AS theatre_id, t.name AS theatre_name, t.location " +
                     "FROM show_times s JOIN theatres t ON t.id = s.theatre_id " +
                     "WHERE s.movie_id = ? ORDER BY s.start_time")) {
            statement.setLong(1, movieId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    Map<String, Object> theatre = new LinkedHashMap<>();
                    theatre.put("id", result.getLong("theatre_id"));
                    theatre.put("name", result.getString("theatre_name"));
                    theatre.put("location", result.getString("location"));

                    Map<String, Object> show = new LinkedHashMap<>();
                    show.put("id", result.getLong("id"));
                    show.put("startTime", result.getTimestamp("start_time").toLocalDateTime().toString());
                    show.put("theatre", theatre);
                    show.put("movie", movie);
                    shows.add(show);
                }
            }
        }
        return shows;
    }

    public List<Map<String, Object>> findSeats(long showId) throws SQLException {
        List<Map<String, Object>> seats = new ArrayList<>();
        try (Connection connection = DatabaseConfig.connect();
             PreparedStatement statement = connection.prepareStatement(
                 "SELECT id, seat_number, category, booked FROM show_seats " +
                     "WHERE show_time_id = ? ORDER BY category, id")) {
            statement.setLong(1, showId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    Map<String, Object> seat = new LinkedHashMap<>();
                    seat.put("id", result.getLong("id"));
                    seat.put("seatNumber", result.getString("seat_number"));
                    seat.put("category", result.getString("category"));
                    seat.put("booked", result.getBoolean("booked"));
                    seats.add(seat);
                }
            }
        }

        if (seats.isEmpty() && !showExists(showId)) {
            throw new ApiException(404, "Show not found");
        }
        return seats;
    }

    private boolean showExists(long showId) throws SQLException {
        try (Connection connection = DatabaseConfig.connect();
             PreparedStatement statement = connection.prepareStatement(
                 "SELECT id FROM show_times WHERE id = ?")) {
            statement.setLong(1, showId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    private Map<String, Object> movieMap(ResultSet result) throws SQLException {
        Map<String, Object> movie = new LinkedHashMap<>();
        movie.put("id", result.getLong("id"));
        movie.put("title", result.getString("title"));
        movie.put("genre", result.getString("genre"));
        movie.put("poster", result.getString("poster"));
        movie.put("durationHours", result.getDouble("duration_hours"));
        movie.put("balconyPrice", result.getBigDecimal("balcony_price"));
        movie.put("premiumPrice", result.getBigDecimal("premium_price"));
        movie.put("normalPrice", result.getBigDecimal("normal_price"));
        return movie;
    }
}
