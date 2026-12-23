package com.krikbuzz.live.match;

import com.krikbuzz.live.ball.ScoreDto;

public record MatchDto(
        String id,
        String teamA,
        String teamB,
        String status,
        int lastSeq,
        int innings,
        String battingTeam,
        String bowlingTeam,
        ScoreDto score
) {
}
