package com.krikbuzz.live.ball;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "balls", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"match_id", "seq"})
})
@Getter
@Setter
@NoArgsConstructor
public class Ball {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "match_id", nullable = false, length = 50)
    private String matchId;

    @Column(nullable = false)
    private int seq;

    @Column(nullable = false)
    private int innings;

    @Column(name = "over_no", nullable = false)
    private int overNo;

    @Column(name = "ball_no", nullable = false)
    private int ballNo;

    @Column(nullable = false, length = 60)
    private String batter;

    @Column(nullable = false, length = 60)
    private String bowler;

    @Column(name = "runs_bat", nullable = false)
    private int runsBat = 0;

    @Enumerated(EnumType.STRING)
    @Column(name = "extra_type", nullable = false, length = 10)
    private ExtraType extraType = ExtraType.NONE;

    @Column(name = "extra_runs", nullable = false)
    private int extraRuns = 0;

    @Column(name = "is_legal", nullable = false)
    private boolean legal;

    @Column(name = "is_wicket", nullable = false)
    private boolean wicket = false;

    @Column(length = 30)
    private String dismissal;

    @Column(columnDefinition = "TEXT")
    private String commentary;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public static Ball from(String matchId, int seq, BallDraft d) {
        Ball b = new Ball();
        b.matchId = matchId;
        b.seq = seq;
        b.innings = d.innings();
        b.overNo = d.overNo();
        b.ballNo = d.ballNo();
        b.batter = d.batter();
        b.bowler = d.bowler();
        b.runsBat = d.runsBat();
        b.extraType = d.extraType();
        b.extraRuns = d.extraRuns();
        b.legal = d.legal();
        b.wicket = d.wicket();
        b.dismissal = d.dismissal();
        b.createdAt = Instant.now();
        return b;
    }

    public int totalRuns() {
        return runsBat + extraRuns;
    }
}
