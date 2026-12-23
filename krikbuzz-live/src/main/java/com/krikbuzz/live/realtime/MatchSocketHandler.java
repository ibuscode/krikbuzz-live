package com.krikbuzz.live.realtime;

import com.krikbuzz.live.ball.Ball;
import com.krikbuzz.live.ball.BallController;
import com.krikbuzz.live.ball.BallDto;
import com.krikbuzz.live.ball.BallRepository;
import com.krikbuzz.live.ball.ScoreDto;
import com.krikbuzz.live.ball.ScoreboardService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class MatchSocketHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(MatchSocketHandler.class);
    private static final int SEND_TIME_LIMIT_MS = 5_000;
    private static final int BUFFER_SIZE_LIMIT_BYTES = 512 * 1024;

    private final SessionRegistry sessionRegistry;
    private final BallRepository ballRepository;
    private final ScoreboardService scoreboardService;
    private final BallBroadcaster broadcaster;
    private final Map<String, ClientSession> bySessionId = new ConcurrentHashMap<>();

    public MatchSocketHandler(
            SessionRegistry sessionRegistry,
            BallRepository ballRepository,
            ScoreboardService scoreboardService,
            BallBroadcaster broadcaster
    ) {
        this.sessionRegistry = sessionRegistry;
        this.ballRepository = ballRepository;
        this.scoreboardService = scoreboardService;
        this.broadcaster = broadcaster;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession rawSession) throws Exception {
        URI uri = rawSession.getUri();
        if (uri == null) {
            rawSession.close(CloseStatus.POLICY_VIOLATION.withReason("Missing connection URI"));
            return;
        }
        MultiValueMap<String, String> params = UriComponentsBuilder.fromUri(uri).build().getQueryParams();
        String matchId = params.getFirst("matchId");
        if (matchId == null || matchId.isBlank()) {
            rawSession.close(CloseStatus.POLICY_VIOLATION.withReason("matchId query parameter is required"));
            return;
        }
        int since = BallController.parseSince(params.getFirst("since"));

        WebSocketSession safeSession = new ConcurrentWebSocketSessionDecorator(
                rawSession, SEND_TIME_LIMIT_MS, BUFFER_SIZE_LIMIT_BYTES);
        ClientSession client = new ClientSession(matchId.trim(), safeSession, since);

        // 1. Register FIRST so no live ball committed during DB read can be missed.
        bySessionId.put(rawSession.getId(), client);
        sessionRegistry.add(client.getMatchId(), client);

        try {
            // 2. Read backlog from Postgres (with accurate cumulative score snapshots).
            List<Ball> allBalls = ballRepository.findByMatchIdOrderBySeqAsc(client.getMatchId());
            Map<Integer, ScoreDto> scoresBySeq = scoreboardService.computeScoresBySeq(allBalls);
            List<BallDto> backlog = allBalls.stream()
                    .filter(b -> b.getSeq() > since)
                    .map(b -> BallDto.from(b, scoresBySeq.getOrDefault(b.getSeq(), ScoreDto.empty())))
                    .toList();

            // 3-5. Send backlog in order, drain buffered live balls, switch to live mode.
            synchronized (client.getLock()) {
                for (BallDto ball : backlog) {
                    if (ball.seq() > client.getLastSent()) {
                        client.sendText(broadcaster.toJson(ball));
                        client.setLastSent(ball.seq());
                    }
                }
                client.getBuffer().sort(Comparator.comparingInt(BallDto::seq));
                for (BallDto buffered : client.getBuffer()) {
                    if (buffered.seq() > client.getLastSent()) {
                        client.sendText(broadcaster.toJson(buffered));
                        client.setLastSent(buffered.seq());
                    }
                }
                client.getBuffer().clear();
                client.setReplaying(false);
            }
        } catch (Exception ex) {
            log.warn("Replay failed for session={} matchId={}: {}", rawSession.getId(), matchId, ex.getMessage());
            cleanup(rawSession.getId());
            if (safeSession.isOpen()) {
                safeSession.close(CloseStatus.SERVER_ERROR);
            }
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        cleanup(session.getId());
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        log.debug("WebSocket transport error for session={}: {}", session.getId(), exception.getMessage());
        cleanup(session.getId());
    }

    private void cleanup(String sessionId) {
        ClientSession removed = bySessionId.remove(sessionId);
        if (removed != null) {
            sessionRegistry.remove(removed.getMatchId(), removed);
        }
    }
}
