package com.krikbuzz.live;

import com.krikbuzz.live.ai.AskController;
import com.krikbuzz.live.ai.AskResponse;
import com.krikbuzz.live.ai.AskService;
import com.krikbuzz.live.auth.AuthController;
import com.krikbuzz.live.auth.AuthService;
import com.krikbuzz.live.auth.JwtAuthFilter;
import com.krikbuzz.live.auth.JwtService;
import com.krikbuzz.live.auth.dto.AuthResponse;
import com.krikbuzz.live.auth.dto.UserDto;
import com.krikbuzz.live.ball.*;
import com.krikbuzz.live.chat.ChatController;
import com.krikbuzz.live.chat.ChatDto;
import com.krikbuzz.live.chat.ChatService;
import com.krikbuzz.live.common.ApiException;
import com.krikbuzz.live.common.GlobalExceptionHandler;
import com.krikbuzz.live.common.HealthController;
import com.krikbuzz.live.config.CorsConfig;
import com.krikbuzz.live.config.SecurityConfig;
import com.krikbuzz.live.match.MatchController;
import com.krikbuzz.live.match.MatchDto;
import com.krikbuzz.live.match.MatchRepository;
import com.krikbuzz.live.prediction.*;
import com.krikbuzz.live.simulator.BallSimulator;
import com.krikbuzz.live.simulator.SimulateController;
import com.krikbuzz.live.user.Role;
import com.krikbuzz.live.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {
        HealthController.class,
        AuthController.class,
        MatchController.class,
        BallController.class,
        SimulateController.class,
        PredictionController.class,
        ChatController.class,
        AskController.class
})
@Import({SecurityConfig.class, CorsConfig.class, JwtAuthFilter.class, JwtService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = {
        "app.jwt.secret=test-secret-key-that-is-definitely-at-least-32-chars-long",
        "app.jwt.expiry-minutes=60"
})
class ApiContractTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean private AuthService authService;
    @MockitoBean private MatchRepository matchRepository;
    @MockitoBean private BallRepository ballRepository;
    @MockitoBean private ScoreboardService scoreboardService;
    @MockitoBean private BallSimulator ballSimulator;
    @MockitoBean private PredictionService predictionService;
    @MockitoBean private LeaderboardService leaderboardService;
    @MockitoBean private ChatService chatService;
    @MockitoBean private AskService askService;

    private String fanToken;
    private String adminToken;

    @BeforeEach
    void setUp() {
        User fan = new User("fan@test.com", "hash", "Fan One", Role.FAN);
        fan.setId(1L);
        User admin = new User("admin@test.com", "hash", "Admin", Role.ADMIN);
        admin.setId(2L);
        fanToken = jwtService.createToken(fan);
        adminToken = jwtService.createToken(admin);
    }

    @Test
    void healthReturnsOk() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));
    }

    @Test
    void signupAndDuplicateConflict() throws Exception {
        UserDto userDto = new UserDto(1L, "fan@test.com", "Fan One", Role.FAN);
        when(authService.signup(any())).thenReturn(new AuthResponse("tok", userDto));

        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"fan@test.com\",\"password\":\"secret123\",\"name\":\"Fan One\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").value("tok"))
                .andExpect(jsonPath("$.user.role").value("FAN"));

        when(authService.signup(any())).thenThrow(new ApiException(HttpStatus.CONFLICT, "Email is already registered"));
        mockMvc.perform(post("/api/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"fan@test.com\",\"password\":\"secret123\",\"name\":\"Fan One\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void loginBadPasswordReturns401() throws Exception {
        when(authService.login(any())).thenThrow(new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"fan@test.com\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void simulateEnforces401ForNoToken403ForFan200ForAdmin() throws Exception {
        when(ballSimulator.simulateBalls("demo", 6)).thenReturn(6);

        mockMvc.perform(post("/api/matches/demo/simulate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"balls\":6}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/matches/demo/simulate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"balls\":6}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/matches/demo/simulate")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"balls\":6}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.generated").value(6))
                .andExpect(jsonPath("$.lastSeq").value(6));
    }

    @Test
    void matchesAndBallsSinceArePublic() throws Exception {
        when(matchRepository.findAll()).thenReturn(List.of());
        mockMvc.perform(get("/api/matches"))
                .andExpect(status().isOk());

        when(matchRepository.existsById("demo")).thenReturn(true);
        Ball b1 = Ball.from("demo", 1, new BallDraft(1, 1, 1, "A", "B", 4, ExtraType.NONE, 0, true, false, null));
        Ball b2 = Ball.from("demo", 2, new BallDraft(1, 1, 2, "A", "B", 1, ExtraType.NONE, 0, true, false, null));
        when(ballRepository.findByMatchIdOrderBySeqAsc("demo")).thenReturn(List.of(b1, b2));
        when(scoreboardService.computeScoresBySeq(anyList())).thenReturn(java.util.Map.of(
                1, new ScoreDto(4, 0, "0.1", 24.0),
                2, new ScoreDto(5, 0, "0.2", 15.0)
        ));

        mockMvc.perform(get("/api/matches/demo/balls?since=1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balls.length()").value(1))
                .andExpect(jsonPath("$.balls[0].seq").value(2))
                .andExpect(jsonPath("$.balls[0].type").value("ball"));
    }

    @Test
    void predictionsRequireAuthAndMapConflicts() throws Exception {
        mockMvc.perform(post("/api/matches/demo/predictions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"innings\":1,\"over\":2,\"bucket\":\"6-10\"}"))
                .andExpect(status().isUnauthorized());

        when(predictionService.placePrediction(eq(1L), eq("demo"), any()))
                .thenReturn(new PredictionDto(10L, 1L, "demo", 1, 2, "6-10", null, false, Instant.now()));

        mockMvc.perform(post("/api/matches/demo/predictions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"innings\":1,\"over\":2,\"bucket\":\"6-10\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bucket").value("6-10"));

        when(predictionService.placePrediction(eq(1L), eq("demo"), any()))
                .thenThrow(new ApiException(HttpStatus.CONFLICT, "Duplicate prediction"));

        mockMvc.perform(post("/api/matches/demo/predictions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"innings\":1,\"over\":2,\"bucket\":\"6-10\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void leaderboardIsPublic() throws Exception {
        when(matchRepository.existsById("demo")).thenReturn(true);
        when(leaderboardService.getLeaderboard("demo")).thenReturn(List.of(
                new LeaderboardEntry(1, 1L, "Fan One", 20L)
        ));

        mockMvc.perform(get("/api/matches/demo/leaderboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].rank").value(1))
                .andExpect(jsonPath("$[0].points").value(20));
    }

    @Test
    void chatReturns429WithRetryAfterAnd422OnModerationBlock() throws Exception {
        when(chatService.postMessage(eq(1L), eq("demo"), any()))
                .thenReturn(new ChatDto("chat", 1L, "demo", 1L, "Fan One", "Great shot!", Instant.now()));

        mockMvc.perform(post("/api/matches/demo/chat")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"Great shot!\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("chat"));

        when(chatService.postMessage(eq(1L), eq("demo"), any()))
                .thenThrow(new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Rate limit exceeded", 5L));

        mockMvc.perform(post("/api/matches/demo/chat")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"spam\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string(HttpHeaders.RETRY_AFTER, "5"));

        when(chatService.postMessage(eq(1L), eq("demo"), any()))
                .thenThrow(new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "Blocked by moderation"));

        mockMvc.perform(post("/api/matches/demo/chat")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"abuse\"}"))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void askRequiresAuthAndReturnsAnswer() throws Exception {
        mockMvc.perform(post("/api/matches/demo/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"What is the score?\"}"))
                .andExpect(status().isUnauthorized());

        when(askService.ask("demo", "What is the score?"))
                .thenReturn(new AskResponse("In innings 1, the score is 42/2 in 4.3 overs (run rate 9.33)."));

        mockMvc.perform(post("/api/matches/demo/ask")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"What is the score?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("In innings 1, the score is 42/2 in 4.3 overs (run rate 9.33)."));
    }
}
