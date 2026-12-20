package com.reservemyticket.service;

import com.reservemyticket.repository.UserRepository;
import com.reservemyticket.security.PasswordHasher;
import com.reservemyticket.security.SessionManager;
import com.reservemyticket.util.ApiException;
import com.reservemyticket.util.HttpSupport;

import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

@Service
public final class AuthService {
    private static final Pattern EMAIL =
        Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$");
    private static final Pattern PHONE = Pattern.compile("^\\d{10}$");

    private final UserRepository repository;
    private final PasswordHasher passwordHasher;
    private final SessionManager sessionManager;

    public AuthService(UserRepository repository, PasswordHasher passwordHasher,
                SessionManager sessionManager) {
        this.repository = repository;
        this.passwordHasher = passwordHasher;
        this.sessionManager = sessionManager;
    }

    public Map<String, Object> register(Map<String, Object> body) throws Exception {
        String username = HttpSupport.text(body, "username");
        String email = HttpSupport.text(body, "email").toLowerCase(Locale.ROOT);
        String phone = HttpSupport.text(body, "phone");
        String password = HttpSupport.text(body, "password");

        if (username.isBlank()) throw new ApiException(400, "Username is required");
        if (!EMAIL.matcher(email).matches()) {
            throw new ApiException(400, "Enter a valid email address");
        }
        if (!PHONE.matcher(phone).matches()) {
            throw new ApiException(400, "Phone number must contain 10 digits");
        }
        if (password.length() < 8) {
            throw new ApiException(400, "Password must be at least 8 characters");
        }

        long id = repository.register(
            username, email, phone, passwordHasher.hash(password));
        return authResponse(id, username, email);
    }

    public Map<String, Object> login(Map<String, Object> body) throws Exception {
        String email = HttpSupport.text(body, "email").toLowerCase(Locale.ROOT);
        String password = HttpSupport.text(body, "password");
        UserRepository.User user = repository.findByEmail(email);
        if (user == null || !passwordHasher.verify(password, user.password())) {
            throw new ApiException(401, "Invalid email or password");
        }
        return authResponse(user.id(), user.username(), user.email());
    }

    private Map<String, Object> authResponse(
        long id, String username, String email) throws Exception {
        return Map.of(
            "token", sessionManager.createToken(id),
            "userId", id,
            "username", username,
            "email", email,
            "expiresAt", System.currentTimeMillis()
                + sessionManager.tokenTtlSeconds() * 1000);
    }
}
