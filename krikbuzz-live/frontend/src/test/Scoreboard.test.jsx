import { describe, it, expect } from "vitest";
import { render, screen } from "@testing-library/react";
import Scoreboard from "../components/Scoreboard";

describe("Scoreboard", () => {
  it("renders a skeleton when score is null", () => {
    render(<Scoreboard score={null} status="connecting" recent={[]} />);
    expect(screen.getByLabelText("Loading score")).toBeInTheDocument();
  });

  it("renders overs and run rate formatted to two decimals", () => {
    render(
      <Scoreboard
        match={{ teamA: "Chennai Kings", teamB: "Mumbai Strikers", battingTeam: "Chennai Kings", bowlingTeam: "Mumbai Strikers", innings: 1 }}
        score={{ runs: 42, wickets: 2, overs: "4.3", runRate: 9.33333 }}
        status="live"
        recent={[
          { seq: 1, runs: 4, runsBat: 4, extraType: "NONE", extraRuns: 0, wicket: false },
          { seq: 2, runs: 0, runsBat: 0, extraType: "NONE", extraRuns: 0, wicket: true, dismissal: "bowled" },
        ]}
      />
    );

    expect(screen.getByText("42/2")).toBeInTheDocument();
    expect(screen.getByText(/Overs 4\.3/)).toBeInTheDocument();
    expect(screen.getByText(/Run rate 9\.33/)).toBeInTheDocument();
    expect(screen.getByText("Live")).toBeInTheDocument();
    expect(screen.getByText("4")).toBeInTheDocument();
    expect(screen.getByText("W")).toBeInTheDocument();
  });
});
