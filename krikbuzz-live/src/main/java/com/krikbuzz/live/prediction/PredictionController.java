package com.krikbuzz.live.prediction;

import com.krikbuzz.live.common.ApiException;
import com.krikbuzz.live.match.MatchRepository;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/matches")
public class PredictionController {

    private final PredictionService predictionService;
    private final LeaderboardService leaderboardService;
    private final MatchRepository matchRepository;

    public PredictionController(
            PredictionService predictionService,
            LeaderboardService leaderboardService,
            MatchRepository matchRepository
    ) {
        this.predictionService = predictionService;
        this.leaderboardService = leaderboardService;
        this.matchRepository = matchRepository;
    }

    @PostMapping("/{id}/predictions")
    public ResponseEntity<PredictionDto> predict(
            @PathVariable String id,
            @Valid @RequestBody PredictionRequest request,
            Authentication authentication
    ) {
        Long userId = (Long) authentication.getPrincipal();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(predictionService.placePrediction(userId, id, request));
    }

    @GetMapping("/{id}/leaderboard")
    public List<LeaderboardEntry> leaderboard(@PathVariable String id) {
        if (!matchRepository.existsById(id)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Match not found: " + id);
        }
        return leaderboardService.getLeaderboard(id);
    }
}
