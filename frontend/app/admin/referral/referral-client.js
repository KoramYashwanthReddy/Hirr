/**
 * HirrApp Referral Subsystem Centralized API Client & Error Normalizer (Module 04)
 * Provides standard request dispatch, correlation ID tracking (X-Correlation-ID),
 * JWT bearer injection, and authoritative error normalization.
 */

function generateCorrelationId() {
    return 'ref-' + Date.now().toString(36) + '-' + Math.random().toString(36).substring(2, 9);
}

function getAuthToken() {
    if (typeof localStorage === 'undefined') return '';
    return localStorage.getItem('hyrr_access_token') ||
        localStorage.getItem('auth_token') ||
        localStorage.getItem('token') ||
        localStorage.getItem('jwt') || '';
}

const tenantScopedCache = new Map();
const companySwitchListeners = new Set();

export function getActiveCompanyId() {
    if (typeof localStorage === 'undefined') return null;
    const raw = localStorage.getItem('current_company_id') ||
        localStorage.getItem('active_company_id') ||
        localStorage.getItem('company_id');
    const parsed = raw ? parseInt(raw, 10) : NaN;
    return !isNaN(parsed) && parsed > 0 ? parsed : null;
}

export function setActiveCompanyId(companyId) {
    const parsed = companyId ? parseInt(companyId, 10) : NaN;
    const nextCompanyId = !isNaN(parsed) && parsed > 0 ? parsed : null;
    const previousCompanyId = getActiveCompanyId();

    if (typeof localStorage !== 'undefined') {
        if (nextCompanyId) {
            localStorage.setItem('current_company_id', String(nextCompanyId));
            localStorage.setItem('active_company_id', String(nextCompanyId));
        } else {
            localStorage.removeItem('current_company_id');
            localStorage.removeItem('active_company_id');
        }
    }

    // Always clear cached tenant-scoped referral data on company switch to prevent stale cross-tenant leakage
    if (previousCompanyId !== nextCompanyId) {
        tenantScopedCache.clear();
        companySwitchListeners.forEach(listener => {
            try {
                listener({ previousCompanyId, activeCompanyId: nextCompanyId });
            } catch (e) {
                // Ignore listener error
            }
        });
    }

    return nextCompanyId;
}

/**
 * Strips raw internal database exceptions and stack traces from production UI view.
 */
function sanitizeErrorMessage(rawMessage, status) {
    if (!rawMessage || typeof rawMessage !== 'string') {
        switch (status) {
            case 400: return 'Invalid request payload or formatting.';
            case 401: return 'Your session has expired. Please log in again.';
            case 403: return 'Access denied. You lack required role permissions or tenant entitlement.';
            case 404: return 'The requested referral resource was not found.';
            case 409: return 'A business conflict occurred with existing referral data.';
            case 422: return 'Referral domain policy invariant check failed.';
            case 429: return 'Too many requests. Please retry after cooling-off period.';
            case 500: return 'A server error occurred. Our engineering team has been notified.';
            default: return 'An error occurred while processing your request.';
        }
    }

    const lower = rawMessage.toLowerCase();
    if (lower.includes('exception:') || lower.includes('stacktrace') || lower.includes('org.hibernate') ||
        lower.includes('java.lang') || lower.includes('syntax error at or near') || lower.includes('nullpointer')) {
        return 'An internal processing error occurred. Please reference the correlation ID when contacting support.';
    }

    return rawMessage;
}

export class ReferralClientError extends Error {
    constructor({
        status = 0,
        code = 'UNKNOWN_ERROR',
        message = 'An unexpected error occurred.',
        correlationId = null,
        requestId = null,
        path = null,
        fieldErrors = {},
        rawResponse = null
    } = {}) {
        super(message);
        this.name = 'ReferralClientError';
        this.status = status;
        this.code = code;
        this.correlationId = correlationId;
        this.requestId = requestId;
        this.path = path;
        this.fieldErrors = fieldErrors || {};
        this.rawResponse = rawResponse;
    }
}

export async function referralFetch(endpoint, options = {}) {
    const method = (options.method || 'GET').toUpperCase();
    const token = getAuthToken();
    const correlationId = options.correlationId || generateCorrelationId();

    const headers = {
        'Accept': 'application/json',
        'X-Correlation-ID': correlationId,
        'X-Request-ID': correlationId,
        ...(options.headers || {})
    };

    if (token) {
        headers['Authorization'] = token.startsWith('Bearer ') ? token : `Bearer ${token}`;
    }

    const activeCompanyId = options.companyId || getActiveCompanyId();
    if (activeCompanyId) {
        headers['X-Company-ID'] = String(activeCompanyId);
    }

    if (options.body && typeof options.body === 'object' && !(options.body instanceof FormData)) {
        headers['Content-Type'] = 'application/json';
        options.body = JSON.stringify(options.body);
    }

    let response;
    try {
        response = await fetch(endpoint, {
            ...options,
            method,
            headers
        });
    } catch (networkErr) {
        throw new ReferralClientError({
            status: 0,
            code: 'NETWORK_ERROR',
            message: 'Unable to connect to HirrApp referral API. Check your connection.',
            correlationId,
            rawResponse: null
        });
    }

    // 401 Unauthorized handling
    if (response.status === 401) {
        if (typeof window !== 'undefined' && window.location && !options.skipAuthRedirect) {
            window.location.replace('/auth/login/');
        }
        throw new ReferralClientError({
            status: 401,
            code: 'UNAUTHORIZED',
            message: 'Your session has expired. Please sign in again.',
            correlationId: response.headers.get('x-correlation-id') || correlationId
        });
    }

    let parsed = null;
    try {
        parsed = await response.json();
    } catch (e) {
        // Response was not JSON
    }

    if (!response.ok) {
        const status = response.status;
        const errCode = (parsed && (parsed.code || parsed.error)) || `HTTP_${status}`;
        const rawMsg = (parsed && parsed.message) || `HTTP error ${status}`;
        const safeMsg = sanitizeErrorMessage(rawMsg, status);
        const serverCorrId = (parsed && (parsed.correlationId || parsed.requestId)) ||
            response.headers.get('x-correlation-id') || response.headers.get('x-request-id') || correlationId;
        const fieldErrors = (parsed && (parsed.fieldErrors || parsed.validationErrors)) || {};

        throw new ReferralClientError({
            status,
            code: errCode,
            message: safeMsg,
            correlationId: serverCorrId,
            requestId: (parsed && parsed.requestId) || null,
            path: (parsed && parsed.path) || endpoint,
            fieldErrors,
            rawResponse: parsed
        });
    }

    // Standard HirrApp ApiResponse unwrapping
    if (parsed && typeof parsed === 'object' && 'data' in parsed && parsed.success === true) {
        return parsed.data;
    }

    return parsed;
}

