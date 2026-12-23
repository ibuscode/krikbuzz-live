package com.krikbuzz.live.simulator;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record SimulateRequest(
        @Min(value = 1, message = "balls must be at least 1")
        @Max(value = 60, message = "balls must be at most 60")
        int balls
) {
}
