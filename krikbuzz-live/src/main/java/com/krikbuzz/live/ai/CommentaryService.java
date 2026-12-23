package com.krikbuzz.live.ai;

import com.krikbuzz.live.ball.Ball;
import com.krikbuzz.live.ball.BallSaved;
import com.krikbuzz.live.ball.BallService;
import com.krikbuzz.live.ball.ExtraType;
import com.krikbuzz.live.ball.ScoreDto;
import com.krikbuzz.live.realtime.BallBroadcaster;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Duration;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

@Service
public class CommentaryService {

    private static final Logger log = LoggerFactory.getLogger(CommentaryService.class);

    private static final String SYSTEM_PROMPT = """
            Write one line (max 20 words) of cricket commentary using only the facts below.
            Do not add names, numbers or events that are not listed.
            """;

    private final LlmClient llmClient;
    private final BallService ballService;
    private final BallBroadcaster broadcaster;
    private final Executor commentaryExecutor;
    private final Duration timeout;

    public CommentaryService(
            LlmClient llmClient,
            BallService ballService,
            BallBroadcaster broadcaster,
            @Qualifier("commentaryExecutor") Executor commentaryExecutor,
            @Value("${app.llm.timeout-ms:4000}") long timeoutMs
    ) {
        this.llmClient = llmClient;
        this.ballService = ballService;
        this.broadcaster = broadcaster;
        this.commentaryExecutor = commentaryExecutor;
        this.timeout = Duration.ofMillis(timeoutMs);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onBallSaved(BallSaved event) {
        Ball ball = event.ball();
        ScoreDto score = event.score();
        try {
            commentaryExecutor.execute(() -> generateAndPublish(ball, score));
        } catch (RejectedExecutionException ex) {
            log.warn("Commentary executor queue full; using fallback for match={} seq={}",
                    ball.getMatchId(), ball.getSeq());
            String fallback = fallbackLine(ball);
            persistAndBroadcast(ball, fallback);
        }
    }

    public String generateLine(Ball ball, ScoreDto score) {
        if (!llmClient.isConfigured()) {
            return fallbackLine(ball);
        }
        String facts = buildSingleBallFacts(ball, score);
        try {
            String line = llmClient.complete(SYSTEM_PROMPT, facts, timeout, 0.3);
            if (line == null || line.isBlank()) {
                return fallbackLine(ball);
            }
            return line.replace("\n", " ").trim();
        } catch (Exception ex) {
            log.debug("LLM commentary failed for seq={} (using fallback): {}", ball.getSeq(), ex.getMessage());
            return fallbackLine(ball);
        }
    }

    private void generateAndPublish(Ball ball, ScoreDto score) {
        String line = generateLine(ball, score);
        persistAndBroadcast(ball, line);
    }

    private void persistAndBroadcast(Ball ball, String line) {
        try {
            ballService.updateCommentary(ball.getId(), line);
        } catch (Exception ex) {
            log.warn("Failed saving commentary for ballId={}: {}", ball.getId(), ex.getMessage());
        }
        broadcaster.broadcastEvent(ball.getMatchId(), CommentaryMessage.of(ball.getMatchId(), ball.getSeq(), line));
    }

    private String buildSingleBallFacts(Ball b, ScoreDto score) {
        return "Innings: %d, Over: %d.%d, Batter: %s, Bowler: %s, RunsBat: %d, ExtraType: %s, ExtraRuns: %d, Wicket: %s, Dismissal: %s, Score: %d/%d (%s ov)"
                .formatted(
                        b.getInnings(),
                        b.getOverNo(),
                        b.getBallNo(),
                        b.getBatter(),
                        b.getBowler(),
                        b.getRunsBat(),
                        b.getExtraType().name(),
                        b.getExtraRuns(),
                        b.isWicket(),
                        b.getDismissal() == null ? "none" : b.getDismissal(),
                        score.runs(),
                        score.wickets(),
                        score.overs()
                );
    }

    public static String fallbackLine(Ball b) {
        if (b.isWicket()) {
            String how = b.getDismissal() != null ? b.getDismissal() : "out";
            return "WICKET! %s is %s off %s.".formatted(b.getBatter(), how, b.getBowler());
        }
        if (b.getExtraType() == ExtraType.WIDE) {
            return "WIDE! %s strays down the side; %d extra run to the total.".formatted(b.getBowler(), b.getExtraRuns());
        }
        if (b.getExtraType() == ExtraType.NOBALL) {
            return "NO BALL! %s oversteps; %d extra run added.".formatted(b.getBowler(), b.getExtraRuns());
        }
        return switch (b.getRunsBat()) {
            case 6 -> "SIX! %s launches %s clean over the ropes!".formatted(b.getBatter(), b.getBowler());
            case 4 -> "FOUR! %s finds the boundary off %s.".formatted(b.getBatter(), b.getBowler());
            case 3 -> "Three runs! %s works %s into the gap and runs hard.".formatted(b.getBatter(), b.getBowler());
            case 2 -> "Two runs! %s places %s nicely for a brace.".formatted(b.getBatter(), b.getBowler());
            case 1 -> "Single taken by %s off %s.".formatted(b.getBatter(), b.getBowler());
            default -> "Dot ball. Tight line from %s to %s.".formatted(b.getBowler(), b.getBatter());
        };
    }
}
