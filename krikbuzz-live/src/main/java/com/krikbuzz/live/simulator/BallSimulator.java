package com.krikbuzz.live.simulator;

import com.krikbuzz.live.ball.Ball;
import com.krikbuzz.live.ball.BallDraft;
import com.krikbuzz.live.ball.BallRepository;
import com.krikbuzz.live.ball.BallService;
import com.krikbuzz.live.ball.ExtraType;
import com.krikbuzz.live.common.ApiException;
import com.krikbuzz.live.match.MatchRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class BallSimulator {

    private static final Logger log = LoggerFactory.getLogger(BallSimulator.class);
    private static final String DEMO_MATCH_ID = "demo";
    private static final String[] DISMISSALS = {"caught", "bowled", "lbw", "run out"};

    private final BallService ballService;
    private final BallRepository ballRepository;
    private final MatchRepository matchRepository;
    private final boolean enabled;
    private final int oversPerInnings;
    private final Random random = new Random();
    private final Map<String, SimulatorState> states = new ConcurrentHashMap<>();

    public BallSimulator(
            BallService ballService,
            BallRepository ballRepository,
            MatchRepository matchRepository,
            @Value("${app.simulator.enabled:true}") boolean enabled,
            @Value("${app.simulator.overs-per-innings:5}") int oversPerInnings
    ) {
        this.ballService = ballService;
        this.ballRepository = ballRepository;
        this.matchRepository = matchRepository;
        this.enabled = enabled;
        this.oversPerInnings = Math.max(1, oversPerInnings);
    }

    @Scheduled(fixedDelayString = "${app.simulator.interval-ms:2500}")
    public void tick() {
        if (!enabled) {
            return;
        }
        try {
            if (!matchRepository.existsById(DEMO_MATCH_ID)) {
                return;
            }
            generateOneBall(DEMO_MATCH_ID);
        } catch (Exception ex) {
            log.warn("Simulator tick failed: {}", ex.getMessage());
        }
    }

    public int simulateBalls(String matchId, int count) {
        if (!matchRepository.existsById(matchId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Match not found: " + matchId);
        }
        int lastSeq = 0;
        for (int i = 0; i < count; i++) {
            Ball saved = generateOneBall(matchId);
            lastSeq = saved.getSeq();
        }
        return lastSeq;
    }

    public synchronized Ball generateOneBall(String matchId) {
        SimulatorState state = states.computeIfAbsent(matchId, this::rebuildState);

        int innings = state.getInnings();
        int overNo = state.getOverNo();
        String batter = state.currentBatter();
        String bowler = state.currentBowler();

        Outcome outcome = pickOutcome();
        int ballNo = outcome.legal ? state.getLegalBallsInOver() + 1 : state.getLegalBallsInOver();

        BallDraft draft = new BallDraft(
                innings,
                overNo,
                ballNo,
                batter,
                bowler,
                outcome.runsBat,
                outcome.extraType,
                outcome.extraRuns,
                outcome.legal,
                outcome.wicket,
                outcome.dismissal
        );

        Ball saved = ballService.appendBall(matchId, draft);
        state.advance(outcome.legal, outcome.wicket, outcome.runsBat, oversPerInnings);
        return saved;
    }

    private SimulatorState rebuildState(String matchId) {
        Optional<Ball> lastBall = ballRepository.findTopByMatchIdOrderBySeqDesc(matchId);
        if (lastBall.isEmpty()) {
            return new SimulatorState();
        }
        List<Ball> inningsBalls = ballRepository.findByMatchIdAndInningsOrderBySeqAsc(
                matchId, lastBall.get().getInnings());
        return SimulatorState.fromInningsBalls(inningsBalls, oversPerInnings);
    }

    /**
     * Weighted outcomes:
     * dot 35%, one 25%, two 8%, three 2%, four 12%, six 6%, wicket 5%, wide 4%, no-ball 3%.
     */
    private Outcome pickOutcome() {
        int r = random.nextInt(100);
        if (r < 35) return new Outcome(0, ExtraType.NONE, 0, true, false, null);
        if (r < 60) return new Outcome(1, ExtraType.NONE, 0, true, false, null);
        if (r < 68) return new Outcome(2, ExtraType.NONE, 0, true, false, null);
        if (r < 70) return new Outcome(3, ExtraType.NONE, 0, true, false, null);
        if (r < 82) return new Outcome(4, ExtraType.NONE, 0, true, false, null);
        if (r < 88) return new Outcome(6, ExtraType.NONE, 0, true, false, null);
        if (r < 93) {
            String dismissal = DISMISSALS[random.nextInt(DISMISSALS.length)];
            return new Outcome(0, ExtraType.NONE, 0, true, true, dismissal);
        }
        if (r < 97) return new Outcome(0, ExtraType.WIDE, 1, false, false, null);
        return new Outcome(0, ExtraType.NOBALL, 1, false, false, null);
    }

    private record Outcome(
            int runsBat,
            ExtraType extraType,
            int extraRuns,
            boolean legal,
            boolean wicket,
            String dismissal
    ) {}
}
