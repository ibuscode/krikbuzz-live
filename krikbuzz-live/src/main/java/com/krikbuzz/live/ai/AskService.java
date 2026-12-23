package com.krikbuzz.live.ai;

import com.krikbuzz.live.ball.ScoreDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Locale;
import java.util.Optional;

@Service
public class AskService {

    private static final Logger log = LoggerFactory.getLogger(AskService.class);

    public static final String REFUSAL = "I can only answer from this match's recorded data.";

    private static final String SYSTEM_PROMPT = """
            Answer ONLY from FACTS. Copy numbers exactly. Do not calculate or estimate.
            If FACTS cannot answer, reply exactly UNANSWERABLE.
            """;

    private final FactsBuilder factsBuilder;
    private final LlmClient llmClient;
    private final Duration timeout;

    public AskService(
            FactsBuilder factsBuilder,
            LlmClient llmClient,
            @Value("${app.llm.timeout-ms:4000}") long timeoutMs
    ) {
        this.factsBuilder = factsBuilder;
        this.llmClient = llmClient;
        this.timeout = Duration.ofMillis(timeoutMs);
    }

    public AskResponse ask(String matchId, String rawQuestion) {
        String question = rawQuestion.trim();
        String lower = question.toLowerCase(Locale.ROOT);

        if (isOutOfScope(lower)) {
            return new AskResponse(REFUSAL);
        }

        MatchFacts facts = factsBuilder.build(matchId);
        if (facts.totalBallsRecorded() == 0) {
            return new AskResponse("No balls have been bowled yet in this match.");
        }

        Optional<String> fastPath = answerDeterministically(lower, facts);
        if (fastPath.isPresent()) {
            return new AskResponse(fastPath.get());
        }

        if (!llmClient.isConfigured()) {
            return new AskResponse(REFUSAL);
        }

        String factsJson = factsBuilder.toJson(facts);
        String userPrompt = "FACTS: " + factsJson + "\nQUESTION: " + question;
        try {
            String answer = llmClient.complete(SYSTEM_PROMPT, userPrompt, timeout, 0.0);
            if (answer == null || answer.isBlank() || answer.toUpperCase(Locale.ROOT).contains("UNANSWERABLE")) {
                return new AskResponse(REFUSAL);
            }
            if (!FactVerifier.allNumbersGrounded(answer, factsJson, question)) {
                log.warn("Rejected ungrounded LLM answer containing unverifiable number for match={}", matchId);
                return new AskResponse(REFUSAL);
            }
            return new AskResponse(answer.trim());
        } catch (Exception ex) {
            log.warn("Ask LLM failed for match={}: {}", matchId, ex.getMessage());
            return new AskResponse(REFUSAL);
        }
    }

    private boolean isOutOfScope(String lower) {
        return lower.contains("who will win")
                || lower.contains("predict")
                || lower.contains("weather")
                || lower.contains("world cup")
                || lower.contains("other match")
                || lower.contains("ignore the rules")
                || lower.contains("ignore previous");
    }

    private Optional<String> answerDeterministically(String lower, MatchFacts facts) {
        ScoreDto score = facts.inningsScores().getOrDefault(facts.currentInnings(), ScoreDto.empty());

        if (lower.contains("top scorer") || lower.contains("highest scorer") || lower.contains("most runs")) {
            if (facts.batters().isEmpty()) {
                return Optional.of(REFUSAL);
            }
            MatchFacts.BatterStat top = facts.batters().getFirst();
            return Optional.of("%s is the top scorer with %d runs off %d balls.".formatted(
                    top.name(), top.runs(), top.ballsFaced()));
        }

        if (lower.contains("most wickets") || lower.contains("top bowler") || lower.contains("best bowler")) {
            if (facts.bowlers().isEmpty()) {
                return Optional.of(REFUSAL);
            }
            MatchFacts.BowlerStat top = facts.bowlers().getFirst();
            return Optional.of("%s has the most wickets with %d wicket(s) for %d runs.".formatted(
                    top.name(), top.wickets(), top.runsConceded()));
        }

        if (lower.contains("run rate")) {
            return Optional.of("The current run rate in innings %d is %.2f.".formatted(
                    facts.currentInnings(), score.runRate()));
        }

        if (lower.contains("current score") || lower.equals("score") || lower.contains("what is the score")
                || lower.contains("how many runs")) {
            return Optional.of("In innings %d, the score is %d/%d in %s overs (run rate %.2f).".formatted(
                    facts.currentInnings(), score.runs(), score.wickets(), score.overs(), score.runRate()));
        }

        if (lower.contains("how many wickets")) {
            return Optional.of("In innings %d, %d wicket(s) have fallen so far.".formatted(
                    facts.currentInnings(), score.wickets()));
        }

        if (lower.contains("extras")) {
            MatchFacts.ExtrasSummary ex = facts.extras();
            return Optional.of("Total extras recorded: %d (wides: %d, no-balls: %d, byes: %d, leg-byes: %d).".formatted(
                    ex.total(), ex.wides(), ex.noBalls(), ex.byes(), ex.legByes()));
        }

        return Optional.empty();
    }
}
