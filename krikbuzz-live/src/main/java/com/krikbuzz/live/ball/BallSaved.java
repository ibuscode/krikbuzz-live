package com.krikbuzz.live.ball;

public record BallSaved(
        Ball ball,
        ScoreDto score,
        boolean overCompleted
) {
}
