package com.reservemyticket.controller;

import com.reservemyticket.service.PaymentService;

public final class PaymentController {
    private final PaymentService service;

    public PaymentController(PaymentService service) {
        this.service = service;
    }

    public PaymentService service() {
        return service;
    }
}
