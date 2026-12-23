package com.krikbuzz.live.ball;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BallRepository extends JpaRepository<Ball, Long> {

    List<Ball> findByMatchIdAndSeqGreaterThanOrderBySeqAsc(String matchId, int seq);

    List<Ball> findByMatchIdAndInningsAndOverNo(String matchId, int innings, int overNo);

    List<Ball> findByMatchIdAndInningsOrderBySeqAsc(String matchId, int innings);

    List<Ball> findByMatchIdOrderBySeqAsc(String matchId);

    Optional<Ball> findTopByMatchIdOrderBySeqDesc(String matchId);

    Optional<Ball> findTopByMatchIdAndInningsOrderBySeqDesc(String matchId, int innings);

    boolean existsByMatchIdAndInningsAndOverNo(String matchId, int innings, int overNo);

    List<Ball> findTop6ByMatchIdOrderBySeqDesc(String matchId);
}
