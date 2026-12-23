package com.krikbuzz.live.ai;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ModerationServiceTest {

    @Test
    void blocklistRejectsEvenWhenLlmIsNotConfigured() {
        LlmClient llm = mock(LlmClient.class);
        when(llm.isConfigured()).thenReturn(false);

        ModerationService service = new ModerationService(llm, new ObjectMapper(), 2000);
        ModerationResult result = service.check("you are an idiot");
        assertThat(result.allowed()).isFalse();
        verify(llm, never()).complete(anyString(), anyString(), any(Duration.class), anyDouble());
    }

    @Test
    void failsOpenWhenLlmThrowsOnNonBlocklistedText() {
        LlmClient llm = mock(LlmClient.class);
        when(llm.isConfigured()).thenReturn(true);
        when(llm.complete(anyString(), anyString(), any(Duration.class), anyDouble()))
                .thenThrow(new RuntimeException("LLM timeout"));

        ModerationService service = new ModerationService(llm, new ObjectMapper(), 2000);
        ModerationResult result = service.check("What a classic cover drive!");
        assertThat(result.allowed()).isTrue();
    }

    @Test
    void respectsLlmJsonBlockDecision() {
        LlmClient llm = mock(LlmClient.class);
        when(llm.isConfigured()).thenReturn(true);
        when(llm.complete(anyString(), anyString(), any(Duration.class), anyDouble()))
                .thenReturn("{\"allowed\": false, \"reason\": \"harassment\"}");

        ModerationService service = new ModerationService(llm, new ObjectMapper(), 2000);
        ModerationResult result = service.check("subtle harassment message");
        assertThat(result.allowed()).isFalse();
        assertThat(result.reason()).isEqualTo("harassment");
    }
}
