package com.krikbuzz.live.match;

import com.krikbuzz.live.ball.ScoreDto;
import com.krikbuzz.live.ball.ScoreboardService;
import com.krikbuzz.live.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/matches")
public class MatchController {

    private final MatchRepository matchRepository;
    private final ScoreboardService scoreboardService;

    public MatchController(MatchRepository matchRepository, ScoreboardService scoreboardService) {
        this.matchRepository = matchRepository;
        this.scoreboardService = scoreboardService;
    }

    @GetMapping
    public List<MatchDto> listMatches() {
        return matchRepository.findAll().stream()
                .map(this::toDto)
                .toList();
    }

    @GetMapping("/{id}")
    public MatchDto getMatch(@PathVariable String id) {
        Match match = matchRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match not found: " + id));
        return toDto(match);
    }

    private MatchDto toDto(Match m) {
        int innings = scoreboardService.currentInnings(m.getId());
        ScoreDto score = scoreboardService.scoreForInnings(m.getId(), innings);
        boolean teamABatting = (innings % 2 == 1);
        return new MatchDto(
                m.getId(),
                m.getTeamA(),
                m.getTeamB(),
                m.getStatus(),
                m.getLastSeq(),
                innings,
                teamABatting ? m.getTeamA() : m.getTeamB(),
                teamABatting ? m.getTeamB() : m.getTeamA(),
                score
        );
    }
}
