package com.reservemyticket.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.reservemyticket.config.ChatProperties;
import com.reservemyticket.repository.ChatRepository;
import com.reservemyticket.util.ApiException;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.model.chat.request.ResponseFormat;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.tool.ToolArgumentsErrorHandler;
import dev.langchain4j.service.tool.ToolExecutionErrorHandler;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class LlmChatClient {
    private final ChatProperties properties;
    private final ChatRepository repository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public LlmChatClient(ChatProperties properties, ChatRepository repository) {
        this.properties = properties;
        this.repository = repository;
    }

    public String chat(long userId, String message) throws Exception {
        String apiKey = properties.apiKey();
        if (apiKey.isBlank()) {
            throw new ApiException(
                503,
                "Chat is not configured. Set CHAT_API_KEY on the backend.");
        }

        try {
            OpenAiChatModel chatModel = OpenAiChatModel.builder()
                .baseUrl(properties.baseUrl())
                .apiKey(apiKey)
                .modelName(properties.model())
                .temperature(0.2)
                .responseFormat(ResponseFormat.JSON)
                .strictTools(false)
                .parallelToolCalls(false)
                .timeout(java.time.Duration.ofSeconds(30))
                .build();

            TicketBookingTools tools = new TicketBookingTools(repository, userId);
            BookingAssistant assistant = AiServices.builder(BookingAssistant.class)
                .chatModel(chatModel)
                .tools(tools)
                .maxToolCallingRoundTrips(4)
                .toolArgumentsErrorHandler(
                    ToolArgumentsErrorHandler.sendExceptionMessageToLlm())
                .toolExecutionErrorHandler(
                    ToolExecutionErrorHandler.failInvocationUnlessVisibleToLlm())
                .hallucinatedToolNameStrategy(request ->
                    ToolExecutionResultMessage.from(
                        request,
                        "The requested tool is not available. "
                            + "Do not call tool 'json' or invent tool names. "
                            + "Answer using the existing application tools, "
                            + "or provide the final JSON response."
                    ))
                .build();

            return assistant.chat(buildConversationPrompt(userId, message));
        } catch (ApiException exception) {
            throw exception;
        } catch (Exception exception) {
            System.err.println("LangChain4j chat provider error: "
                + exception.getMessage());
            throw new ApiException(
                502,
                "The AI chat provider is unavailable. Please try again.");
        }
    }

    private String buildConversationPrompt(long userId, String currentMessage)
        throws Exception {
        StringBuilder prompt = new StringBuilder();
        List<Map<String, Object>> history = repository.history(userId);
        int first = Math.max(0, history.size() - 12);
        for (int index = first; index < history.size(); index++) {
            Map<String, Object> entry = history.get(index);
            String sender = String.valueOf(entry.get("sender"));
            String message = String.valueOf(entry.get("message"));
            if (index == history.size() - 1
                && "USER".equalsIgnoreCase(sender)
                && message.equals(currentMessage)) {
                continue;
            }
            if ("USER".equalsIgnoreCase(sender)
                || "ASSISTANT".equalsIgnoreCase(sender)) {
                prompt.append(sender.equalsIgnoreCase("USER") ? "User: " : "Assistant: ")
                    .append(message)
                    .append('\n');
            }
        }
        prompt.append("User: ").append(currentMessage);
        return prompt.toString();
    }

    interface BookingAssistant {
        @SystemMessage("""
            You are the ReserveMyTicket booking assistant.
            Use tools for factual application data. Never invent movies, theatres,
            show times, seat counts, prices, or bookings.
            The user may only see their own booking history.
            Do not perform bookings or payments; guide users to the normal booking UI.
            Return a JSON object with exactly these fields:
            answer (string), suggestions (array of 1 to 4 short strings),
            type (one short uppercase label).
            Do not return Markdown code fences.
            """)
        String chat(@UserMessage String message);
    }
}
