package com.reservemyticket.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record Booking(
    long id,
    long userId,
    long showTimeId,
    BigDecimal totalAmount,
    String status,
    LocalDateTime createdAt) {}
