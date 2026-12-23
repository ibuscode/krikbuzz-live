package com.krikbuzz.live.prediction;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class LeaderboardService {

    private final PredictionRepository predictionRepository;

    public LeaderboardService(PredictionRepository predictionRepository) {
        this.predictionRepository = predictionRepository;
    }

    /**
     * Ranked by total points descending. Ties broken alphabetically by fan name (ascending).
     */
    @Transactional(readOnly = true)
    public List<LeaderboardEntry> getLeaderboard(String matchId) {
        List<Object[]> rows = predictionRepository.findLeaderboardRows(matchId);
        List<LeaderboardEntry> entries = new ArrayList<>(rows.size());
        int rank = 1;
        for (Object[] row : rows) {
            Long userId = ((Number) row[0]).longValue();
            String name = (String) row[1];
            long points = ((Number) row[2]).longValue();
            entries.add(new LeaderboardEntry(rank++, userId, name, points));
        }
        return entries;
    }
}
