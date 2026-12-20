package com.reservemyticket.model;

import java.time.LocalDateTime;

public record Show(long id, long movieId, long theatreId, LocalDateTime startTime) {}
