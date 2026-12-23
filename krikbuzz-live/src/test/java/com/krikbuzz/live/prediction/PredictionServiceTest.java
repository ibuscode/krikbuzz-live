package com.krikbuzz.live.prediction;

import com.krikbuzz.live.ball.Ball;
import com.krikbuzz.live.ball.BallDraft;
import com.krikbuzz.live.ball.BallRepository;
import com.krikbuzz.live.ball.ExtraType;
import com.krikbuzz.live.common.ApiException;
import com.krikbuzz.live.match.Match;
import com.krikbuzz.live.match.MatchRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PredictionServiceTest {

    private MatchRepository matchRepo;
    private BallRepository ballRepo;
    private PredictionRepository predRepo;
    private PredictionService service;

    @BeforeEach
    void setUp() {
        matchRepo = mock(MatchRepository.class);
        ballRepo = mock(BallRepository.class);
        predRepo = mock(PredictionRepository.class);
        service = new PredictionService(matchRepo, ballRepo, predRepo);
        when(matchRepo.findByIdForUpdate("demo")).thenReturn(Optional.of(new Match("demo", "A", "B")));
    }

    @Test
    void rejectsInvalidBucketWith400() {
        assertThatThrownBy(() -> service.placePrediction(1L, "demo", new PredictionRequest(1, 1, "99+")))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void rejectsPredictionAfterFirstBallWith409() {
        when(ballRepo.existsByMatchIdAndInningsAndOverNo("demo", 1, 1)).thenReturn(true);

        assertThatThrownBy(() -> service.placePrediction(1L, "demo", new PredictionRequest(1, 1, "6-10")))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void rejectsSkippingAheadBeyondNextOverWith422() {
        Ball last = Ball.from("demo", 1, new BallDraft(1, 1, 1, "A", "B", 1, ExtraType.NONE, 0, true, false, null));
        when(ballRepo.existsByMatchIdAndInningsAndOverNo("demo", 1, 3)).thenReturn(false);
        when(ballRepo.findTopByMatchIdAndInningsOrderBySeqDesc("demo", 1)).thenReturn(Optional.of(last));

        assertThatThrownBy(() -> service.placePrediction(1L, "demo", new PredictionRequest(1, 3, "6-10")))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getStatus())
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
    }

    @Test
    void rejectsDuplicatePredictionWith409OnConstraintViolation() {
        when(ballRepo.existsByMatchIdAndInningsAndOverNo("demo", 1, 1)).thenReturn(false);
        when(ballRepo.findTopByMatchIdAndInningsOrderBySeqDesc("demo", 1)).thenReturn(Optional.empty());
        when(predRepo.existsByUserIdAndMatchIdAndInningsAndOverNo(1L, "demo", 1, 1)).thenReturn(false);
        when(predRepo.saveAndFlush(any(Prediction.class))).thenThrow(new DataIntegrityViolationException("duplicate"));

        assertThatThrownBy(() -> service.placePrediction(1L, "demo", new PredictionRequest(1, 1, "0-5")))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void allowsPredictionForNextOver() {
        Ball last = Ball.from("demo", 1, new BallDraft(1, 1, 1, "A", "B", 1, ExtraType.NONE, 0, true, false, null));
        when(ballRepo.existsByMatchIdAndInningsAndOverNo("demo", 1, 2)).thenReturn(false);
        when(ballRepo.findTopByMatchIdAndInningsOrderBySeqDesc("demo", 1)).thenReturn(Optional.of(last));
        when(predRepo.existsByUserIdAndMatchIdAndInningsAndOverNo(1L, "demo", 1, 2)).thenReturn(false);
        when(predRepo.saveAndFlush(any(Prediction.class))).thenAnswer(inv -> {
            Prediction p = inv.getArgument(0);
            p.setId(42L);
            return p;
        });

        PredictionDto dto = service.placePrediction(1L, "demo", new PredictionRequest(1, 2, "11+"));
        assertThat(dto.id()).isEqualTo(42L);
        assertThat(dto.bucket()).isEqualTo("11+");
        assertThat(dto.over()).isEqualTo(2);
    }
}
