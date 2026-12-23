package com.krikbuzz.live.prediction;

import com.krikbuzz.live.ball.Ball;
import com.krikbuzz.live.ball.BallDraft;
import com.krikbuzz.live.ball.BallRepository;
import com.krikbuzz.live.ball.ExtraType;
import com.krikbuzz.live.realtime.BallBroadcaster;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class ScoringServiceTest {

    @Test
    void bucketBoundariesMatchSpec() {
        assertThat(ScoringService.bucketIndex(0)).isEqualTo(0);
        assertThat(ScoringService.bucketIndex(5)).isEqualTo(0);
        assertThat(ScoringService.bucketIndex(6)).isEqualTo(1);
        assertThat(ScoringService.bucketIndex(10)).isEqualTo(1);
        assertThat(ScoringService.bucketIndex(11)).isEqualTo(2);
        assertThat(ScoringService.bucketIndex(25)).isEqualTo(2);
    }

    @Test
    void scoringMatrixAwardsTenThreeAndZero() {
        assertThat(ScoringService.points(0, 0)).isEqualTo(10);
        assertThat(ScoringService.points(1, 1)).isEqualTo(10);
        assertThat(ScoringService.points(2, 2)).isEqualTo(10);

        assertThat(ScoringService.points(0, 1)).isEqualTo(3);
        assertThat(ScoringService.points(1, 0)).isEqualTo(3);
        assertThat(ScoringService.points(1, 2)).isEqualTo(3);
        assertThat(ScoringService.points(2, 1)).isEqualTo(3);

        assertThat(ScoringService.points(0, 2)).isEqualTo(0);
        assertThat(ScoringService.points(2, 0)).isEqualTo(0);
    }

    @Test
    void scoringTwiceDoesNotDoublePoints() {
        BallRepository ballRepo = mock(BallRepository.class);
        PredictionRepository predRepo = mock(PredictionRepository.class);
        LeaderboardService lb = mock(LeaderboardService.class);
        BallBroadcaster broadcaster = mock(BallBroadcaster.class);
        PlatformTransactionManager tx = mock(PlatformTransactionManager.class);

        Ball b1 = Ball.from("demo", 1, new BallDraft(1, 1, 1, "A", "B", 4, ExtraType.NONE, 0, true, false, null));
        Ball b2 = Ball.from("demo", 2, new BallDraft(1, 1, 2, "A", "B", 3, ExtraType.WIDE, 1, false, false, null));
        when(ballRepo.findByMatchIdAndInningsAndOverNo("demo", 1, 1)).thenReturn(List.of(b1, b2)); // 8 runs -> bucket 6-10

        Prediction p = new Prediction(10L, "demo", 1, 1, "6-10");
        when(predRepo.findByMatchIdAndInningsAndOverNoAndScoredFalse("demo", 1, 1))
                .thenReturn(List.of(p))
                .thenReturn(List.of());

        ScoringService service = new ScoringService(ballRepo, predRepo, lb, broadcaster, tx);

        int first = service.scoreOver("demo", 1, 1);
        int second = service.scoreOver("demo", 1, 1);

        assertThat(first).isEqualTo(1);
        assertThat(second).isEqualTo(0);
        assertThat(p.isScored()).isTrue();
        assertThat(p.getPoints()).isEqualTo(10);
    }
}
