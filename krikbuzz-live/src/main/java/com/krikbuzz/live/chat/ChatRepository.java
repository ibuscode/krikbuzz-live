package com.krikbuzz.live.chat;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ChatRepository extends JpaRepository<ChatMessage, Long> {

    @Query("""
            select c.id, c.matchId, c.userId, u.name, c.text, c.createdAt
            from ChatMessage c
            join User u on u.id = c.userId
            where c.matchId = :matchId
            order by c.id desc
            """)
    List<Object[]> findRecentByMatchId(@Param("matchId") String matchId, Pageable pageable);
}
