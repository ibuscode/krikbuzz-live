package com.krikbuzz.live.prediction;

public record LeaderboardEntry(
        int rank,
        Long userId,
        String name,
        long points
) {
}
