package com.krikbuzz.live.prediction;

import com.krikbuzz.live.ball.Ball;
import com.krikbuzz.live.ball.BallRepository;
import com.krikbuzz.live.common.ApiException;
import com.krikbuzz.live.match.MatchRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class PredictionService {

    private final MatchRepository matchRepository;
    private final BallRepository ballRepository;
    private final PredictionRepository predictionRepository;

    public PredictionService(
            MatchRepository matchRepository,
            BallRepository ballRepository,
            PredictionRepository predictionRepository
    ) {
        this.matchRepository = matchRepository;
        this.ballRepository = ballRepository;
        this.predictionRepository = predictionRepository;
    }

    @Transactional
    public PredictionDto placePrediction(Long userId, String matchId, PredictionRequest req) {
        String bucket = req.bucket().trim();
        if (!ScoringService.isValidBucket(bucket)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "bucket must be one of: 0-5, 6-10, 11+");
        }

        // Lock match row so a prediction cannot sneak in while the first ball of the over is saved.
        matchRepository.findByIdForUpdate(matchId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match not found: " + matchId));

        if (ballRepository.existsByMatchIdAndInningsAndOverNo(matchId, req.innings(), req.over())) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "Over " + req.over() + " of innings " + req.innings() + " has already started; predictions are locked");
        }

        Optional<Ball> latestInInnings = ballRepository
                .findTopByMatchIdAndInningsOrderBySeqDesc(matchId, req.innings());
        int allowedOver = latestInInnings.map(b -> b.getOverNo() + 1).orElse(1);

        if (req.over() != allowedOver) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_CONTENT,
                    "Predictions are only allowed for the next over (over " + allowedOver + ")");
        }

        if (predictionRepository.existsByUserIdAndMatchIdAndInningsAndOverNo(
                userId, matchId, req.innings(), req.over())) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "You have already submitted a prediction for this over");
        }

        Prediction prediction = new Prediction(userId, matchId, req.innings(), req.over(), bucket);
        try {
            prediction = predictionRepository.saveAndFlush(prediction);
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "You have already submitted a prediction for this over");
        }
        return PredictionDto.from(prediction);
    }
}
