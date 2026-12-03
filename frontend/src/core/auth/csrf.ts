const CSRF_ENDPOINT = '/api/auth/csrf';

/** Fetches the server-issued CSRF token used by cookie-backed auth operations. */
export async function getCsrfHeaders(signal?: AbortSignal): Promise<Record<string, string>> {
  const response = await fetch(CSRF_ENDPOINT, {
    method: 'GET',
    headers: { Accept: 'application/json' },
    credentials: 'same-origin',
    cache: 'no-store',
    signal,
  });
  if (!response.ok) throw new Error('Could not establish a secure authentication request.');

  const body = await response.json().catch(() => null);
  const token = body?.data?.token;
  if (typeof token !== 'string' || token.length === 0) {
    throw new Error('The server did not issue a CSRF token.');
  }
  return { 'X-XSRF-TOKEN': token };
}
