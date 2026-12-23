package com.krikbuzz.live.ball;

public record BallDraft(
        int innings,
        int overNo,
        int ballNo,
        String batter,
        String bowler,
        int runsBat,
        ExtraType extraType,
        int extraRuns,
        boolean legal,
        boolean wicket,
        String dismissal
) {
}
