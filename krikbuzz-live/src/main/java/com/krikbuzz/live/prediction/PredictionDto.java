package com.krikbuzz.live.prediction;

import java.time.Instant;

public record PredictionDto(
        Long id,
        Long userId,
        String matchId,
        int innings,
        int over,
        String bucket,
        Integer points,
        boolean scored,
        Instant createdAt
) {
    public static PredictionDto from(Prediction p) {
        return new PredictionDto(
                p.getId(),
                p.getUserId(),
                p.getMatchId(),
                p.getInnings(),
                p.getOverNo(),
                p.getBucket(),
                p.getPoints(),
                p.isScored(),
                p.getCreatedAt()
        );
    }
}
