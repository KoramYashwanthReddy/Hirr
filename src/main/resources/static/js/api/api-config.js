/**
 * HirrApp Centralized API Configuration
 * Module 34 — Frontend API Migration and Compatibility Layer
 *
 * Provides authoritative runtime configuration for API access:
 * - Dynamic base URL resolution (window.HIRR_CONFIG, meta tags, or default relative origin)
 * - Approved origin whitelist for security (prevents token leakage to external third parties)
 * - Standardized timeouts and safe retry policies
 * - Versioning prefix support
 */

const DEFAULT_TIMEOUT_MS = 15000;
const UPLOAD_TIMEOUT_MS = 60000;
const EXPORT_TIMEOUT_MS = 60000;
const HEALTH_TIMEOUT_MS = 5000;

class ApiConfig {
    constructor() {
        this.customBaseUrl = null;
        this.customVersionPrefix = null;
        this.extraApprovedOrigins = new Set();
    }

    /**
     * Resolve the active API base URL.
     * Order of precedence:
     * 1. Explicitly configured via setBaseUrl()
     * 2. window.HIRR_CONFIG?.API_BASE_URL
     * 3. <meta name="hyrr-api-base-url" content="..."> in document head
     * 4. Empty string '' (relative to current host origin)
     */
    getBaseUrl() {
        if (this.customBaseUrl !== null) {
            return this.customBaseUrl;
        }

        if (typeof window !== 'undefined' && window.HIRR_CONFIG && typeof window.HIRR_CONFIG.API_BASE_URL === 'string') {
            return window.HIRR_CONFIG.API_BASE_URL;
        }

        if (typeof document !== 'undefined' && document.querySelector) {
            const metaTag = document.querySelector('meta[name="hyrr-api-base-url"]');
            if (metaTag && metaTag.getAttribute('content')) {
                return metaTag.getAttribute('content');
            }
        }

        return '';
    }

    setBaseUrl(url) {
        if (typeof url === 'string') {
            this.customBaseUrl = url.endsWith('/') ? url.slice(0, -1) : url;
        } else {
            this.customBaseUrl = null;
        }
    }

    /**
     * Canonical API version prefix, e.g. '/api/v1'
     */
    getVersionPrefix() {
        if (this.customVersionPrefix !== null) {
            return this.customVersionPrefix;
        }
        if (typeof window !== 'undefined' && window.HIRR_CONFIG && typeof window.HIRR_CONFIG.API_VERSION_PREFIX === 'string') {
            return window.HIRR_CONFIG.API_VERSION_PREFIX;
        }
        return '/api/v1';
    }

    setVersionPrefix(prefix) {
        this.customVersionPrefix = prefix;
    }

    /**
     * Resolves an endpoint with the canonical version prefix if requested.
     */
    buildUrl(endpoint, useVersionPrefix = false) {
        let cleanEndpoint = endpoint || '';
        if (cleanEndpoint.startsWith('http://') || cleanEndpoint.startsWith('https://')) {
            return cleanEndpoint;
        }

        if (!cleanEndpoint.startsWith('/')) {
            cleanEndpoint = '/' + cleanEndpoint;
        }

        if (useVersionPrefix && !cleanEndpoint.startsWith('/api/v1') && cleanEndpoint.startsWith('/api/')) {
            cleanEndpoint = '/api/v1' + cleanEndpoint.substring(4);
        }

        const baseUrl = this.getBaseUrl();
        return `${baseUrl}${cleanEndpoint}`;
    }

    /**
     * Returns approved origin list for token injection.
     * Prevents forwarding JWTs to third-party domains.
     */
    getApprovedOrigins() {
        const approved = new Set(this.extraApprovedOrigins);

        if (typeof window !== 'undefined' && window.location && window.location.origin) {
            approved.add(window.location.origin);
        }

        const baseUrl = this.getBaseUrl();
        if (baseUrl && (baseUrl.startsWith('http://') || baseUrl.startsWith('https://'))) {
            try {
                const parsed = new URL(baseUrl);
                approved.add(parsed.origin);
            } catch {}
        }

        return approved;
    }

    addApprovedOrigin(origin) {
        if (origin) {
            this.extraApprovedOrigins.add(origin);
        }
    }

    /**
     * Checks if a target URL origin is approved for Authorization token injection.
     */
    isOriginApproved(url) {
        if (!url || typeof url !== 'string') return false;

        // Relative URLs are always approved (same origin)
        if (url.startsWith('/') && !url.startsWith('//')) {
            return true;
        }

        try {
            const parsed = new URL(url, typeof window !== 'undefined' && window.location ? window.location.origin : 'http://localhost');
            const approved = this.getApprovedOrigins();
            return approved.has(parsed.origin);
        } catch {
            return false;
        }
    }

    /**
     * Resolves request timeout by operation category.
     */
    getTimeout(category = 'default') {
        switch (category) {
            case 'upload':
                return UPLOAD_TIMEOUT_MS;
            case 'export':
                return EXPORT_TIMEOUT_MS;
            case 'health':
                return HEALTH_TIMEOUT_MS;
            default:
                return DEFAULT_TIMEOUT_MS;
        }
    }

    /**
     * Check if currently running in production environment.
     */
    isProduction() {
        if (typeof window !== 'undefined' && window.location) {
            const host = window.location.hostname;
            return host !== 'localhost' && host !== '127.0.0.1' && !host.endsWith('.local');
        }
        return false;
    }
}

export const apiConfig = new ApiConfig();

if (typeof window !== 'undefined') {
    window.HIRR_API_CONFIG = apiConfig;
}
