/**
 * HirrApp Authentication & Token Lifecycle Manager
 * Module 34 — Frontend API Migration and Compatibility Layer
 *
 * Coordinates:
 * - Secure token attachment restricted strictly to approved origins
 * - Tenant context propagation (X-Company-ID)
 * - Single-flight refresh token coordination with mutex (prevents refresh storms)
 * - Session expiration notifications and cleanup
 */

import { storage } from '../core/storage.js';
import { apiConfig } from './api-config.js';

const REFRESH_LOCK_NAME = 'hyrr-refresh-token-rotation';
const REFRESH_CHANNEL_NAME = 'hyrr-auth-refresh-v1';
const REFRESH_COORDINATION_SETTLE_MS = 40;
const REFRESH_FALLBACK_TIMEOUT_MS = 5000;

class AuthManager {
    constructor() {
        this.refreshPromise = null;
        this.authListeners = new Set();
        this.refreshSourceId = globalThis.crypto?.randomUUID?.() || `${Date.now()}-${Math.random()}`;
        this.peerRefreshes = new Set();
        this.peerRefreshWaiters = new Set();
        this.refreshChannel = typeof BroadcastChannel === 'function'
            ? new BroadcastChannel(REFRESH_CHANNEL_NAME)
            : null;
        if (this.refreshChannel) {
            this.refreshChannel.unref?.();
            this.refreshChannel.addEventListener('message', ({ data }) => {
                if (!data || data.sourceId === this.refreshSourceId) return;
                if (data.type === 'refresh-start' && typeof data.sourceId === 'string') this.peerRefreshes.add(data.sourceId);
                if (data.type === 'refresh-complete' && typeof data.sourceId === 'string') {
                    this.peerRefreshes.delete(data.sourceId);
                    if (this.peerRefreshes.size === 0) this.peerRefreshWaiters.forEach(resolve => resolve());
                }
            });
        }
        storage.setRefreshToken(null);
        const restoration = storage.getUser() ? this.restoreSession() : Promise.resolve(null);
        this.refreshPromise = restoration.finally(() => { this.refreshPromise = null; });
    }

    async withRefreshLock(failedAccessToken, operation) {
        const run = async () => {
            const locks = typeof navigator !== 'undefined' ? navigator.locks : null;
            if (!locks && this.refreshChannel) {
                await new Promise(resolve => setTimeout(resolve, 25 + Math.floor(Math.random() * 75)));
                await this.waitForPeerRefresh();
            } else if (this.refreshChannel) {
                await new Promise(resolve => setTimeout(resolve, REFRESH_COORDINATION_SETTLE_MS));
            }
            const latestAccessToken = storage.getToken();
            if (latestAccessToken && latestAccessToken !== failedAccessToken) return latestAccessToken;

            this.refreshChannel?.postMessage({ type: 'refresh-start', sourceId: this.refreshSourceId });
            try {
                const result = await operation();
                return result?.accessToken || result;
            } finally {
                this.refreshChannel?.postMessage({ type: 'refresh-complete', sourceId: this.refreshSourceId });
            }
        };

        const locks = typeof navigator !== 'undefined' ? navigator.locks : null;
        return locks ? locks.request(REFRESH_LOCK_NAME, run) : run();
    }

    async waitForPeerRefresh() {
        if (this.peerRefreshes.size === 0) return;
        await Promise.race([
            new Promise(resolve => this.peerRefreshWaiters.add(resolve)),
            new Promise(resolve => setTimeout(resolve, REFRESH_FALLBACK_TIMEOUT_MS))
        ]);
        this.peerRefreshWaiters.clear();
    }

    async restoreSession() {
        const controller = new AbortController();
        const timeout = setTimeout(() => controller.abort(), 5000);
        try {
            const csrfHeaders = await this.getCsrfHeaders(controller.signal);
            return await this.withRefreshLock(storage.getToken(), async () => {
                const response = await fetch(apiConfig.buildUrl('/api/auth/refresh'), {
                    method: 'POST',
                    headers: { 'Accept': 'application/json', 'Content-Type': 'application/json', ...csrfHeaders },
                    body: '{}',
                    credentials: 'include',
                    signal: controller.signal
                });
                if (!response.ok) {
                    if (response.status === 401) storage.clearAuth();
                    return null;
                }
                const body = await response.json();
                const data = body && body.data ? body.data : body;
                if (!data || typeof data.accessToken !== 'string') return null;
                storage.setToken(data.accessToken);
                if (data.user) storage.setUser(data.user);
                this.notify('token-refreshed', { accessToken: data.accessToken, user: data.user });
                return data;
            });
        } catch {
            return null;
        } finally {
            clearTimeout(timeout);
        }
    }

