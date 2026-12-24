import { API_BASE } from "../config";

let onUnauthorized = null;

export function setUnauthorizedHandler(handler) {
  onUnauthorized = handler;
}

export async function api(path, { method = "GET", body, token, signal } = {}) {
  const res = await fetch(`${API_BASE}/api${path}`, {
    method,
    signal,
    headers: {
      ...(body !== undefined ? { "Content-Type": "application/json" } : {}),
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
    body: body !== undefined ? JSON.stringify(body) : undefined,
  });

  const raw = await res.text();
  let data = null;
  if (raw) {
    try {
      data = JSON.parse(raw);
    } catch {
      data = null;
    }
  }

  if (!res.ok) {
    if (res.status === 401 && token && typeof onUnauthorized === "function") {
      onUnauthorized();
    }
    const textMessage = !data && raw && raw.length < 200 ? raw.trim() : "";
    const err = new Error(data?.message || textMessage || res.statusText || "Request failed");
    err.status = res.status;
    err.retryAfter = Number(res.headers.get("Retry-After")) || null;
    err.data = data;
    throw err;
  }

  return data;
}