export const referralClient = {
    get(endpoint, options = {}) {
        return referralFetch(endpoint, { ...options, method: 'GET' });
    },
    post(endpoint, body, options = {}) {
        return referralFetch(endpoint, { ...options, method: 'POST', body });
    },
    put(endpoint, body, options = {}) {
        return referralFetch(endpoint, { ...options, method: 'PUT', body });
    },
    delete(endpoint, options = {}) {
        return referralFetch(endpoint, { ...options, method: 'DELETE' });
    }
};

export const referralPermissionGuard = {
    /**
     * Checks if an effective permissions payload includes the given canonical permission code.
     */
    hasEffectivePermission(effectiveContext, permissionCode) {
        if (!effectiveContext || !permissionCode) return false;
        if (effectiveContext.deniedPermissions && effectiveContext.deniedPermissions.includes(permissionCode)) {
            return false;
        }
        return Array.isArray(effectiveContext.effectivePermissions) &&
            effectiveContext.effectivePermissions.includes(permissionCode);
    },

    /**
     * Checks if the user is a platform administrator (ADMIN or SUPER_ADMIN).
     */
    isPlatformAdmin(effectiveContext) {
        return Boolean(effectiveContext && effectiveContext.platformAdmin);
    },

    /**
     * Checks if the user has active company-level referral campaign management permission.
     */
    canManageCompanyReferrals(effectiveContext) {
        return this.hasEffectivePermission(effectiveContext, 'REFERRAL_CAMPAIGN_MANAGE') &&
            Boolean(effectiveContext && effectiveContext.companyMembershipActive);
    },

    /**
     * Toggles visibility/disabled state on DOM elements annotated with [data-referral-permission].
     * UI-only convenience — server-side authorization remains authoritative.
     */
    applyPermissionVisibility(rootEl, effectiveContext) {
        if (!rootEl || typeof rootEl.querySelectorAll !== 'function') return;
        const elements = rootEl.querySelectorAll('[data-referral-permission]');
        elements.forEach(el => {
            const reqPerm = el.getAttribute('data-referral-permission');
            const mode = el.getAttribute('data-permission-mode') || 'hide';
            const allowed = this.hasEffectivePermission(effectiveContext, reqPerm);
            if (!allowed) {
                if (mode === 'disable') {
                    el.disabled = true;
                    el.setAttribute('aria-disabled', 'true');
                } else {
                    el.hidden = true;
                }
            } else {
                if (mode === 'disable') {
                    el.disabled = false;
                    el.removeAttribute('aria-disabled');
                } else {
                    el.hidden = false;
                }
            }
        });
    }
};

export const referralTenantGuard = {
    getActiveCompanyId,
    setActiveCompanyId,

    /**
     * Stores data in a company-scoped cache slot; automatically invalidated on company switch.
     */
    setCachedResource(companyId, key, data) {
        const active = getActiveCompanyId();
        const targetId = companyId ? parseInt(companyId, 10) : active;
        if (!targetId || (active && targetId !== active)) {
            return false;
        }
        tenantScopedCache.set(`${targetId}:${key}`, {
            companyId: targetId,
            cachedAt: Date.now(),
            data
        });
        return true;
    },

    /**
     * Reads data from the company-scoped cache only if it matches the currently active companyId.
     */
    getCachedResource(companyId, key) {
        const active = getActiveCompanyId();
        const targetId = companyId ? parseInt(companyId, 10) : active;
        if (!targetId || (active && targetId !== active)) {
            return null;
        }
        const entry = tenantScopedCache.get(`${targetId}:${key}`);
        if (!entry || entry.companyId !== targetId) {
            return null;
        }
        return entry.data;
    },

    /**
     * Explicitly purges all cached tenant-scoped referral state.
     */
    clearTenantCache() {
        tenantScopedCache.clear();
    },

    /**
     * Subscribes a listener that fires whenever the active company context switches.
     */
    onCompanyContextChange(listener) {
        if (typeof listener === 'function') {
            companySwitchListeners.add(listener);
            return () => companySwitchListeners.delete(listener);
        }
        return () => {};
    }
};

if (typeof window !== 'undefined') {
    window.referralClient = referralClient;
    window.ReferralClientError = ReferralClientError;
    window.referralPermissionGuard = referralPermissionGuard;
    window.referralTenantGuard = referralTenantGuard;
}

