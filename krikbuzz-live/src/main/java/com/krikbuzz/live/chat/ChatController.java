package com.krikbuzz.live.chat;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/matches")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping("/{id}/chat")
    public ResponseEntity<ChatDto> postChat(
            @PathVariable String id,
            @RequestBody(required = false) ChatRequest request,
            Authentication authentication
    ) {
        Long userId = (Long) authentication.getPrincipal();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(chatService.postMessage(userId, id, request));
    }

    @GetMapping("/{id}/chat")
    public List<ChatDto> getRecentChat(@PathVariable String id) {
        return chatService.recentMessages(id);
    }
}
