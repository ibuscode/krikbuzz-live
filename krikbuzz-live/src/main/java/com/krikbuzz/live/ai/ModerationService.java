package com.krikbuzz.live.ai;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class ModerationService {

    private static final Logger log = LoggerFactory.getLogger(ModerationService.class);

    private static final String SYSTEM_PROMPT = """
            You moderate a cricket fan chat. Block abuse, hate, slurs, threats, sexual content, and doxxing.
            Passionate trash talk about teams and players is allowed.
            Reply ONLY with JSON: {"allowed": true|false, "reason": "short reason"}
            """;

    private static final List<Pattern> BLOCKLIST_PATTERNS = List.of(
            Pattern.compile("\\b(idiot|moron|bastard|bitch|fuck|fucking|shithead|asshole|dickhead|slut|whore|cunt|retard|nigger|faggot)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(kill\\s+yourself|kys|i\\s+will\\s+kill\\s+you|die\\s+bitch|rape)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\b(madarchod|behenchod|bhosdike|chutiya|harami|randi|gandu)\\b", Pattern.CASE_INSENSITIVE)
    );

    private final LlmClient llmClient;
    private final ObjectMapper objectMapper;
    private final Duration timeout;

    public ModerationService(
            LlmClient llmClient,
            ObjectMapper objectMapper,
            @Value("${app.llm.timeout-ms:4000}") long timeoutMs
    ) {
        this.llmClient = llmClient;
        this.objectMapper = objectMapper;
        this.timeout = Duration.ofMillis(Math.min(timeoutMs, 3000));
    }

    /**
     * Checks local blocklist first (instant, certain), then LLM if configured.
     * Failure mode: fail open on LLM errors, NEVER on the local blocklist.
     */
    public ModerationResult check(String text) {
        String normalized = text.toLowerCase(Locale.ROOT);
        for (Pattern pattern : BLOCKLIST_PATTERNS) {
            if (pattern.matcher(normalized).find()) {
                return ModerationResult.block("Message contains abusive or prohibited language");
            }
        }

        if (!llmClient.isConfigured()) {
            return ModerationResult.allow();
        }

        try {
            String raw = llmClient.complete(SYSTEM_PROMPT, text, timeout, 0.0);
            String json = extractJsonObject(raw);
            JsonNode node = objectMapper.readTree(json);
            if (node.has("allowed") && !node.get("allowed").asBoolean(true)) {
                String reason = node.path("reason").asString("Message violates community guidelines");
                return ModerationResult.block(reason);
            }
            return ModerationResult.allow();
        } catch (Exception ex) {
            log.warn("Moderation LLM unavailable (failing open): {}", ex.getMessage());
            return ModerationResult.allow();
        }
    }

    private String extractJsonObject(String raw) {
        int start = raw.indexOf('{');
        int end = raw.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return raw.substring(start, end + 1);
        }
        return raw;
    }
}
