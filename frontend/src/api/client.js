import axios from 'axios';
import * as authApi from './authApi.js';

export const TOKEN_KEY = 'access_token';
export const EMPLOYEE_KEY = 'erp_employee';
export const EXPIRES_KEY = 'expires_at';
export const REFRESH_KEY = 'refresh_token';

const client = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080',
  timeout: 15000,
  withCredentials: true,
});

// Attach the JWT to every request.
// Request Interceptors not needed after cookie implementastion

// client.interceptors.request.use((config) => {

//   const isRefreshRequest = config.url?.includes('/auth/refresh');

//   // Don't attach access token to refresh API
//   if (isRefreshRequest) {
//     delete config.headers.Authorization;
//     return config;
//   }

//   const token = localStorage.getItem(TOKEN_KEY);
//   if (token) {
//     config.headers.Authorization = `Bearer ${token}`;
//   }
//   return config;
// });

// If the token is missing/expired, the backend returns 401: 
// Retry with refresh token if refresh token missing/expired log out and go to login.
// Prevent multiple simultaneous refresh requests
let refreshPromise = null;

client.interceptors.response.use(
  (response) => response,

  async (error) => {
    const originalRequest = error.config;
    const status = error.response?.status;

    const NO_RETRY = ['/auth/google', '/auth/refresh', '/auth/logout']; // your real paths
    const isAuthCall = NO_RETRY.some((p) => originalRequest?.url?.includes(p));

    // Only handle 401 errors from non-auth APIs
    if (status !== 401 || !originalRequest || isAuthCall || originalRequest._retry) {
      return Promise.reject(error);
    }

    // Prevent infinite retry loop
    originalRequest._retry = true;

    try {
      console.log("Insied Refresh");
      // If refresh is already running, reuse its promise
      if (!refreshPromise) {
        refreshPromise = authApi.refresh().finally(() => { refreshPromise = null; });
      }

      // This not needed for cookie
      // Wait for refresh to complete
      // const newAccessToken = await refreshPromise;

      // Update original request authorization
      // originalRequest.headers = originalRequest.headers || {};

      // originalRequest.headers.Authorization = `Bearer ${newAccessToken}`;

      // Retry original failed request
      await refreshPromise; 
      return client(originalRequest);

    } catch (refreshError) {

      // Refresh failed: clear authentication
      // localStorage.removeItem(TOKEN_KEY);
      // localStorage.removeItem(REFRESH_KEY);
      localStorage.removeItem(EMPLOYEE_KEY);
      // localStorage.removeItem(EXPIRES_KEY);

      if (window.location.pathname !== '/login') {
        window.location.assign('/login?expired=1');
      }

      return Promise.reject(refreshError);
    }
  }
);





/** Turns any axios error into a readable message from the backend's ApiError JSON. */
export function errorMessage(error) {
  if (!error.response) {
    return 'Cannot reach the server. Is the Spring Boot backend running on port 8080?';
  }
  const data = error.response.data;
  if (data?.fieldErrors) {
    return Object.values(data.fieldErrors).join(', ');
  }
  return data?.message || `Request failed (${error.response.status})`;
}

export default client;
