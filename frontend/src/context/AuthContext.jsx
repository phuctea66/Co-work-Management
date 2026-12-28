import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import * as authApi from '../api/authApi';
import { clearToken, getToken, setOnUnauthorized, setToken } from '../api/client';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [isInitializing, setIsInitializing] = useState(true);

  const handleUnauthorized = useCallback(() => {
    setUser(null);
  }, []);

  useEffect(() => {
    setOnUnauthorized(handleUnauthorized);
    return () => setOnUnauthorized(null);
  }, [handleUnauthorized]);

  useEffect(() => {
    let active = true;

    async function initAuth() {
      const token = getToken();
      if (!token) {
        if (active) {
          setIsInitializing(false);
        }
        return;
      }

      try {
        const currentUser = await authApi.getMe();
        if (active) {
          setUser(currentUser);
        }
      } catch {
        clearToken();
        if (active) {
          setUser(null);
        }
      } finally {
        if (active) {
          setIsInitializing(false);
        }
      }
    }

    initAuth();
    return () => {
      active = false;
    };
  }, []);

  const login = useCallback(async (credentials) => {
    const authData = await authApi.login(credentials);
    setToken(authData.accessToken);
    setUser(authData.user);
    return authData;
  }, []);

  const register = useCallback(async (payload) => {
    const authData = await authApi.register(payload);
    setToken(authData.accessToken);
    setUser(authData.user);
    return authData;
  }, []);

  const logout = useCallback(() => {
    clearToken();
    setUser(null);
  }, []);

  return (
    <AuthContext.Provider
      value={{
        user,
        isAuthenticated: Boolean(user),
        isInitializing,
        login,
        register,
        logout,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth phải được sử dụng bên trong AuthProvider');
  }
  return context;
}
