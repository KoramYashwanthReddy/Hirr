/**
 * HirrApp - Shared Workspace Session Bootstrap & Fetch Auth Bridge
 * Location: /js/core/session-bootstrap.js
 *
 * Restores the memory-only access token from the HttpOnly refresh cookie
 * via /js/api/auth-manager.js before any page API requests execute, and
 * attaches the active Bearer token to same-origin /api/* fetch calls.
 */
(function () {
    if (window.__hyrrSessionBootstrap) return;
    window.__hyrrSessionBootstrap = true;

    const nativeFetch = window.fetch.bind(window);
    let authManagerRef = null;

    const sessionReady = import('/js/api/auth-manager.js')
        .then(async ({ authManager }) => {
            authManagerRef = authManager;
            const token = await authManager.ensureSession();
            if (!token) {
                window.location.replace('/auth/login/');
                return null;
            }
            return token;
        })
        .catch((err) => {
            console.warn('[SessionBootstrap] Failed to restore session:', err);
            window.location.replace('/auth/login/');
            return null;
        });

    window.hyrrSessionReady = sessionReady;
    window.superAdminSessionReady = sessionReady;

    function resolveUrl(input) {
        if (typeof input === 'string') return input;
        if (input && typeof input.url === 'string') return input.url;
        return String(input || '');
    }

    function isProtectedApiUrl(url) {
        const origin = typeof window.location !== 'undefined' ? window.location.origin : '';
        const isApi = url.startsWith('/api/') || (origin && url.startsWith(origin + '/api/'));
        if (!isApi) return false;
        return !(
            url.includes('/api/auth/csrf') ||
            url.includes('/api/auth/refresh') ||
            url.includes('/api/auth/login') ||
            url.includes('/api/auth/logout')
        );
    }

    function buildHeaders(input, init) {
        const headers = new Headers(input instanceof Request ? input.headers : undefined);
        if (init && init.headers) {
            new Headers(init.headers).forEach((value, key) => headers.set(key, value));
        }
        return headers;
    }

    function hasValidBearer(headers) {
        const auth = headers.get('Authorization') || headers.get('authorization');
        if (!auth) return false;
        const trimmed = auth.trim();
        return trimmed !== '' && trimmed !== 'Bearer' && trimmed !== 'Bearer null' && trimmed !== 'Bearer undefined';
    }

    window.fetch = async function (input, init) {
        const url = resolveUrl(input);
        if (!isProtectedApiUrl(url)) {
            return nativeFetch(input, init);
        }

        const token = await sessionReady;
        const headers = buildHeaders(input, init);
        if (!hasValidBearer(headers) && token) {
            headers.set('Authorization', `Bearer ${token}`);
        }

        const credentials = (init && init.credentials)
            || (input instanceof Request ? input.credentials : undefined)
            || 'include';

        let response = await nativeFetch(input, { ...(init || {}), headers, credentials });
        if (response.status === 401 && authManagerRef) {
            const refreshed = await authManagerRef.restoreSession().catch(() => null);
            const newToken = refreshed && refreshed.accessToken ? refreshed.accessToken : (window.storage && window.storage.getToken());
            if (newToken) {
                headers.set('Authorization', `Bearer ${newToken}`);
                response = await nativeFetch(input, { ...(init || {}), headers, credentials });
            }
        }
        return response;
    };
})();
