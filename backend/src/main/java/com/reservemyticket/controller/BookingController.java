package com.reservemyticket.controller;

import com.reservemyticket.service.BookingService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {
    private final BookingService service;

    public BookingController(BookingService service) {
        this.service = service;
    }

    @PostMapping
    public Object create(HttpServletRequest request,
                         @RequestBody Map<String, Object> body) throws Exception {
        long userId = service.authenticate(request);
        return service.create(body, userId);
    }

    @GetMapping
    public Object list(HttpServletRequest request) throws Exception {
        long userId = service.authenticate(request);
        return service.getBookings(userId);
    }
}
