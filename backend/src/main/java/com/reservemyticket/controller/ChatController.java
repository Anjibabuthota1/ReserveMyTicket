package com.reservemyticket.controller;

import com.reservemyticket.service.BookingService;
import com.reservemyticket.service.ChatService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/chat")
public class ChatController {
    private final ChatService chatService;
    private final BookingService bookingService;

    public ChatController(ChatService chatService, BookingService bookingService) {
        this.chatService = chatService;
        this.bookingService = bookingService;
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> chat(
        HttpServletRequest request,
        @RequestBody Map<String, Object> body) throws Exception {
        long userId = bookingService.authenticate(request);
        Object rawMessage = body.get("message");
        String message = rawMessage instanceof String text ? text : "";
        return ResponseEntity.ok(chatService.chat(userId, message));
    }

    @GetMapping("/history")
    public ResponseEntity<Object> history(HttpServletRequest request) throws Exception {
        long userId = bookingService.authenticate(request);
        return ResponseEntity.ok(chatService.history(userId));
    }

    @DeleteMapping("/history")
    public ResponseEntity<Map<String, String>> clear(HttpServletRequest request)
        throws Exception {
        long userId = bookingService.authenticate(request);
        chatService.clear(userId);
        return ResponseEntity.ok(Map.of("message", "Chat history cleared"));
    }
}
