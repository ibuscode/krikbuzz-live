package com.krikbuzz.live.prediction;

import java.util.List;

public record LeaderboardMessage(
        String type,
        String matchId,
        int innings,
        int over,
        List<LeaderboardEntry> entries
) {
    public static LeaderboardMessage of(String matchId, int innings, int over, List<LeaderboardEntry> entries) {
        return new LeaderboardMessage("leaderboard", matchId, innings, over, entries);
    }
}
