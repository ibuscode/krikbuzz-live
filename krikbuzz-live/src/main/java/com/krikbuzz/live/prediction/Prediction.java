package com.krikbuzz.live.prediction;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "predictions", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"user_id", "match_id", "innings", "over_no"})
})
@Getter
@Setter
@NoArgsConstructor
public class Prediction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "match_id", nullable = false, length = 50)
    private String matchId;

    @Column(nullable = false)
    private int innings;

    @Column(name = "over_no", nullable = false)
    private int overNo;

    @Column(nullable = false, length = 5)
    private String bucket;

    @Column
    private Integer points;

    @Column(nullable = false)
    private boolean scored = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public Prediction(Long userId, String matchId, int innings, int overNo, String bucket) {
        this.userId = userId;
        this.matchId = matchId;
        this.innings = innings;
        this.overNo = overNo;
        this.bucket = bucket;
        this.scored = false;
        this.createdAt = Instant.now();
    }
}
