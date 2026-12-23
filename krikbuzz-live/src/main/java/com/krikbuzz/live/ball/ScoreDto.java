package com.krikbuzz.live.ball;

public record ScoreDto(
        int runs,
        int wickets,
        String overs,
        double runRate
) {
    public static ScoreDto empty() {
        return new ScoreDto(0, 0, "0.0", 0.0);
    }
}
