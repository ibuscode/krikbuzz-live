package com.krikbuzz.live.ai;

import com.krikbuzz.live.ball.Ball;
import com.krikbuzz.live.ball.BallRepository;
import com.krikbuzz.live.ball.ExtraType;
import com.krikbuzz.live.ball.ScoreDto;
import com.krikbuzz.live.ball.ScoreboardService;
import com.krikbuzz.live.common.ApiException;
import com.krikbuzz.live.match.Match;
import com.krikbuzz.live.match.MatchRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.*;

@Service
public class FactsBuilder {

    private final MatchRepository matchRepository;
    private final BallRepository ballRepository;
    private final ObjectMapper objectMapper;

    public FactsBuilder(MatchRepository matchRepository, BallRepository ballRepository, ObjectMapper objectMapper) {
        this.matchRepository = matchRepository;
        this.ballRepository = ballRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public MatchFacts build(String matchId) {
        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match not found: " + matchId));
        List<Ball> balls = ballRepository.findByMatchIdOrderBySeqAsc(matchId);

        Map<Integer, List<Ball>> byInnings = new LinkedHashMap<>();
        Map<String, int[]> batterMap = new LinkedHashMap<>(); // [runs, ballsFaced, fours, sixes]
        Map<String, int[]> bowlerMap = new LinkedHashMap<>(); // [wickets, runsConceded, legalBalls]

        int totalExtras = 0, wides = 0, noBalls = 0, byes = 0, legByes = 0;
        List<String> fallOfWickets = new ArrayList<>();

        Map<Integer, Integer> runningRuns = new HashMap<>();
        Map<Integer, Integer> runningWkts = new HashMap<>();

        for (Ball b : balls) {
            byInnings.computeIfAbsent(b.getInnings(), k -> new ArrayList<>()).add(b);

            int[] bat = batterMap.computeIfAbsent(b.getBatter(), k -> new int[4]);
            bat[0] += b.getRunsBat();
            if (b.getExtraType() != ExtraType.WIDE) {
                bat[1]++;
            }
            if (b.getRunsBat() == 4) bat[2]++;
            if (b.getRunsBat() == 6) bat[3]++;

            int[] bowl = bowlerMap.computeIfAbsent(b.getBowler(), k -> new int[3]);
            if (b.isWicket()) bowl[0]++;
            if (b.getExtraType() != ExtraType.BYE && b.getExtraType() != ExtraType.LEGBYE) {
                bowl[1] += b.getRunsBat() + b.getExtraRuns();
            }
            if (b.isLegal()) bowl[2]++;

            totalExtras += b.getExtraRuns();
            switch (b.getExtraType()) {
                case WIDE -> wides += b.getExtraRuns();
                case NOBALL -> noBalls += b.getExtraRuns();
                case BYE -> byes += b.getExtraRuns();
                case LEGBYE -> legByes += b.getExtraRuns();
                default -> {}
            }

            int r = runningRuns.merge(b.getInnings(), b.totalRuns(), Integer::sum);
            if (b.isWicket()) {
                int w = runningWkts.merge(b.getInnings(), 1, Integer::sum);
                fallOfWickets.add("Innings %d: %d/%d (%s, %d.%d ov)".formatted(
                        b.getInnings(), r, w, b.getBatter(), b.getOverNo(), b.getBallNo()));
            }
        }

        Map<Integer, ScoreDto> inningsScores = new LinkedHashMap<>();
        byInnings.forEach((inn, list) -> inningsScores.put(inn, ScoreboardService.compute(list)));
        int currentInnings = balls.isEmpty() ? 1 : balls.getLast().getInnings();

        List<MatchFacts.BatterStat> batters = batterMap.entrySet().stream()
                .map(e -> new MatchFacts.BatterStat(e.getKey(), e.getValue()[0], e.getValue()[1], e.getValue()[2], e.getValue()[3]))
                .sorted(Comparator.comparingInt(MatchFacts.BatterStat::runs).reversed()
                        .thenComparing(MatchFacts.BatterStat::name))
                .toList();

        List<MatchFacts.BowlerStat> bowlers = bowlerMap.entrySet().stream()
                .map(e -> new MatchFacts.BowlerStat(e.getKey(), e.getValue()[0], e.getValue()[1], e.getValue()[2]))
                .sorted(Comparator.comparingInt(MatchFacts.BowlerStat::wickets).reversed()
                        .thenComparingInt(MatchFacts.BowlerStat::runsConceded))
                .toList();

        List<String> last6 = balls.stream()
                .skip(Math.max(0, balls.size() - 6))
                .map(b -> "%d.%d %s to %s: %d run(s)%s%s".formatted(
                        b.getOverNo(),
                        b.getBallNo(),
                        b.getBowler(),
                        b.getBatter(),
                        b.totalRuns(),
                        b.getExtraType() != ExtraType.NONE ? " (" + b.getExtraType().name() + ")" : "",
                        b.isWicket() ? " WICKET" : ""
                ))
                .toList();

        return new MatchFacts(
                match.getId(),
                match.getTeamA(),
                match.getTeamB(),
                match.getStatus(),
                balls.size(),
                currentInnings,
                inningsScores,
                batters,
                bowlers,
                new MatchFacts.ExtrasSummary(totalExtras, wides, noBalls, byes, legByes),
                last6,
                fallOfWickets
        );
    }

    public String toJson(MatchFacts facts) {
        return objectMapper.writeValueAsString(facts);
    }
}
