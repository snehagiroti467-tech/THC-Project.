import React, { createContext, useContext, useEffect, useState } from 'react';
import { authApi } from '../api/client';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [token, setToken] = useState(() => localStorage.getItem('thc_token'));
  const [user, setUser] = useState(() => {
    const raw = localStorage.getItem('thc_user');
    try {
      return raw ? JSON.parse(raw) : null;
    } catch {
      return null;
    }
  });
  const [loading, setLoading] = useState(Boolean(token && !user));

  useEffect(() => {
    if (!token) {
      setLoading(false);
      return;
    }
    let mounted = true;
    authApi
      .me()
      .then((profile) => {
        if (!mounted) return;
        setUser(profile);
        localStorage.setItem('thc_user', JSON.stringify(profile));
      })
      .catch(() => {
        if (!mounted) return;
        localStorage.removeItem('thc_token');
        localStorage.removeItem('thc_user');
        setToken(null);
        setUser(null);
      })
      .finally(() => {
        if (mounted) setLoading(false);
      });
    return () => {
      mounted = false;
    };
  }, [token]);

  const applyAuth = (authResponse) => {
    localStorage.setItem('thc_token', authResponse.token);
    localStorage.setItem('thc_user', JSON.stringify(authResponse.user));
    setToken(authResponse.token);
    setUser(authResponse.user);
    return authResponse.user;
  };

  const login = async (email, password) => {
    const res = await authApi.login({ email, password });
    return applyAuth(res);
  };

  const register = async (payload) => {
    const res = await authApi.register(payload);
    return applyAuth(res);
  };

  const logout = () => {
    localStorage.removeItem('thc_token');
    localStorage.removeItem('thc_user');
    setToken(null);
    setUser(null);
  };

  const refreshUser = async () => {
    if (!token) return null;
    const profile = await authApi.me();
    setUser(profile);
    localStorage.setItem('thc_user', JSON.stringify(profile));
    return profile;
  };

  return (
    <AuthContext.Provider value={{ token, user, loading, login, register, logout, refreshUser }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider');
  return ctx;
}
