package com.krikbuzz.live.ball;

import com.krikbuzz.live.common.ApiException;
import com.krikbuzz.live.match.Match;
import com.krikbuzz.live.match.MatchRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class BallService {

    private final MatchRepository matchRepository;
    private final BallRepository ballRepository;
    private final ApplicationEventPublisher events;

    public BallService(
            MatchRepository matchRepository,
            BallRepository ballRepository,
            ApplicationEventPublisher events
    ) {
        this.matchRepository = matchRepository;
        this.ballRepository = ballRepository;
        this.events = events;
    }

    /**
     * The single write path for inserting balls.
     * Locks the match row to guarantee gap-free, strictly increasing seq values.
     */
    @Transactional
    public Ball appendBall(String matchId, BallDraft draft) {
        Match match = matchRepository.findByIdForUpdate(matchId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match not found: " + matchId));
        int seq = match.getLastSeq() + 1;
        match.setLastSeq(seq);
        matchRepository.save(match);

        Ball ball = ballRepository.save(Ball.from(matchId, seq, draft));

        List<Ball> inningsBalls = ballRepository.findByMatchIdAndInningsOrderBySeqAsc(matchId, ball.getInnings());
        ScoreDto score = ScoreboardService.compute(inningsBalls);
        boolean overCompleted = ball.isLegal() && ball.getBallNo() == 6;

        events.publishEvent(new BallSaved(ball, score, overCompleted));
        return ball;
    }

    @Transactional
    public void updateCommentary(Long ballId, String commentary) {
        ballRepository.findById(ballId).ifPresent(ball -> {
            ball.setCommentary(commentary);
            ballRepository.save(ball);
        });
    }
}
