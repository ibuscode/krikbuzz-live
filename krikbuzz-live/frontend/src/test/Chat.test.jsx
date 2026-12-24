import { describe, it, expect, vi, beforeEach } from "vitest";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router-dom";
import Chat from "../components/Chat";

const mockAuth = { token: "jwt", user: { id: 1, name: "Asha" } };
vi.mock("../context/AuthContext", () => ({
  useAuth: () => mockAuth,
}));

const mockApi = vi.fn();
vi.mock("../api/client", () => ({
  api: (...args) => mockApi(...args),
}));

function renderChat() {
  return render(
    <MemoryRouter>
      <Chat matchId="demo" messages={[]} loaded={true} />
    </MemoryRouter>
  );
}

describe("Chat", () => {
  beforeEach(() => {
    mockApi.mockReset();
  });

  it("disables send and shows countdown on 429 rate limit", async () => {
    const err = new Error("Too many requests");
    err.status = 429;
    err.retryAfter = 7;
    mockApi.mockRejectedValueOnce(err);

    renderChat();
    const input = screen.getByLabelText("Chat message");
    await userEvent.type(input, "Go team!");
    await userEvent.click(screen.getByRole("button", { name: "Send" }));

    expect(await screen.findByRole("status")).toHaveTextContent(/slow down, you can send again in 7 s/i);
    expect(screen.getByRole("button", { name: /wait 7s/i })).toBeDisabled();
  });

  it("shows blocked notice and keeps text on 422 moderation rejection", async () => {
    const err = new Error("Moderated");
    err.status = 422;
    mockApi.mockRejectedValueOnce(err);

    renderChat();
    const input = screen.getByLabelText("Chat message");
    await userEvent.type(input, "bad word");
    await userEvent.click(screen.getByRole("button", { name: "Send" }));

    expect(await screen.findByRole("alert")).toHaveTextContent(/blocked by moderation/i);
    expect(input).toHaveValue("bad word");
  });
});
