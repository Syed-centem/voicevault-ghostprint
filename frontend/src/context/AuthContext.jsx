import React, { createContext, useContext, useState, useEffect } from 'react';
import apiClient from '../api/client';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(() => {
    try {
      const saved = localStorage.getItem('vv_user');
      return saved ? JSON.parse(saved) : null;
    } catch {
      return null;
    }
  });

  const [seniorMode, setSeniorMode] = useState(() => {
    return localStorage.getItem('vv_senior_mode') === 'true';
  });

  const [authModalOpen, setAuthModalOpen] = useState(false);

  useEffect(() => {
    localStorage.setItem('vv_senior_mode', String(seniorMode));
  }, [seniorMode]);

  useEffect(() => {
    const token = localStorage.getItem('vv_access_token');
    if (token && !user) {
      apiClient
        .get('/auth/me')
        .then((res) => {
          setUser(res.data);
          localStorage.setItem('vv_user', JSON.stringify(res.data));
        })
        .catch(() => {
          logout();
        });
    }
  }, []);

  const persistAuth = (data) => {
    localStorage.setItem('vv_access_token', data.accessToken);
    localStorage.setItem('vv_refresh_token', data.refreshToken);
    localStorage.setItem('vv_user', JSON.stringify(data.user));
    setUser(data.user);
  };

  const login = async (email, password) => {
    const res = await apiClient.post('/auth/login', { email, password });
    persistAuth(res.data);
    setAuthModalOpen(false);
    return res.data.user;
  };

  const register = async (fullName, email, password) => {
    const res = await apiClient.post('/auth/register', { fullName, email, password });
    persistAuth(res.data);
    setAuthModalOpen(false);
    return res.data.user;
  };

  const logout = () => {
    localStorage.removeItem('vv_access_token');
    localStorage.removeItem('vv_refresh_token');
    localStorage.removeItem('vv_user');
    setUser(null);
  };

  return (
    <AuthContext.Provider
      value={{
        user,
        setUser,
        login,
        register,
        logout,
        seniorMode,
        setSeniorMode,
        authModalOpen,
        setAuthModalOpen,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  return useContext(AuthContext);
}
