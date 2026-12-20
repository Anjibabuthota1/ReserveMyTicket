package com.reservemyticket.service;

import com.reservemyticket.repository.BookingRepository;
import com.reservemyticket.security.SessionManager;
import com.reservemyticket.util.ApiException;
import com.reservemyticket.util.HttpSupport;

import java.sql.SQLException;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;

@Service
public final class BookingService {
    private final BookingRepository repository;
    private final SessionManager sessionManager;

    public BookingService(BookingRepository repository, SessionManager sessionManager) {
        this.repository = repository;
        this.sessionManager = sessionManager;
    }

    public Map<String, Object> create(Map<String, Object> body, long userId)
        throws SQLException {
        long showId = HttpSupport.parseId(String.valueOf(body.get("showTimeId")));
        String paymentMethod = HttpSupport.text(body, "paymentMethod");
        Object rawSeats = body.get("seatNumbers");
        if (!(rawSeats instanceof List<?> list) || list.isEmpty() || list.size() > 4) {
            throw new ApiException(400, "Choose between 1 and 4 seats");
        }

        List<String> seatNumbers = list.stream().map(String::valueOf).toList();
        if (new HashSet<>(seatNumbers).size() != seatNumbers.size()) {
            throw new ApiException(400,
                "The same seat cannot be selected more than once");
        }
        if (!Set.of("GPAY", "PHONEPE", "PAYTM", "CREDIT_CARD", "DEBIT_CARD")
            .contains(paymentMethod)) {
            throw new ApiException(400, "Select a valid payment method");
        }

        return repository.create(userId, showId, paymentMethod, seatNumbers);
    }

    public List<Map<String, Object>> getBookings(long userId) throws SQLException {
        return repository.findByUser(userId);
    }

    public long authenticate(HttpServletRequest request) {
        return sessionManager.authenticate(request);
    }
}
