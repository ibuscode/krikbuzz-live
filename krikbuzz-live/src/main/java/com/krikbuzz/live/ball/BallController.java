package com.krikbuzz.live.ball;

import com.krikbuzz.live.common.ApiException;
import com.krikbuzz.live.match.MatchRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/matches")
public class BallController {

    private final MatchRepository matchRepository;
    private final BallRepository ballRepository;
    private final ScoreboardService scoreboardService;

    public BallController(
            MatchRepository matchRepository,
            BallRepository ballRepository,
            ScoreboardService scoreboardService
    ) {
        this.matchRepository = matchRepository;
        this.ballRepository = ballRepository;
        this.scoreboardService = scoreboardService;
    }

    @GetMapping("/{id}/balls")
    public BallsResponse getBalls(
            @PathVariable String id,
            @RequestParam(value = "since", required = false) String sinceParam
    ) {
        if (!matchRepository.existsById(id)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Match not found: " + id);
        }
        int since = parseSince(sinceParam);
        List<Ball> allBalls = ballRepository.findByMatchIdOrderBySeqAsc(id);
        Map<Integer, ScoreDto> scoresBySeq = scoreboardService.computeScoresBySeq(allBalls);

        List<BallDto> dtos = allBalls.stream()
                .filter(b -> b.getSeq() > since)
                .map(b -> BallDto.from(b, scoresBySeq.getOrDefault(b.getSeq(), ScoreDto.empty())))
                .toList();
        return new BallsResponse(dtos);
    }

    public static int parseSince(String sinceParam) {
        if (sinceParam == null || sinceParam.isBlank()) {
            return 0;
        }
        try {
            int value = Integer.parseInt(sinceParam.trim());
            return Math.max(0, value);
        } catch (NumberFormatException ex) {
            return 0;
        }
    }
}
