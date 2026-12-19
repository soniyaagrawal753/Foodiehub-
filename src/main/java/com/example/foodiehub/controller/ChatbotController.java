package com.example.foodiehub.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.foodiehub.service.ChatbotService;

@RestController
@RequestMapping("/api/chatbot")
public class ChatbotController {

    @Autowired
    private ChatbotService chatbotService;

    @PostMapping("/message")
    public ChatbotResponse message(@RequestBody ChatbotRequest request) {
        return new ChatbotResponse(
                chatbotService.reply(request.message(), request.history()),
                chatbotService.resolveNavigation(request.message()));
    }

    public record ChatbotRequest(String message, List<ChatMessage> history) {
    }

    public record ChatMessage(String role, String content) {
    }

    public record ChatbotResponse(String reply, String action) {
    }
}
