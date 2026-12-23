package com.krikbuzz.live.ai;

import com.krikbuzz.live.ball.ScoreDto;

import java.util.List;
import java.util.Map;

public record MatchFacts(
        String matchId,
        String teamA,
        String teamB,
        String status,
        int totalBallsRecorded,
        int currentInnings,
        Map<Integer, ScoreDto> inningsScores,
        List<BatterStat> batters,
        List<BowlerStat> bowlers,
        ExtrasSummary extras,
        List<String> last6Balls,
        List<String> fallOfWickets
) {
    public record BatterStat(String name, int runs, int ballsFaced, int fours, int sixes) {}
    public record BowlerStat(String name, int wickets, int runsConceded, int legalBalls) {}
    public record ExtrasSummary(int total, int wides, int noBalls, int byes, int legByes) {}
}
