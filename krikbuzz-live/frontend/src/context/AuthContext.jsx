import { createContext, useContext, useState, useCallback, useEffect } from "react";
import { api, setUnauthorizedHandler } from "../api/client";

const STORAGE_KEY = "kb_auth";
const AuthCtx = createContext(null);

export function useAuth() {
  return useContext(AuthCtx);
}

function loadAuth() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) return { token: null, user: null };
    const parsed = JSON.parse(raw);
    if (parsed && typeof parsed.token === "string") {
      return { token: parsed.token, user: parsed.user ?? null };
    }
  } catch {
    // Ignore invalid storage contents
  }
  return { token: null, user: null };
}

export function AuthProvider({ children }) {
  const [auth, setAuth] = useState(loadAuth);

  const save = useCallback((nextAuth) => {
    const normalized = { token: nextAuth?.token ?? null, user: nextAuth?.user ?? null };
    setAuth(normalized);
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(normalized));
    } catch {
      // Storage may be unavailable in private browsing
    }
    return normalized;
  }, []);

  const logout = useCallback(() => {
    setAuth({ token: null, user: null });
    try {
      localStorage.removeItem(STORAGE_KEY);
    } catch {
      // Ignore storage errors
    }
  }, []);

  useEffect(() => {
    setUnauthorizedHandler(logout);
    return () => setUnauthorizedHandler(null);
  }, [logout]);

  const login = useCallback(
    async (email, password) => {
      const data = await api("/auth/login", { method: "POST", body: { email, password } });
      return save(data);
    },
    [save]
  );

  const signup = useCallback(
    async (email, password, name) => {
      const data = await api("/auth/signup", { method: "POST", body: { email, password, name } });
      return save(data);
    },
    [save]
  );

  const isAdmin = auth.user?.role === "ADMIN";

  return (
    <AuthCtx.Provider value={{ ...auth, login, signup, logout, isAdmin }}>
      {children}
    </AuthCtx.Provider>
  );
}
