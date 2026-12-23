package com.krikbuzz.live.match;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "matches")
@Getter
@Setter
@NoArgsConstructor
public class Match {

    @Id
    @Column(length = 50)
    private String id;

    @Column(name = "team_a", nullable = false, length = 60)
    private String teamA;

    @Column(name = "team_b", nullable = false, length = 60)
    private String teamB;

    @Column(nullable = false, length = 20)
    private String status = "LIVE";

    @Column(name = "last_seq", nullable = false)
    private int lastSeq = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public Match(String id, String teamA, String teamB) {
        this.id = id;
        this.teamA = teamA;
        this.teamB = teamB;
        this.status = "LIVE";
        this.lastSeq = 0;
        this.createdAt = Instant.now();
    }
}
