const BASE = (import.meta.env.VITE_API_URL ?? 'http://localhost:8080').replace(/\/$/, '');

async function request(path, { body, ...options } = {}) {
  const res = await fetch(BASE + path, {
    ...options,
    // Only send a JSON content type when there is a body; plain GETs then skip CORS preflight.
    headers: body ? { 'Content-Type': 'application/json' } : undefined,
    body,
  });
  if (res.status === 204) return null;
  const data = await res.json().catch(() => null);
  if (!res.ok) {
    const err = new Error(data?.detail ?? `Request failed (${res.status})`);
    err.status = res.status;
    err.fieldErrors = data?.errors;
    throw err;
  }
  return data;
}

export const createLink = (payload) =>
  request('/api/links', { method: 'POST', body: JSON.stringify(payload) });
export const listLinks = (page = 0, size = 20) => request(`/api/links?page=${page}&size=${size}`);
export const getLink = (code) => request(`/api/links/${encodeURIComponent(code)}`);
export const deleteLink = (code) =>
  request(`/api/links/${encodeURIComponent(code)}`, { method: 'DELETE' });
