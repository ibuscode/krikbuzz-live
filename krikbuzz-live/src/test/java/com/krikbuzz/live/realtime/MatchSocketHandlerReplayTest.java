package com.krikbuzz.live.realtime;

import com.krikbuzz.live.ball.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class MatchSocketHandlerReplayTest {

    @Test
    void replayDeliversMissedBallsInOrderThenBufferedLiveBallWithNoDuplicates() throws Exception {
        ObjectMapper objectMapper = new ObjectMapper();
        SessionRegistry registry = new SessionRegistry();
        BallRepository ballRepo = mock(BallRepository.class);
        ScoreboardService scoreboard = new ScoreboardService(ballRepo);
        BallBroadcaster broadcaster = new BallBroadcaster(registry, objectMapper);
        MatchSocketHandler handler = new MatchSocketHandler(registry, ballRepo, scoreboard, broadcaster);

        List<Integer> receivedSeqs = new CopyOnWriteArrayList<>();
        WebSocketSession session = mock(WebSocketSession.class);
        when(session.getId()).thenReturn("sess-1");
        when(session.getUri()).thenReturn(URI.create("ws://localhost:8080/ws?matchId=demo&since=1"));
        when(session.isOpen()).thenReturn(true);
        doAnswer(inv -> {
            TextMessage msg = inv.getArgument(0);
            JsonNode node = objectMapper.readTree(msg.getPayload());
            if ("ball".equals(node.path("type").asString())) {
                receivedSeqs.add(node.path("seq").asInt());
            }
            return null;
        }).when(session).sendMessage(any(TextMessage.class));

        Ball b1 = Ball.from("demo", 1, new BallDraft(1, 1, 1, "A", "B", 1, ExtraType.NONE, 0, true, false, null));
        Ball b2 = Ball.from("demo", 2, new BallDraft(1, 1, 2, "A", "B", 4, ExtraType.NONE, 0, true, false, null));
        Ball b3 = Ball.from("demo", 3, new BallDraft(1, 1, 3, "A", "B", 0, ExtraType.NONE, 0, true, false, null));
        Ball b4 = Ball.from("demo", 4, new BallDraft(1, 1, 4, "A", "B", 6, ExtraType.NONE, 0, true, false, null));

        // Simulate a live ball (seq 3 duplicate + seq 4 new) arriving while DB read is running.
        when(ballRepo.findByMatchIdOrderBySeqAsc("demo")).thenAnswer(inv -> {
            for (ClientSession c : registry.getClients("demo")) {
                synchronized (c.getLock()) {
                    assertThat(c.isReplaying()).isTrue();
                    c.getBuffer().add(BallDto.from(b3, new ScoreDto(5, 0, "0.3", 10.0)));
                    c.getBuffer().add(BallDto.from(b4, new ScoreDto(11, 0, "0.4", 16.5)));
                }
            }
            return new ArrayList<>(List.of(b1, b2, b3));
        });

        handler.afterConnectionEstablished(session);

        assertThat(receivedSeqs).containsExactly(2, 3, 4);
        assertThat(registry.getClients("demo")).hasSize(1);
        ClientSession registered = registry.getClients("demo").iterator().next();
        assertThat(registered.isReplaying()).isFalse();
        assertThat(registered.getLastSent()).isEqualTo(4);
    }
}
