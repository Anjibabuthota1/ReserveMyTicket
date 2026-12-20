package com.reservemyticket.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record Payment(
    long id,
    long bookingId,
    String method,
    BigDecimal amount,
    String status,
    LocalDateTime createdAt) {}
