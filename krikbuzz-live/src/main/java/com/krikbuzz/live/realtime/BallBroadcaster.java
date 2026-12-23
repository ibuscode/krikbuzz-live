package com.krikbuzz.live.realtime;

import com.krikbuzz.live.ball.BallDto;
import com.krikbuzz.live.ball.BallSaved;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.ObjectMapper;

import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Component
public class BallBroadcaster {

    private static final Logger log = LoggerFactory.getLogger(BallBroadcaster.class);
    private static final String PING_JSON = "{\"type\":\"ping\"}";

    private final SessionRegistry sessionRegistry;
    private final ObjectMapper objectMapper;
    private final ExecutorService virtualExecutor = Executors.newVirtualThreadPerTaskExecutor();

    public BallBroadcaster(SessionRegistry sessionRegistry, ObjectMapper objectMapper) {
        this.sessionRegistry = sessionRegistry;
        this.objectMapper = objectMapper;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onBallSaved(BallSaved event) {
        BallDto dto = BallDto.from(event.ball(), event.score());
        broadcastBall(dto);
    }

    public void broadcastBall(BallDto ball) {
        Set<ClientSession> clients = sessionRegistry.getClients(ball.matchId());
        if (clients.isEmpty()) {
            return;
        }
        String json = toJson(ball);
        for (ClientSession client : clients) {
            virtualExecutor.submit(() -> deliverBall(client, ball, json));
        }
    }

    private void deliverBall(ClientSession client, BallDto ball, String json) {
        try {
            synchronized (client.getLock()) {
                if (client.isReplaying()) {
                    client.getBuffer().add(ball);
                    return;
                }
                if (ball.seq() > client.getLastSent()) {
                    client.sendText(json);
                    client.setLastSent(ball.seq());
                }
            }
        } catch (Exception ex) {
            log.debug("Closing broken WebSocket client={} err={}", client.getId(), ex.getMessage());
            sessionRegistry.remove(client.getMatchId(), client);
        }
    }

    public void broadcastEvent(String matchId, Object payload) {
        Set<ClientSession> clients = sessionRegistry.getClients(matchId);
        if (clients.isEmpty()) {
            return;
        }
        String json = toJson(payload);
        for (ClientSession client : clients) {
            virtualExecutor.submit(() -> {
                try {
                    synchronized (client.getLock()) {
                        client.sendText(json);
                    }
                } catch (Exception ex) {
                    log.debug("Failed sending event to client={}: {}", client.getId(), ex.getMessage());
                    sessionRegistry.remove(matchId, client);
                }
            });
        }
    }

    @Scheduled(fixedRate = 25_000)
    public void pingClients() {
        for (ClientSession client : sessionRegistry.allClients()) {
            virtualExecutor.submit(() -> {
                try {
                    if (!client.isOpen()) {
                        sessionRegistry.remove(client.getMatchId(), client);
                        return;
                    }
                    synchronized (client.getLock()) {
                        client.sendText(PING_JSON);
                    }
                } catch (Exception ex) {
                    sessionRegistry.remove(client.getMatchId(), client);
                }
            });
        }
    }

    public String toJson(Object payload) {
        return objectMapper.writeValueAsString(payload);
    }

    @PreDestroy
    public void shutdown() {
        virtualExecutor.close();
    }
}
