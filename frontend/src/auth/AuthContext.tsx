import { createContext, useContext, useEffect, type ReactNode } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { csrfHeaders, errorMessage, onUnauthorized, setCsrf } from '../api/client';
import type { CsrfInfo, Me } from '../api/types';

interface AuthState {
  me: Me | null;
  loading: boolean;
  isAdmin: boolean;
  login: (username: string, password: string) => Promise<void>;
  logout: () => Promise<void>;
}

const AuthContext = createContext<AuthState | null>(null);

/** GET /auth/me: angemeldeter Benutzer mit Rollen und CSRF-Token, oder null bei 401. */
async function fetchMe(): Promise<Me | null> {
  const r = await fetch('/auth/me', { headers: { Accept: 'application/json' }, credentials: 'same-origin' });
  if (r.status === 401) return null;
  if (!r.ok) throw new Error(await errorMessage(r));
  return r.json();
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient();
  const meQuery = useQuery({ queryKey: ['me'], queryFn: fetchMe, staleTime: Infinity, retry: false });
  const me = meQuery.data ?? null;

  useEffect(() => {
    setCsrf(me?.csrf ?? null);
  }, [me]);

  useEffect(() => {
    // Session abgelaufen: zurück zum Login, Daten verwerfen
    onUnauthorized(() => {
      setCsrf(null);
      queryClient.setQueryData(['me'], null);
    });
  }, [queryClient]);

  const login = async (username: string, password: string) => {
    // Login braucht ein CSRF-Token der (noch anonymen) Session
    const csrf: CsrfInfo = await (await fetch('/auth/csrf', { credentials: 'same-origin' })).json();
    const r = await fetch('/login', {
      method: 'POST',
      credentials: 'same-origin',
      headers: { Accept: 'application/json' },
      body: new URLSearchParams({ username, password, [csrf.parameterName]: csrf.token })
    });
    if (!r.ok) throw new Error(await errorMessage(r));
    // Nach dem Login hat die Session eine neue ID und ein neues CSRF-Token. Direkt setzen:
    // fetchQuery würde wegen staleTime: Infinity den gecachten Wert (null) zurückgeben.
    queryClient.setQueryData(['me'], await fetchMe());
  };

  const logout = async () => {
    await fetch('/logout', { method: 'POST', credentials: 'same-origin', headers: csrfHeaders() }).catch(() => {});
    setCsrf(null);
    queryClient.removeQueries({ predicate: q => q.queryKey[0] !== 'me' });
    queryClient.setQueryData(['me'], null);
  };

  const value: AuthState = {
    me,
    loading: meQuery.isLoading,
    isAdmin: !!me?.roles.includes('ADMIN'),
    login,
    logout
  };
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthState {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth ausserhalb von AuthProvider');
  return ctx;
}
