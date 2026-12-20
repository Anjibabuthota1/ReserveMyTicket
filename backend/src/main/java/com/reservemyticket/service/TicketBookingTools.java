package com.reservemyticket.service;

import com.reservemyticket.repository.ChatRepository;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;

import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class TicketBookingTools {
    private final ChatRepository repository;
    private final long userId;

    public TicketBookingTools(ChatRepository repository, long userId) {
        this.repository = repository;
        this.userId = userId;
    }

    @Tool("List all movies currently stored in the application")
    public Object listMovies() {
        try {
            return repository.movies();
        } catch (SQLException exception) {
            return Map.of("error", "Unable to load movies");
        }
    }

    @Tool("Find movies by title or partial title")
    public Object findMovies(
        @P("Movie title or partial title") String query) {
        try {
            return repository.findMovie(query);
        } catch (SQLException exception) {
            return Map.of("error", "Unable to find movies");
        }
    }

    @Tool("Find movies in a genre")
    public Object moviesByGenre(
        @P("Genre such as Action or Sci-Fi") String genre) {
        try {
            return repository.moviesByGenre(genre);
        } catch (SQLException exception) {
            return Map.of("error", "Unable to load movies");
        }
    }

    @Tool("List all theatres")
    public Object listTheatres() {
        try {
            return repository.theatres();
        } catch (SQLException exception) {
            return Map.of("error", "Unable to load theatres");
        }
    }

    @Tool("Get upcoming show times, dates, theatre names, and locations for a movie")
    public Object getMovieShows(
        @P("Movie title") String title,
        @P("Optional theatre name or location") String theatre,
        @P("Optional ISO date in YYYY-MM-DD format") String date) {
        try {
            List<Map<String, Object>> movies = repository.findMovie(title);
            if (movies.isEmpty()) return List.of();

            long movieId = ((Number) movies.get(0).get("id")).longValue();
            List<Map<String, Object>> shows = repository.showsForMovie(movieId);
            List<Map<String, Object>> result = new ArrayList<>();

            LocalDate requestedDate = null;
            if (date != null && !date.isBlank()) {
                try {
                    requestedDate = LocalDate.parse(date);
                } catch (Exception ignored) {
                    requestedDate = null;
                }
            }

            for (Map<String, Object> show : shows) {
                LocalDateTime startTime = parseStartTime(show.get("start_time"));
                if (startTime == null) continue;
                if (requestedDate != null
                    && !startTime.toLocalDate().equals(requestedDate)) continue;

                String theatreName =
                    String.valueOf(show.getOrDefault("theatre_name", ""));
                String location = String.valueOf(show.getOrDefault("location", ""));
                if (theatre != null && !theatre.isBlank()) {
                    String theatreValue = theatre.toLowerCase(java.util.Locale.ROOT);
                    if (!theatreName.toLowerCase(java.util.Locale.ROOT).contains(theatreValue)
                        && !location.toLowerCase(java.util.Locale.ROOT).contains(theatreValue)) {
                        continue;
                    }
                }

                Map<String, Object> row = new LinkedHashMap<>();
                row.put("showId", show.get("id"));
                row.put("title", movies.get(0).get("title"));
                row.put("date",
                    startTime.toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE));
                row.put("time",
                    startTime.format(DateTimeFormatter.ofPattern("hh:mm a")));
                row.put("startTime",
                    startTime.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
                row.put("theatreName", theatreName);
                row.put("location", location);
                result.add(row);
            }
            return result;
        } catch (SQLException exception) {
            return Map.of("error", "Unable to load show times");
        }
    }

    @Tool("Get balcony, premium, and normal ticket prices for a movie")
    public Object getTicketPrices(
        @P("Movie title") String title) {
        try {
            List<Map<String, Object>> movies = repository.findMovie(title);
            if (movies.isEmpty()) return Map.of("found", false);
            Map<String, Object> movie = movies.get(0);
            return Map.of(
                "found", true,
                "title", movie.get("title"),
                "balconyPrice", movie.get("balcony_price"),
                "premiumPrice", movie.get("premium_price"),
                "normalPrice", movie.get("normal_price"));
        } catch (SQLException exception) {
            return Map.of("error", "Unable to load ticket prices");
        }
    }

    @Tool("Get available and total seats for a show")
    public Object getSeatAvailability(
        @P("Optional movie title") String title,
        @P("Optional show time ID") Long showId) {
        try {
            long resolvedShowId = showId == null ? 0 : showId;
            if (resolvedShowId <= 0) {
                List<Map<String, Object>> movies = repository.findMovie(title);
                if (movies.isEmpty()) return Map.of("found", false);
                long movieId = ((Number) movies.get(0).get("id")).longValue();
                List<Map<String, Object>> shows = repository.showsForMovie(movieId);
                if (shows.isEmpty()) {
                    return Map.of("found", false,
                        "title", movies.get(0).get("title"));
                }
                resolvedShowId =
                    ((Number) shows.get(0).get("id")).longValue();
            }
            return Map.of(
                "found", true,
                "showId", resolvedShowId,
                "categories", repository.seatSummary(resolvedShowId));
        } catch (SQLException exception) {
            return Map.of("error", "Unable to load seat availability");
        }
    }

    @Tool("Get the authenticated user's recent bookings")
    public Object getUserBookings() {
        try {
            return repository.latestBookings(userId);
        } catch (SQLException exception) {
            return Map.of("error", "Unable to load bookings");
        }
    }

    private LocalDateTime parseStartTime(Object rawStartTime) {
        if (rawStartTime instanceof Timestamp timestamp) {
            String text = timestamp.toString().trim().replace(' ', 'T');
            try {
                return LocalDateTime.parse(text);
            } catch (Exception ignored) {
                return null;
            }
        }
        if (rawStartTime == null) return null;
        try {
            return LocalDateTime.parse(rawStartTime.toString());
        } catch (Exception exception) {
            return null;
        }
    }
}
