package com.krikbuzz.live.ball;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class ScoreboardService {

    private final BallRepository ballRepository;

    public ScoreboardService(BallRepository ballRepository) {
        this.ballRepository = ballRepository;
    }

    public static ScoreDto compute(List<Ball> inningsBalls) {
        int runs = 0;
        int wickets = 0;
        int legalBalls = 0;

        for (Ball b : inningsBalls) {
            runs += b.getRunsBat() + b.getExtraRuns();
            if (b.isWicket()) {
                wickets++;
            }
            if (b.isLegal()) {
                legalBalls++;
            }
        }
        return toScore(runs, wickets, legalBalls);
    }

    public static String formatOvers(int legalBalls) {
        return (legalBalls / 6) + "." + (legalBalls % 6);
    }

    public static double computeRunRate(int runs, int legalBalls) {
        if (legalBalls <= 0) {
            return 0.0;
        }
        return BigDecimal.valueOf(runs)
                .multiply(BigDecimal.valueOf(6))
                .divide(BigDecimal.valueOf(legalBalls), 2, RoundingMode.HALF_UP)
                .doubleValue();
    }

    private static ScoreDto toScore(int runs, int wickets, int legalBalls) {
        return new ScoreDto(runs, wickets, formatOvers(legalBalls), computeRunRate(runs, legalBalls));
    }

    public int currentInnings(String matchId) {
        return ballRepository.findTopByMatchIdOrderBySeqDesc(matchId)
                .map(Ball::getInnings)
                .orElse(1);
    }

    public ScoreDto currentScore(String matchId) {
        int innings = currentInnings(matchId);
        List<Ball> inningsBalls = ballRepository.findByMatchIdAndInningsOrderBySeqAsc(matchId, innings);
        return compute(inningsBalls);
    }

    public ScoreDto scoreForInnings(String matchId, int innings) {
        List<Ball> inningsBalls = ballRepository.findByMatchIdAndInningsOrderBySeqAsc(matchId, innings);
        return compute(inningsBalls);
    }

    public Map<Integer, ScoreDto> computeScoresBySeq(List<Ball> orderedMatchBalls) {
        Map<Integer, ScoreDto> bySeq = new HashMap<>();
        Map<Integer, int[]> inningsTotals = new HashMap<>(); // [runs, wickets, legalBalls]

        for (Ball b : orderedMatchBalls) {
            int[] t = inningsTotals.computeIfAbsent(b.getInnings(), k -> new int[3]);
            t[0] += b.getRunsBat() + b.getExtraRuns();
            if (b.isWicket()) {
                t[1]++;
            }
            if (b.isLegal()) {
                t[2]++;
            }
            bySeq.put(b.getSeq(), toScore(t[0], t[1], t[2]));
        }
        return bySeq;
    }
}
