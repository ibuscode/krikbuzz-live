package com.krikbuzz.live.chat;

import com.krikbuzz.live.ai.ModerationResult;
import com.krikbuzz.live.ai.ModerationService;
import com.krikbuzz.live.common.ApiException;
import com.krikbuzz.live.match.MatchRepository;
import com.krikbuzz.live.realtime.BallBroadcaster;
import com.krikbuzz.live.user.User;
import com.krikbuzz.live.user.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
public class ChatService {

    private final MatchRepository matchRepository;
    private final UserRepository userRepository;
    private final ChatRepository chatRepository;
    private final RateLimiter rateLimiter;
    private final ModerationService moderationService;
    private final BallBroadcaster broadcaster;

    public ChatService(
            MatchRepository matchRepository,
            UserRepository userRepository,
            ChatRepository chatRepository,
            RateLimiter rateLimiter,
            ModerationService moderationService,
            BallBroadcaster broadcaster
    ) {
        this.matchRepository = matchRepository;
        this.userRepository = userRepository;
        this.chatRepository = chatRepository;
        this.rateLimiter = rateLimiter;
        this.moderationService = moderationService;
        this.broadcaster = broadcaster;
    }

    /**
     * Order of checks per spec:
     * 1. Authenticated user (enforced by SecurityConfig -> 401)
     * 2. Rate limit (5 msgs / 10s per user -> 429 + Retry-After)
     * 3. Validate text (not blank, <= 500 chars -> 400)
     * 4. Moderation (blocklist + LLM -> 422)
     * 5. Save and broadcast {"type":"chat", ...}
     */
    public ChatDto postMessage(Long userId, String matchId, ChatRequest request) {
        RateLimiter.Decision decision = rateLimiter.tryAcquire(userId);
        if (!decision.allowed()) {
            throw new ApiException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Rate limit exceeded: max 5 messages per 10 seconds",
                    decision.retryAfterSeconds()
            );
        }

        if (request == null || request.text() == null || request.text().trim().isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Chat message text must not be blank");
        }
        String text = request.text().trim();
        if (text.length() > 500) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Chat message must be at most 500 characters");
        }

        if (!matchRepository.existsById(matchId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Match not found: " + matchId);
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "User not found"));

        ModerationResult mod = moderationService.check(text);
        if (!mod.allowed()) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_CONTENT,
                    mod.reason() != null ? mod.reason() : "Message rejected by moderation"
            );
        }

        ChatMessage saved = saveMessage(matchId, userId, text);
        ChatDto dto = ChatDto.of(saved, user.getName());
        broadcaster.broadcastEvent(matchId, dto);
        return dto;
    }

    @Transactional
    public ChatMessage saveMessage(String matchId, Long userId, String text) {
        return chatRepository.save(new ChatMessage(matchId, userId, text));
    }

    @Transactional(readOnly = true)
    public List<ChatDto> recentMessages(String matchId) {
        if (!matchRepository.existsById(matchId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Match not found: " + matchId);
        }
        List<Object[]> rows = chatRepository.findRecentByMatchId(matchId, PageRequest.of(0, 50));
        List<ChatDto> result = new ArrayList<>(rows.size());
        for (Object[] row : rows) {
            result.add(new ChatDto(
                    "chat",
                    ((Number) row[0]).longValue(),
                    (String) row[1],
                    ((Number) row[2]).longValue(),
                    (String) row[3],
                    (String) row[4],
                    (Instant) row[5]
            ));
        }
        Collections.reverse(result);
        return result;
    }
}
