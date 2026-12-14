import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { apiFetch } from '../api/apiClient';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);

  const refreshAuth = useCallback(async () => {
    try {
      const profile = await apiFetch('/api/auth/me', { method: 'GET' });
      const activeUser = profile && profile.authenticated ? profile : null;
      setUser(activeUser);
      return activeUser;
    } catch {
      setUser(null);
      return null;
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    refreshAuth();
  }, [refreshAuth]);

  const login = async (credentials) => {
    const profile = await apiFetch('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify(credentials)
    });
    setUser(profile && profile.authenticated ? profile : null);
    return profile;
  };

  const register = async (payload) => {
    const profile = await apiFetch('/api/auth/register', {
      method: 'POST',
      body: JSON.stringify(payload)
    });
    setUser(profile && profile.authenticated ? profile : null);
    return profile;
  };

  const logout = async () => {
    try {
      await apiFetch('/api/auth/logout', { method: 'POST' });
    } catch {
      // Clear client state even if session already expired
    }
    setUser(null);
  };

  const updateLocalCurrency = useCallback((preferredCurrency) => {
    setUser((prev) => (prev ? { ...prev, preferredCurrency } : prev));
  }, []);

  return (
    <AuthContext.Provider
      value={{
        user,
        loading,
        isAuthenticated: Boolean(user && user.authenticated),
        refreshAuth,
        login,
        register,
        logout,
        updateLocalCurrency
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return context;
}
