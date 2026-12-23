package com.krikbuzz.live.ball;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ScoreboardServiceTest {

    @Test
    void emptyInningsHasZeroRunRateAndZeroOvers() {
        ScoreDto score = ScoreboardService.compute(List.of());
        assertThat(score.runs()).isEqualTo(0);
        assertThat(score.wickets()).isEqualTo(0);
        assertThat(score.overs()).isEqualTo("0.0");
        assertThat(score.runRate()).isEqualTo(0.0);
    }

    @Test
    void wideAndNoBallAreNotLegalBallsAndAddExtraRuns() {
        List<Ball> balls = List.of(
                ball(1, 1, 1, 1, 4, ExtraType.NONE, 0, true, false),
                ball(2, 1, 1, 1, 0, ExtraType.WIDE, 1, false, false),
                ball(3, 1, 1, 1, 0, ExtraType.NOBALL, 1, false, false),
                ball(4, 1, 1, 2, 2, ExtraType.NONE, 0, true, false),
                ball(5, 1, 1, 3, 0, ExtraType.NONE, 0, true, true)
        );
        ScoreDto score = ScoreboardService.compute(balls);
        assertThat(score.runs()).isEqualTo(8);
        assertThat(score.wickets()).isEqualTo(1);
        assertThat(score.overs()).isEqualTo("0.3");
        assertThat(score.runRate()).isEqualTo(16.0);
    }

    @Test
    void twentySevenLegalBallsIsFourPointThreeOvers() {
        List<Ball> balls = new ArrayList<>();
        for (int i = 1; i <= 27; i++) {
            int over = ((i - 1) / 6) + 1;
            int ballNo = ((i - 1) % 6) + 1;
            balls.add(ball(i, 1, over, ballNo, 1, ExtraType.NONE, 0, true, false));
        }
        ScoreDto score = ScoreboardService.compute(balls);
        assertThat(score.runs()).isEqualTo(27);
        assertThat(score.overs()).isEqualTo("4.3");
        assertThat(score.runRate()).isEqualTo(6.0);
    }

    @Test
    void computeScoresBySeqTracksSeparateInningsIndependently() {
        List<Ball> balls = List.of(
                ball(1, 1, 1, 1, 4, ExtraType.NONE, 0, true, false),
                ball(2, 1, 1, 2, 6, ExtraType.NONE, 0, true, false),
                ball(3, 2, 1, 1, 1, ExtraType.NONE, 0, true, false)
        );
        Map<Integer, ScoreDto> bySeq = new ScoreboardService(null).computeScoresBySeq(balls);
        assertThat(bySeq.get(1).runs()).isEqualTo(4);
        assertThat(bySeq.get(2).runs()).isEqualTo(10);
        assertThat(bySeq.get(2).overs()).isEqualTo("0.2");
        assertThat(bySeq.get(3).runs()).isEqualTo(1);
        assertThat(bySeq.get(3).overs()).isEqualTo("0.1");
    }

    @Test
    void parseSinceDefaultsInvalidAndNegativeToZero() {
        assertThat(BallController.parseSince(null)).isEqualTo(0);
        assertThat(BallController.parseSince("")).isEqualTo(0);
        assertThat(BallController.parseSince("abc")).isEqualTo(0);
        assertThat(BallController.parseSince("-5")).isEqualTo(0);
        assertThat(BallController.parseSince("12")).isEqualTo(12);
    }

    private static Ball ball(
            int seq, int innings, int over, int ballNo,
            int runsBat, ExtraType extraType, int extraRuns,
            boolean legal, boolean wicket
    ) {
        return Ball.from("demo", seq, new BallDraft(
                innings, over, ballNo, "A. Batter", "B. Bowler",
                runsBat, extraType, extraRuns, legal, wicket, wicket ? "bowled" : null
        ));
    }
}
