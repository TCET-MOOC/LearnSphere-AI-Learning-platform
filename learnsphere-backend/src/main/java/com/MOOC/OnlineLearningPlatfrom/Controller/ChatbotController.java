package com.MOOC.OnlineLearningPlatfrom.Controller;

import com.MOOC.OnlineLearningPlatfrom.Security.CustomUserDetails;
import com.MOOC.OnlineLearningPlatfrom.Service.AiChatService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** W8-03: signed-in study assistant; rules live in {@link AiChatService}. */
@RestController
@RequestMapping("/api/chatbot")
public class ChatbotController {

    private final AiChatService aiChatService;

    public ChatbotController(AiChatService aiChatService) {
        this.aiChatService = aiChatService;
    }

    @PostMapping("/ask")
    public ResponseEntity<AiChatService.ChatResponse> ask(@RequestBody AiChatService.ChatRequest request,
                                                          @AuthenticationPrincipal CustomUserDetails principal) {
        return ResponseEntity.ok(aiChatService.ask(request, principal));
    }
}
