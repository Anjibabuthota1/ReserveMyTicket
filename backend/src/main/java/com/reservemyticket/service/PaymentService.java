package com.reservemyticket.service;

import com.reservemyticket.repository.PaymentRepository;

import java.math.BigDecimal;
import java.sql.SQLException;
import org.springframework.stereotype.Service;

@Service
public final class PaymentService {
    private final PaymentRepository repository;

    public PaymentService(PaymentRepository repository) {
        this.repository = repository;
    }

    public void create(long bookingId, String method, BigDecimal amount) throws SQLException {
        repository.create(bookingId, method, amount);
    }
}
