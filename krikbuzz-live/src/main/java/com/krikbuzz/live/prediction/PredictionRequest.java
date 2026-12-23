package com.krikbuzz.live.prediction;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record PredictionRequest(
        @Min(value = 1, message = "innings must be at least 1")
        int innings,

        @Min(value = 1, message = "over must be at least 1")
        int over,

        @NotBlank(message = "bucket is required")
        String bucket
) {
}
