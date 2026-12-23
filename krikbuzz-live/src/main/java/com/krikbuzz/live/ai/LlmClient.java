package com.krikbuzz.live.ai;

import java.time.Duration;

public interface LlmClient {

    String complete(String system, String user, Duration timeout);

    default String complete(String system, String user, Duration timeout, double temperature) {
        return complete(system, user, timeout);
    }

    default boolean isConfigured() {
        return false;
    }
}