    /**
     * Restores the browser session for legacy full-page workspaces.
     * Access tokens are intentionally memory-only, so page navigations must
     * rehydrate from the HttpOnly refresh cookie before making guard decisions.
     */
    async ensureSession() {
        if (storage.getToken()) return storage.getToken();

        if (this.refreshPromise) {
            const restored = await this.refreshPromise;
            if (restored?.accessToken) return restored.accessToken;
            if (storage.getToken()) return storage.getToken();
        }

        const restored = await this.restoreSession();
        return restored?.accessToken || storage.getToken() || null;
    }

    /**
     * Subscribe to authentication events (e.g. 'token-refreshed', 'session-expired')
     */
    subscribe(callback) {
        if (typeof callback === 'function') {
            this.authListeners.add(callback);
            return () => this.authListeners.delete(callback);
        }
        return () => {};
    }

    notify(event, payload) {
        this.authListeners.forEach(listener => {
            try {
                listener(event, payload);
            } catch (err) {
                console.warn('[AuthManager] Listener error:', err);
            }
        });

        if (typeof window !== 'undefined' && window.dispatchEvent) {
            try {
                window.dispatchEvent(new CustomEvent(`hirr:auth:${event}`, { detail: payload }));
            } catch {}
        }
    }

    /**
     * Attaches Authorization and Tenant headers if the target URL is approved.
     */
    applyAuthHeaders(url, existingHeaders = {}) {
        const headers = { ...existingHeaders };

        // Never attach credentials to unapproved or third-party origins
        if (!apiConfig.isOriginApproved(url)) {
            return headers;
        }

        const token = storage.getToken();
        if (token && !headers['Authorization']) {
            headers['Authorization'] = `Bearer ${token}`;
        }

        const activeCompanyId = storage.getActiveCompanyId();
        if (activeCompanyId && !headers['X-Company-ID']) {
            headers['X-Company-ID'] = String(activeCompanyId);
        }

        return headers;
    }

    async getCsrfHeaders(signal) {
        // Node-based SSR, workers, and contract tests do not expose a browser
        // window. Cookie-backed CSRF protection is only applicable in the
        // browser same-origin session, so leave token-based requests untouched
        // in those runtimes rather than throwing a ReferenceError.
        if (typeof window === 'undefined') return {};
        const csrfUrl = apiConfig.buildUrl('/api/auth/csrf');
        if (new URL(csrfUrl, window.location.href).origin !== window.location.origin) {
            throw new Error('Cookie-backed authentication must use the application origin.');
        }
        const requestController = signal ? null : new AbortController();
        const requestSignal = signal || requestController.signal;
        const timeoutId = requestController ? setTimeout(() => requestController.abort(), 5000) : null;
        let response;
        try {
            response = await fetch(csrfUrl, {
                method: 'GET',
                headers: { 'Accept': 'application/json' },
                credentials: 'same-origin',
                cache: 'no-store',
                signal: requestSignal
            });
        } finally {
            if (timeoutId !== null) clearTimeout(timeoutId);
        }
        if (!response.ok) throw new Error('Could not establish a secure authentication request.');
        const body = await response.json().catch(() => null);
        const token = body && body.data && body.data.token;
        if (typeof token !== 'string' || !token) throw new Error('The server did not issue a CSRF token.');
        return { 'X-XSRF-TOKEN': token };
    }

    async applyCsrfHeaders(url, method, existingHeaders = {}) {
        if (typeof window === 'undefined') return existingHeaders;
        const parsed = new URL(url, window.location.href);
        const cookieAuthPath = parsed.origin === window.location.origin
            && (parsed.pathname === '/api/auth/refresh' || parsed.pathname === '/api/auth/logout');
        if (String(method).toUpperCase() !== 'POST' || !cookieAuthPath) return existingHeaders;
        return { ...existingHeaders, ...await this.getCsrfHeaders() };
    }

