// Centralized REST API client for FinanceWise Spring Boot backend

export const API_BASE_URL = (
  import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080'
).replace(/\/+$/, '');

/**
 * Sends a JSON request to the Spring Boot backend with HttpOnly session cookies enabled.
 */
export async function apiFetch(path, options = {}) {
  const url = `${API_BASE_URL}${path.startsWith('/') ? path : `/${path}`}`;

  const config = {
    credentials: 'include',
    headers: {
      'Content-Type': 'application/json',
      ...(options.headers || {})
    },
    ...options
  };

  const response = await fetch(url, config);
  const contentType = response.headers.get('content-type') || '';
  const data = contentType.includes('application/json') ? await response.json() : null;

  if (!response.ok) {
    const defaultMessage =
      response.status === 429
        ? 'Too many requests. Please wait a minute and try again.'
        : `Request failed (${response.status})`;
    const error = new Error((data && data.message) || defaultMessage);
    error.status = response.status;
    error.isRateLimited = response.status === 429;
    error.retryAfter = response.headers.get('Retry-After');
    error.fieldErrors = (data && data.fieldErrors) || {};
    throw error;
  }

  return data;
}
