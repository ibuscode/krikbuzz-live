package com.krikbuzz.live.realtime;

import com.krikbuzz.live.ball.BallDto;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class ClientSession {

    private final String matchId;
    private final WebSocketSession session;
    private final Object lock = new Object();

    private int lastSent;
    private boolean replaying;
    private final List<BallDto> buffer = new ArrayList<>();

    public ClientSession(String matchId, WebSocketSession session, int initialSince) {
        this.matchId = matchId;
        this.session = session;
        this.lastSent = initialSince;
        this.replaying = true;
    }

    public String getId() {
        return session.getId();
    }

    public String getMatchId() {
        return matchId;
    }

    public WebSocketSession getSession() {
        return session;
    }

    public Object getLock() {
        return lock;
    }

    public int getLastSent() {
        return lastSent;
    }

    public void setLastSent(int lastSent) {
        this.lastSent = lastSent;
    }

    public boolean isReplaying() {
        return replaying;
    }

    public void setReplaying(boolean replaying) {
        this.replaying = replaying;
    }

    public List<BallDto> getBuffer() {
        return buffer;
    }

    public boolean isOpen() {
        return session.isOpen();
    }

    public void sendText(String json) throws IOException {
        if (session.isOpen()) {
            session.sendMessage(new TextMessage(json));
        }
    }
}
