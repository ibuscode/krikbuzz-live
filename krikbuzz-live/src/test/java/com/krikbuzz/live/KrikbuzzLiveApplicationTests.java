package com.krikbuzz.live;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@TestPropertySource(properties = {"app.simulator.enabled=false"})
@EnabledIfEnvironmentVariable(named = "RUN_DB_TESTS", matches = "true")
class KrikbuzzLiveApplicationTests {

    @Test
    void contextLoads() {
    }
}