    async authenticatedFetch(input, init = {}) {
        const request = new Request(input, init);
        const url = new URL(request.url, window.location.href);
        const sameOriginApi = url.origin === window.location.origin && url.pathname.startsWith('/api/');
        const execute = (token) => {
            const retry = request.clone();
            const headers = new Headers(retry.headers);
            if (sameOriginApi && token) headers.set('Authorization', `Bearer ${token}`);
            return fetch(new Request(retry, { headers, credentials: retry.credentials || 'same-origin' }));
        };
        const failedAccessToken = storage.getToken();
        const response = await execute(failedAccessToken);
        if (response.status !== 401 || !sameOriginApi || url.pathname === '/api/auth/refresh' || url.pathname === '/api/auth/logout') return response;
        try {
            const token = await this.refreshToken(failedAccessToken);
            if (token) return execute(token);
        } catch {}
        return response;
    }

    /**
     * Executes single-flight token refresh using Spring Boot /api/auth/refresh.
     * Queues concurrent 401s to share the same refresh operation without stampeding.
     */
    async refreshToken(failedAccessToken = storage.getToken()) {
        if (this.refreshPromise) {
            const restoredToken = await this.refreshPromise;
            if (restoredToken) return restoredToken;
        }

        this.refreshPromise = (async () => {
            try {
                const runRefresh = async () => {
                    const refreshUrl = apiConfig.buildUrl('/api/auth/refresh');
                    const csrfHeaders = await this.getCsrfHeaders();
                    const response = await fetch(refreshUrl, {
                        method: 'POST',
                        headers: { 'Accept': 'application/json', 'Content-Type': 'application/json', ...csrfHeaders },
                        body: '{}',
                        credentials: 'include'
                    });
                    if (!response.ok) {
                        if (response.status === 401 || response.status === 403) storage.clearAuth();
                        throw new Error(`Refresh failed with status ${response.status}`);
                    }
                    const body = await response.json();
                    const data = (body && body.data) ? body.data : body;
                    if (!data || !data.accessToken) throw new Error('Invalid refresh response payload');

                    storage.setToken(data.accessToken);
                    storage.setRefreshToken(null);
                    if (data.user) storage.setUser(data.user);

                    this.notify('token-refreshed', { accessToken: data.accessToken, user: data.user });
                    return data;
                };
                const result = await this.withRefreshLock(failedAccessToken, runRefresh);
                if (typeof result !== 'string') throw new Error('Invalid refresh response payload');
                return result;
            } catch (err) {
                this.handleSessionExpired(err.message);
                throw err;
            } finally {
                this.refreshPromise = null;
            }
        })();

        return this.refreshPromise;
    }

    /**
     * Gracefully handle session expiration.
     */
    handleSessionExpired(reason = 'Session expired') {
        storage.clearAuth();
        this.notify('session-expired', { reason });
    }

    /**
     * Logs out with backend notification and local cleanup.
     */
    async logout() {
        const controller = new AbortController();
        const timeoutId = setTimeout(() => controller.abort(), 5000);
        try {
            const logoutUrl = apiConfig.buildUrl('/api/auth/logout');
            const token = storage.getToken();
            const csrfHeaders = await this.getCsrfHeaders(controller.signal);
            await fetch(logoutUrl, {
                method: 'POST',
                headers: {
                    'Accept': 'application/json',
                    ...csrfHeaders,
                    ...(token ? { 'Authorization': `Bearer ${token}` } : {})
                },
                credentials: 'include',
                signal: controller.signal
            }).catch(() => null);
        } finally {
            clearTimeout(timeoutId);
            storage.clearAuth();
            this.notify('logged-out', {});
        }
    }

    /**
     * Switch company / tenant context safely.
     */
    setTenantContext(companyId) {
        if (companyId) {
            storage.setActiveCompanyId(companyId);
            this.notify('tenant-changed', { companyId });
        } else {
            storage.clearActiveCompany();
            this.notify('tenant-cleared', {});
        }
    }

    getTenantContext() {
        return storage.getActiveCompanyId();
    }
}

export const authManager = new AuthManager();

if (typeof window !== 'undefined') {
    window.HIRR_AUTH_MANAGER = authManager;
}
