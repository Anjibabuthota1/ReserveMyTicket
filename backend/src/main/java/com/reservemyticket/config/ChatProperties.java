package com.reservemyticket.config;

import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

@Component
public class ChatProperties {
    private final Map<String, String> env = loadEnv();

    public String apiUrl() {
        return get("CHAT_API_URL",
            "https://api.openai.com/v1/chat/completions");
    }

    public String apiKey() {
        return get("CHAT_API_KEY", "");
    }

    public String model() {
        return get("CHAT_MODEL", "gpt-4o-mini");
    }

    public String baseUrl() {
        String url = apiUrl().trim();
        if (url.endsWith("/chat/completions")) {
            return url.substring(0, url.length() - "/chat/completions".length());
        }
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private String get(String key, String defaultValue) {
        String systemValue = System.getenv(key);
        if (systemValue != null && !systemValue.isBlank()) {
            return systemValue.trim();
        }
        String fileValue = env.get(key);
        if (fileValue != null && !fileValue.isBlank()) {
            return fileValue.trim();
        }
        return defaultValue;
    }

    private static Map<String, String> loadEnv() {
        Map<String, String> values = new HashMap<>();
        for (Path path : new Path[]{
            Path.of(".env"),
            Path.of("backend/.env"),
            Path.of("../.env")
        }) {
            if (!Files.isRegularFile(path)) continue;
            try {
                for (String line : Files.readAllLines(path)) {
                    String trimmed = line.trim();
                    if (trimmed.isEmpty()
                        || trimmed.startsWith("#")
                        || !trimmed.contains("=")) continue;
                    int separator = trimmed.indexOf('=');
                    String key = trimmed.substring(0, separator).trim();
                    String value = trimmed.substring(separator + 1).trim();
                    if (value.length() >= 2
                        && ((value.startsWith("\"") && value.endsWith("\""))
                            || (value.startsWith("'") && value.endsWith("'")))) {
                        value = value.substring(1, value.length() - 1);
                    }
                    values.put(key, value);
                }
                break;
            } catch (Exception exception) {
                throw new IllegalStateException(
                    "Unable to read chat environment file: " + path, exception);
            }
        }
        return values;
    }
}
