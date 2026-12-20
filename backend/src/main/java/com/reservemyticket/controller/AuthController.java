package com.reservemyticket.controller;

import com.reservemyticket.service.AuthService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService service;

    public AuthController(AuthService service) {
        this.service = service;
    }

    @PostMapping("/register")
    public Object register(@RequestBody Map<String, Object> body) throws Exception {
        return service.register(body);
    }

    @PostMapping("/login")
    public Object login(@RequestBody Map<String, Object> body) throws Exception {
        return service.login(body);
    }
}
