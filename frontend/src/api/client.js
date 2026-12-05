import axios from 'axios';

export const TOKEN_KEY = 'erp_token';
export const EMPLOYEE_KEY = 'erp_employee';
export const EXPIRES_KEY = 'erp_expires_at';

const client = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080',
  timeout: 15000,
});

// Attach the JWT to every request.
client.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_KEY);
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

// If the token is missing/expired, the backend returns 401: log out and go to login.
client.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error.response?.status;
    const isAuthCall = error.config?.url?.includes('/api/auth/');
    if (status === 401 && !isAuthCall) {
      localStorage.removeItem(TOKEN_KEY);
      localStorage.removeItem(EMPLOYEE_KEY);
      localStorage.removeItem(EXPIRES_KEY);
      if (window.location.pathname !== '/login') {
        window.location.assign('/login?expired=1');
      }
    }
    return Promise.reject(error);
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
