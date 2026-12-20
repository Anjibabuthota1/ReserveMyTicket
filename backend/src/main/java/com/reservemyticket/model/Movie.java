package com.reservemyticket.model;

import java.math.BigDecimal;

public record Movie(
    long id,
    String title,
    String genre,
    String poster,
    double durationHours,
    BigDecimal balconyPrice,
    BigDecimal premiumPrice,
    BigDecimal normalPrice) {}
