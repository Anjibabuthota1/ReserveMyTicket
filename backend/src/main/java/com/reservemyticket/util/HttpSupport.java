package com.reservemyticket.util;

import java.util.Map;

public final class HttpSupport {
    private HttpSupport() {}

    public static String text(Map<String, Object> body, String key) {
        Object value = body.get(key);
        if (!(value instanceof String text) || text.isBlank()) {
            throw new ApiException(400, key + " is required");
        }
        return text.trim();
    }

    public static long parseId(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw new ApiException(400, "Invalid ID");
        }
    }

}
