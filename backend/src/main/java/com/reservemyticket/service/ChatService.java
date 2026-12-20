package com.reservemyticket.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.reservemyticket.repository.ChatRepository;
import com.reservemyticket.util.ApiException;
import org.springframework.stereotype.Service;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public final class ChatService {
    private final ChatRepository repository;
    private final LlmChatClient llmChatClient;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ChatService(ChatRepository repository, LlmChatClient llmChatClient) {
        this.repository = repository;
        this.llmChatClient = llmChatClient;
    }

    public Map<String, Object> chat(long userId, String message) throws Exception {
        if (message == null || message.isBlank()) {
            throw new ApiException(400, "Message is required");
        }
        if (message.length() > 500) {
            throw new ApiException(400, "Message must be 500 characters or fewer");
        }

        long conversationId = repository.getOrCreateConversation(userId);
        repository.addMessage(conversationId, "USER", message.trim());

        String content = llmChatClient.chat(userId, message.trim());
        Map<String, Object> result = parseFinalResponse(content);
        String answer = String.valueOf(result.get("answer"));
        repository.addMessage(conversationId, "ASSISTANT", answer);
        return result;
    }

    public List<Map<String, Object>> history(long userId) throws SQLException {
        return repository.history(userId);
    }

    public void clear(long userId) throws SQLException {
        repository.clear(userId);
    }

    private Map<String, Object> parseFinalResponse(String content) {
        try {
            JsonNode json = objectMapper.readTree(content);
            String answer = json.path("answer").asText("").trim();
            if (answer.isBlank()) {
                answer = content.trim();
            }

            List<String> suggestions = new ArrayList<>();
            JsonNode suggestionNodes = json.path("suggestions");
            if (suggestionNodes.isArray()) {
                for (JsonNode suggestion : suggestionNodes) {
                    if (suggestion.isTextual()) {
                        suggestions.add(suggestion.asText());
                    }
                    if (suggestions.size() == 4) break;
                }
            }
            if (suggestions.isEmpty()) {
                suggestions = defaultSuggestions();
            }

            String type = json.path("type").asText("ASSISTANT")
                .replaceAll("[^A-Za-z0-9_-]", "")
                .toUpperCase();

            Map<String, Object> response = new LinkedHashMap<>();
            response.put("answer", answer);
            response.put("suggestions", suggestions);
            response.put("type", type.isBlank() ? "ASSISTANT" : type);
            return response;
        } catch (Exception exception) {
            Map<String, Object> response = new LinkedHashMap<>();
            response.put("answer", content == null || content.isBlank()
                ? "I could not generate a response. Please try again."
                : content);
            response.put("suggestions", defaultSuggestions());
            response.put("type", "ASSISTANT");
            return response;
        }
    }

    private List<String> defaultSuggestions() {
        return List.of(
            "List movies",
            "List theatres",
            "Show my bookings");
    }
}
