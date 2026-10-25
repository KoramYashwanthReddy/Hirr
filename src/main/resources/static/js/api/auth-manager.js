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

class AuthManager {
    constructor() {
        this.refreshPromise = null;
        this.authListeners = new Set();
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

    /**
     * Executes single-flight token refresh using Spring Boot /api/auth/refresh.
     * Queues concurrent 401s to share the same refresh operation without stampeding.
     */
    async refreshToken() {
        if (this.refreshPromise) {
            return this.refreshPromise;
        }

        const refreshToken = storage.getRefreshToken();
        if (!refreshToken) {
            this.handleSessionExpired('No refresh token available');
            throw new Error('No refresh token available');
        }

        this.refreshPromise = (async () => {
            try {
                const refreshUrl = apiConfig.buildUrl('/api/auth/refresh');
                const response = await fetch(refreshUrl, {
                    method: 'POST',
                    headers: {
                        'Accept': 'application/json',
                        'Content-Type': 'application/json'
                    },
                    body: JSON.stringify({ refreshToken })
                });

                if (!response.ok) {
                    throw new Error(`Refresh failed with status ${response.status}`);
                }

                const body = await response.json();
                const data = (body && body.data) ? body.data : body;

                if (!data || !data.accessToken) {
                    throw new Error('Invalid refresh response payload');
                }

                // Update tokens in storage
                storage.setToken(data.accessToken);
                if (data.refreshToken) {
                    storage.setRefreshToken(data.refreshToken);
                }
                if (data.user) {
                    storage.setUser(data.user);
                }

                this.notify('token-refreshed', {
                    accessToken: data.accessToken,
                    user: data.user
                });

                return data.accessToken;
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
        try {
            const logoutUrl = apiConfig.buildUrl('/api/auth/logout');
            const token = storage.getToken();
            if (token) {
                await fetch(logoutUrl, {
                    method: 'POST',
                    headers: {
                        'Accept': 'application/json',
                        'Authorization': `Bearer ${token}`
                    }
                }).catch(() => null);
            }
        } finally {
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
