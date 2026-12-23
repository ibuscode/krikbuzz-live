package com.krikbuzz.live.ball;

public record BallDto(
        String type,
        String matchId,
        int seq,
        int innings,
        int over,
        int ball,
        String batter,
        String bowler,
        int runs,
        int runsBat,
        String extraType,
        int extraRuns,
        boolean legal,
        boolean wicket,
        String dismissal,
        String commentary,
        ScoreDto score
) {
    public static BallDto from(Ball b, ScoreDto score) {
        return new BallDto(
                "ball",
                b.getMatchId(),
                b.getSeq(),
                b.getInnings(),
                b.getOverNo(),
                b.getBallNo(),
                b.getBatter(),
                b.getBowler(),
                b.totalRuns(),
                b.getRunsBat(),
                b.getExtraType().name(),
                b.getExtraRuns(),
                b.isLegal(),
                b.isWicket(),
                b.getDismissal(),
                b.getCommentary(),
                score
        );
    }
}
