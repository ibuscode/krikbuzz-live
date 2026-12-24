import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import Predictions from "../components/Predictions";

const mockAuth = { token: null, user: null };
vi.mock("../context/AuthContext", () => ({
  useAuth: () => mockAuth,
}));

const mockApi = vi.fn();
vi.mock("../api/client", () => ({
  api: (...args) => mockApi(...args),
}));

const lastBall = { seq: 12, innings: 1, over: 2, ball: 6 };

function renderPredictions() {
  return render(
    <MemoryRouter>
      <Predictions matchId="demo" last={lastBall} />
    </MemoryRouter>
  );
}

describe("Predictions", () => {
  beforeEach(() => {
    mockAuth.token = null;
    mockApi.mockReset();
  });

  it("shows login prompt when logged out", () => {
    renderPredictions();
    expect(screen.getByRole("link", { name: /log in to predict/i })).toBeInTheDocument();
  });

  it("disables buttons after a successful pick", async () => {
    mockAuth.token = "jwt";
    mockApi.mockResolvedValueOnce({ id: 1 });
    renderPredictions();

    const btn = screen.getByRole("button", { name: /6-10/i });
    await userEvent.click(btn);

    await waitFor(() => {
      expect(btn).toHaveAttribute("aria-pressed", "true");
      expect(btn).toBeDisabled();
    });
    expect(mockApi).toHaveBeenCalledWith("/matches/demo/predictions", {
      method: "POST",
      token: "jwt",
      body: { innings: 1, over: 3, bucket: "6-10" },
    });
  });

  it("shows friendly message on 409 conflict", async () => {
    mockAuth.token = "jwt";
    const err = new Error("conflict");
    err.status = 409;
    mockApi.mockRejectedValueOnce(err);
    renderPredictions();

    await userEvent.click(screen.getByRole("button", { name: /11\+/i }));

    expect(await screen.findByRole("alert")).toHaveTextContent(
      /already started, or you already predicted it/i
    );
  });
});
