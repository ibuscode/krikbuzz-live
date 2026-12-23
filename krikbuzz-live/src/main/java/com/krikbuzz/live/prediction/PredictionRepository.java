package com.krikbuzz.live.prediction;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PredictionRepository extends JpaRepository<Prediction, Long> {

    List<Prediction> findByMatchIdAndInningsAndOverNoAndScoredFalse(String matchId, int innings, int overNo);

    boolean existsByUserIdAndMatchIdAndInningsAndOverNo(Long userId, String matchId, int innings, int overNo);

    @Query("""
            select p.userId, u.name, sum(coalesce(p.points, 0)), min(p.createdAt)
            from Prediction p
            join User u on u.id = p.userId
            where p.matchId = :matchId and p.scored = true
            group by p.userId, u.name
            order by sum(coalesce(p.points, 0)) desc, u.name asc
            """)
    List<Object[]> findLeaderboardRows(@Param("matchId") String matchId);
}
