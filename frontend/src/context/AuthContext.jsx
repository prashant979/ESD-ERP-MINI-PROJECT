import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { googleLogout } from '@react-oauth/google';
import { EMPLOYEE_KEY, EXPIRES_KEY, REFRESH_KEY, TOKEN_KEY } from '../api/client.js';
import * as authApi from '../api/authApi.js';

const AuthContext = createContext(null);

function readStoredEmployee() {
  const token = localStorage.getItem(TOKEN_KEY);
  const expiresAt = Number(localStorage.getItem(EXPIRES_KEY) || 0);
  if (!token || Date.now() >= expiresAt) {
    return null;
  }
  try {
    return JSON.parse(localStorage.getItem(EMPLOYEE_KEY));
  } catch {
    return null;
  }
}

export function AuthProvider({ children }) {
  const [employee, setEmployee] = useState(readStoredEmployee);
  const [checking, setChecking] = useState(Boolean(employee));

  const clear = useCallback(() => {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(EMPLOYEE_KEY);
    localStorage.removeItem(EXPIRES_KEY);
    setEmployee(null);
  }, []);

  // On page load, confirm the saved token is still accepted by the backend.
  useEffect(() => {
    if (!employee) {
      clear();
      setChecking(false);
      return;
    }
    authApi
      .fetchMe()
      .then((me) => {
        // keep the Google picture from login; /me doesn't know it
        const merged = { ...me, pictureUrl: employee.pictureUrl };
        localStorage.setItem(EMPLOYEE_KEY, JSON.stringify(merged));
        setEmployee(merged);
      })
      .catch(() => clear())
      .finally(() => setChecking(false));
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  // Auto-logout when the both token expires while the page is open.
useEffect(() => {
  if (!employee) return undefined;

  const expiresAt = Number(localStorage.getItem(EXPIRES_KEY) || 0);

  // Refresh 60 seconds before access token expires
  const msLeft = expiresAt - Date.now() - 60_000;

  const timer = setTimeout(async () => {
    try {
      const refreshToken = localStorage.getItem(REFRESH_KEY);

      if (!refreshToken) {
        throw new Error('Refresh token not found');
      }

      const response = await authApi.refresh(refreshToken);

      // Store rotated tokens
      localStorage.setItem(TOKEN_KEY, response.accessToken);
      localStorage.setItem(REFRESH_KEY, response.refreshToken);

      localStorage.setItem(
        EXPIRES_KEY,
        String(Date.now() + response.expiresIn * 1000)
      );

    } catch (error) {
      console.error('Token refresh failed:', error);

      clear();
      window.location.assign('/login?expired=1');
    }
  }, Math.max(msLeft, 0));

  return () => clearTimeout(timer);
}, [employee, clear]);

  /** credential = the ID token returned by Google's Sign-In button */
  const loginWithGoogle = useCallback(async (credential) => {
    const data = await authApi.loginWithGoogle(credential);
    localStorage.setItem(TOKEN_KEY, data.accessToken);
    localStorage.setItem(EMPLOYEE_KEY, JSON.stringify(data.employee));
    localStorage.setItem(EXPIRES_KEY, String(Date.now() + data.expiresIn * 1000));
    localStorage.setItem(REFRESH_KEY, data.refreshToken)
    setEmployee(data.employee);
    return data.employee;
  }, []);

  const logout = useCallback(async () => {
    try {
      await authApi.logout(); // server-side revoke; ignore failures
    } catch {
      /* token may already be invalid */
    }
    googleLogout();
    clear();
  }, [clear]);

  const value = useMemo(
    () => ({
      employee,
      isAuthenticated: Boolean(employee),
      isAdmin: employee?.role === 'ADMIN',
      checking,
      loginWithGoogle,
      logout,
    }),
    [employee, checking, loginWithGoogle, logout]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside <AuthProvider>');
  return ctx;
}
