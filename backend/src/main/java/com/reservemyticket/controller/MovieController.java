package com.reservemyticket.controller;

import com.reservemyticket.service.MovieService;
import com.reservemyticket.util.HttpSupport;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class MovieController {
    private final MovieService service;

    public MovieController(MovieService service) {
        this.service = service;
    }

    @GetMapping("/movies")
    public Object movies() throws Exception {
        return service.getMovies();
    }

    @GetMapping("/movies/{id}")
    public Object movie(@PathVariable String id) throws Exception {
        return service.getMovie(HttpSupport.parseId(id));
    }

    @GetMapping("/movies/{id}/shows")
    public Object shows(@PathVariable String id) throws Exception {
        return service.getShows(HttpSupport.parseId(id));
    }

    @GetMapping("/shows/{id}/seats")
    public Object seats(@PathVariable String id) throws Exception {
        return service.getSeats(HttpSupport.parseId(id));
    }
}
