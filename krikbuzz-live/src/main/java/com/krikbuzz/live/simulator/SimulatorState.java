package com.krikbuzz.live.simulator;

import com.krikbuzz.live.ball.Ball;

import java.util.List;

public class SimulatorState {

    public static final List<String> TEAM_A_BATTERS = List.of(
            "R. Gaikwad", "D. Conway", "A. Rahane", "S. Dube", "R. Jadeja",
            "M. Dhoni", "S. Thakur", "D. Chahar", "M. Santner", "T. Deshpande", "M. Pathirana"
    );
    public static final List<String> TEAM_A_BOWLERS = List.of(
            "D. Chahar", "T. Deshpande", "R. Jadeja", "M. Santner", "M. Pathirana"
    );

    public static final List<String> TEAM_B_BATTERS = List.of(
            "R. Sharma", "I. Kishan", "S. Yadav", "T. Varma", "H. Pandya",
            "T. David", "N. Wadhera", "G. Coetzee", "P. Chawla", "J. Bumrah", "N. Thushara"
    );
    public static final List<String> TEAM_B_BOWLERS = List.of(
            "J. Bumrah", "G. Coetzee", "H. Pandya", "P. Chawla", "N. Thushara"
    );

    private int innings = 1;
    private int overNo = 1;
    private int legalBallsInOver = 0;
    private int wickets = 0;
    private int strikerIdx = 0;
    private int nonStrikerIdx = 1;
    private int nextBatterIdx = 2;
    private int bowlerIdx = 0;

    public static SimulatorState fromInningsBalls(List<Ball> lastInningsBalls, int oversPerInnings) {
        SimulatorState state = new SimulatorState();
        if (lastInningsBalls.isEmpty()) {
            return state;
        }
        Ball last = lastInningsBalls.getLast();
        state.innings = last.getInnings();

        int legalBalls = 0;
        int wkts = 0;
        for (Ball b : lastInningsBalls) {
            if (b.isLegal()) {
                legalBalls++;
            }
            if (b.isWicket()) {
                wkts++;
            }
        }
        state.wickets = wkts;
        state.nextBatterIdx = Math.min(10, 2 + wkts);
        state.strikerIdx = Math.min(10, wkts);
        state.nonStrikerIdx = Math.min(10, state.strikerIdx == 0 ? 1 : state.strikerIdx - 1);

        int completedOvers = legalBalls / 6;
        int ballsIntoOver = legalBalls % 6;

        if (completedOvers >= oversPerInnings || wkts >= 10) {
            state.startNextInnings();
        } else {
            state.overNo = completedOvers + 1;
            state.legalBallsInOver = ballsIntoOver;
            state.bowlerIdx = completedOvers % 5;
        }
        return state;
    }

    public int getInnings() {
        return innings;
    }

    public int getOverNo() {
        return overNo;
    }

    public int getLegalBallsInOver() {
        return legalBallsInOver;
    }

    public int getWickets() {
        return wickets;
    }

    public String currentBatter() {
        List<String> battingSquad = (innings % 2 == 1) ? TEAM_A_BATTERS : TEAM_B_BATTERS;
        return battingSquad.get(Math.min(strikerIdx, battingSquad.size() - 1));
    }

    public String currentBowler() {
        List<String> bowlingSquad = (innings % 2 == 1) ? TEAM_B_BOWLERS : TEAM_A_BOWLERS;
        return bowlingSquad.get(bowlerIdx % bowlingSquad.size());
    }

    public void advance(boolean legal, boolean wicket, int runsForRotation, int oversPerInnings) {
        if (legal) {
            legalBallsInOver++;
        }
        if (wicket && legal) {
            wickets++;
            if (nextBatterIdx < 11) {
                strikerIdx = nextBatterIdx++;
            }
        } else if (runsForRotation % 2 == 1) {
            swapStrike();
        }

        if (wickets >= 10) {
            startNextInnings();
            return;
        }

        if (legal && legalBallsInOver >= 6) {
            if (overNo >= oversPerInnings) {
                startNextInnings();
            } else {
                overNo++;
                legalBallsInOver = 0;
                bowlerIdx = (bowlerIdx + 1) % 5;
                swapStrike();
            }
        }
    }

    private void swapStrike() {
        int tmp = strikerIdx;
        strikerIdx = nonStrikerIdx;
        nonStrikerIdx = tmp;
    }

    private void startNextInnings() {
        innings++;
        overNo = 1;
        legalBallsInOver = 0;
        wickets = 0;
        strikerIdx = 0;
        nonStrikerIdx = 1;
        nextBatterIdx = 2;
        bowlerIdx = 0;
    }
}
