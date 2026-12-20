package com.reservemyticket.service;

import com.reservemyticket.repository.MovieRepository;
import com.reservemyticket.util.ApiException;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public final class MovieService {
    private final MovieRepository repository;

    public MovieService(MovieRepository repository) {
        this.repository = repository;
    }

    public List<Map<String, Object>> getMovies() throws SQLException {
        return repository.findAll();
    }

    public Map<String, Object> getMovie(long id) throws SQLException {
        Map<String, Object> movie = repository.findById(id);
        if (movie == null) throw new ApiException(404, "Movie not found");
        return movie;
    }

    public List<Map<String, Object>> getShows(long movieId) throws SQLException {
        return repository.findShows(movieId);
    }

    public List<Map<String, Object>> getSeats(long showId) throws SQLException {
        return repository.findSeats(showId);
    }
}
