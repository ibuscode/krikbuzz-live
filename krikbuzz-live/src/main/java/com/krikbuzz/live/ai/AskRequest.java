package com.krikbuzz.live.ai;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AskRequest(
        @NotBlank(message = "question must not be blank")
        @Size(max = 300, message = "question must be at most 300 characters")
        String question
) {
}
