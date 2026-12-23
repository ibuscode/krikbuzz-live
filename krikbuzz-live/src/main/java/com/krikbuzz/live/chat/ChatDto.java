package com.krikbuzz.live.chat;

import java.time.Instant;

public record ChatDto(
        String type,
        Long id,
        String matchId,
        Long userId,
        String name,
        String text,
        Instant createdAt
) {
    public static ChatDto of(ChatMessage msg, String name) {
        return new ChatDto("chat", msg.getId(), msg.getMatchId(), msg.getUserId(), name, msg.getText(), msg.getCreatedAt());
    }
}
