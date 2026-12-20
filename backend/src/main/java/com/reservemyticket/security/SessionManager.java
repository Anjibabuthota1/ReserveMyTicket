package com.reservemyticket.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;
import com.reservemyticket.util.ApiException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import com.reservemyticket.util.ApiException;

@Component
public final class SessionManager {
    private final String tokenSecret = System.getenv().getOrDefault(
        "JWT_SECRET", "development-only-token-signing-key-change-this-before-deploying");
    private final long tokenTtlSeconds = loadTokenTtlSeconds();

    public SessionManager() {}

    public String createToken(long userId) throws Exception {
        long expiry = System.currentTimeMillis() / 1000 + tokenTtlSeconds;
        String payload = Base64.getUrlEncoder().withoutPadding()
            .encodeToString((userId + ":" + expiry).getBytes(StandardCharsets.UTF_8));
        return payload + "." + sign(payload);
    }

    public long tokenTtlSeconds() {
        return tokenTtlSeconds;
    }

    public long authenticate(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            throw new ApiException(401, "Authentication required");
        }
        return verifyToken(header.substring(7));
    }

    private long verifyToken(String token) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length != 2 || !MessageDigest.isEqual(
                sign(parts[0]).getBytes(StandardCharsets.UTF_8),
                parts[1].getBytes(StandardCharsets.UTF_8))) {
                throw new ApiException(401, "Invalid or expired session");
            }
            String[] payload = new String(
                Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8).split(":");
            long userId = Long.parseLong(payload[0]);
            long expiry = Long.parseLong(payload[1]);
            if (expiry < System.currentTimeMillis() / 1000) {
                throw new ApiException(401, "Invalid or expired session");
            }
            return userId;
        } catch (ApiException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new ApiException(401, "Invalid or expired session");
        }
    }

    private String sign(String payload) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(
            tokenSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return Base64.getUrlEncoder().withoutPadding().encodeToString(
            mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
    }

    private static long loadTokenTtlSeconds() {
        String configured = System.getenv("SESSION_TTL_MINUTES");
        long minutes = 30;
        if (configured != null && !configured.isBlank()) {
            try {
                minutes = Long.parseLong(configured.trim());
            } catch (NumberFormatException ignored) {
                minutes = 30;
            }
        }
        if (minutes < 1) minutes = 30;
        return minutes * 60;
    }
}
