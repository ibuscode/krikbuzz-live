package com.krikbuzz.live.prediction;

import com.krikbuzz.live.ball.Ball;
import com.krikbuzz.live.ball.BallRepository;
import com.krikbuzz.live.ball.BallSaved;
import com.krikbuzz.live.realtime.BallBroadcaster;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Set;

@Service
public class ScoringService {

    private static final Logger log = LoggerFactory.getLogger(ScoringService.class);
    public static final Set<String> VALID_BUCKETS = Set.of("0-5", "6-10", "11+");

    private final BallRepository ballRepository;
    private final PredictionRepository predictionRepository;
    private final LeaderboardService leaderboardService;
    private final BallBroadcaster broadcaster;
    private final TransactionTemplate newTx;

    public ScoringService(
            BallRepository ballRepository,
            PredictionRepository predictionRepository,
            LeaderboardService leaderboardService,
            BallBroadcaster broadcaster,
            PlatformTransactionManager transactionManager
    ) {
        this.ballRepository = ballRepository;
        this.predictionRepository = predictionRepository;
        this.leaderboardService = leaderboardService;
        this.broadcaster = broadcaster;
        this.newTx = new TransactionTemplate(transactionManager);
        this.newTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public static boolean isValidBucket(String bucket) {
        return bucket != null && VALID_BUCKETS.contains(bucket);
    }

    public static int bucketIndex(int runs) {
        return runs <= 5 ? 0 : runs <= 10 ? 1 : 2;
    }

    public static int bucketIndex(String bucket) {
        return switch (bucket) {
            case "0-5" -> 0;
            case "6-10" -> 1;
            case "11+" -> 2;
            default -> throw new IllegalArgumentException("Invalid bucket: " + bucket + ". Must be one of 0-5, 6-10, 11+");
        };
    }

    public static int points(int predictedIdx, int actualIdx) {
        int diff = Math.abs(predictedIdx - actualIdx);
        return diff == 0 ? 10 : diff == 1 ? 3 : 0;
    }

    public int scoreOver(String matchId, int innings, int overNo) {
        List<Ball> overBalls = ballRepository.findByMatchIdAndInningsAndOverNo(matchId, innings, overNo);
        int overRuns = 0;
        for (Ball b : overBalls) {
            overRuns += b.getRunsBat() + b.getExtraRuns();
        }
        int actualIdx = bucketIndex(overRuns);

        List<Prediction> unscored = predictionRepository
                .findByMatchIdAndInningsAndOverNoAndScoredFalse(matchId, innings, overNo);
        if (unscored.isEmpty()) {
            return 0;
        }
        for (Prediction p : unscored) {
            int pts = points(bucketIndex(p.getBucket()), actualIdx);
            p.setPoints(pts);
            p.setScored(true);
        }
        predictionRepository.saveAll(unscored);
        return unscored.size();
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onBallSaved(BallSaved event) {
        if (!event.overCompleted()) {
            return;
        }
        Ball ball = event.ball();
        try {
            Integer scoredCount = newTx.execute(status ->
                    scoreOver(ball.getMatchId(), ball.getInnings(), ball.getOverNo()));
            if (scoredCount != null && scoredCount > 0) {
                List<LeaderboardEntry> entries = leaderboardService.getLeaderboard(ball.getMatchId());
                broadcaster.broadcastEvent(
                        ball.getMatchId(),
                        LeaderboardMessage.of(ball.getMatchId(), ball.getInnings(), ball.getOverNo(), entries)
                );
            }
        } catch (Exception ex) {
            log.warn("Failed scoring over match={} innings={} over={}: {}",
                    ball.getMatchId(), ball.getInnings(), ball.getOverNo(), ex.getMessage());
        }
    }
}
