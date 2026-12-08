import client from './client.js';

/** Sends Google's ID token; the backend verifies it and returns our JWT + employee (with role). */
export const loginWithGoogle = (idToken) =>
  client.post('/api/auth/google', { idToken }).then((r) => r.data);

export const fetchMe = () => client.get('/api/auth/me').then((r) => r.data);

/** Revokes the JWT on the server. */
export const logout = () => client.post('/api/auth/logout').then((r) => r.data);

export const refresh = (refreshToken) => 
  client.post('/api/auth/refresh', {refreshToken}).then((r) => r.data); 
