import { createContext, useCallback, useContext, useEffect, useMemo, useState } from "react";
import { authApi } from "../api";
import { clearSession, getToken, storeRole, storeSession } from "../api/client";

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(() => Boolean(getToken()));

  const refreshProfile = useCallback(async () => {
    const profile = await authApi.account();
    storeRole(profile.role);
    setUser(profile);
    return profile;
  }, []);

  useEffect(() => {
    let active = true;

    async function init() {
      if (!getToken()) {
        if (active) setLoading(false);
        return;
      }
      try {
        const profile = await authApi.account();
        if (active) {
          storeRole(profile.role);
          setUser(profile);
        }
      } catch {
        if (active) setUser(null);
      } finally {
        if (active) setLoading(false);
      }
    }

    init();
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    const onExpired = () => {
      setUser(null);
      setLoading(false);
    };
    window.addEventListener("auth:expired", onExpired);
    return () => window.removeEventListener("auth:expired", onExpired);
  }, []);

  const login = useCallback(async (email, motDePasse) => {
    const data = await authApi.login(email, motDePasse);
    storeSession(data.token);
    try {
      return await refreshProfile();
    } catch (error) {
      clearSession();
      setUser(null);
      throw error;
    }
  }, [refreshProfile]);

  const logout = useCallback(() => {
    clearSession();
    setUser(null);
  }, []);

  const value = useMemo(
    () => ({ user, loading, login, logout, refreshProfile }),
    [user, loading, login, logout, refreshProfile],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) throw new Error("useAuth doit être utilisé dans AuthProvider");
  return context;
}
