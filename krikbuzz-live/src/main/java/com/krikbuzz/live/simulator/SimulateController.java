package com.krikbuzz.live.simulator;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/matches")
public class SimulateController {

    private final BallSimulator ballSimulator;

    public SimulateController(BallSimulator ballSimulator) {
        this.ballSimulator = ballSimulator;
    }

    @PostMapping("/{id}/simulate")
    public Map<String, Object> simulate(
            @PathVariable String id,
            @Valid @RequestBody SimulateRequest request
    ) {
        int lastSeq = ballSimulator.simulateBalls(id, request.balls());
        return Map.of(
                "matchId", id,
                "generated", request.balls(),
                "lastSeq", lastSeq
        );
    }
}
