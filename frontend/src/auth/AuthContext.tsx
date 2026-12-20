import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import type { ReactNode } from 'react';
import { fetchMe, login as loginRequest, logout as logoutRequest } from '../lib/api/auth';
import type { Me } from '../lib/api/auth';
import { SESSION_EXPIRED_EVENT } from '../lib/api/client';

interface AuthValue {
  user: Me | null;
  loading: boolean;
  login: (email: string, password: string) => Promise<void>;
  logout: () => Promise<void>;
  /** Use after the backend returns a fresh copy of the user (for example after saving the profile). */
  updateUser: (me: Me) => void;
}

const AuthContext = createContext<AuthValue | null>(null);

/** Remembers who is logged in for the whole app. Asks the backend once when the page loads. */
export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<Me | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    fetchMe()
      .then((me) => { if (active) setUser(me); })
      .catch(() => { if (active) setUser(null); }) // 401 just means "not logged in"
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, []);

  // When any request finds the login has run out, forget the user. The route guard then sends them to the login page.
  useEffect(() => {
    const expired = () => setUser(null);
    window.addEventListener(SESSION_EXPIRED_EVENT, expired);
    return () => window.removeEventListener(SESSION_EXPIRED_EVENT, expired);
  }, []);

  const login = useCallback(async (email: string, password: string) => {
    setUser(await loginRequest(email, password));
  }, []);

  const logout = useCallback(async () => {
    try {
      await logoutRequest();
    } finally {
      setUser(null);
    }
  }, []);

  const updateUser = useCallback((me: Me) => setUser(me), []);

  const value = useMemo(
    () => ({ user, loading, login, logout, updateUser }),
    [user, loading, login, logout, updateUser],
  );
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside <AuthProvider>');
  return ctx;
}