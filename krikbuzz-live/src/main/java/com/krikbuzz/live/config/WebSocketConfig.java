package com.krikbuzz.live.config;

import com.krikbuzz.live.realtime.MatchSocketHandler;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final MatchSocketHandler matchSocketHandler;

    public WebSocketConfig(MatchSocketHandler matchSocketHandler) {
        this.matchSocketHandler = matchSocketHandler;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(matchSocketHandler, "/ws").setAllowedOriginPatterns("*");
    }
}
