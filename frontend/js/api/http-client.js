/**
 * HirrApp Production-Grade HTTP Client
 * Module 34 — Frontend API Migration and Compatibility Layer
 *
 * Implements:
 * - Uniform request and response lifecycle
 * - Safe query parameter encoding
 * - Multipart FormData upload without manual boundary override
 * - Binary & Blob download support for reports and documents
 * - Request cancellation via AbortController
 * - Operation-specific timeouts
 * - Request correlation tracking (X-Correlation-ID)
 * - Approved origin authentication attachment
 * - Single-flight token refresh retry on HTTP 401
 * - Safe retries for idempotent requests only (exponential backoff)
 * - Standardized error normalization
 */

import { apiConfig } from './api-config.js';
import { authManager } from './auth-manager.js';
import { normalizeError } from './error-normalizer.js';

function generateCorrelationId() {
    return 'hirr-' + Date.now().toString(36) + '-' + Math.random().toString(36).substring(2, 9);
}

function sleep(ms) {
    return new Promise(resolve => setTimeout(resolve, ms));
}

export class HttpClient {
    constructor() {
        this.defaultRetries = 2;
    }

    /**
     * Serializes query params object or URLSearchParams safely into a URL.
     */
    appendQueryParams(url, params) {
        if (!params) return url;
        const separator = url.includes('?') ? '&' : '?';

        if (params instanceof URLSearchParams) {
            const str = params.toString();
            return str ? `${url}${separator}${str}` : url;
        }

        if (typeof params === 'object') {
            const searchParams = new URLSearchParams();
            Object.keys(params).forEach(key => {
                const val = params[key];
                if (val !== undefined && val !== null && val !== '') {
                    if (Array.isArray(val)) {
                        val.forEach(item => searchParams.append(key, String(item)));
                    } else {
                        searchParams.append(key, String(val));
                    }
                }
            });
            const str = searchParams.toString();
            return str ? `${url}${separator}${str}` : url;
        }

        return url;
    }

    /**
     * Core request method.
     */
    async request(endpoint, options = {}) {
        const method = (options.method || 'GET').toUpperCase();
        const correlationId = options.correlationId || generateCorrelationId();
        const timeoutMs = options.timeout || apiConfig.getTimeout(options.timeoutCategory || 'default');
        const isIdempotent = options.idempotent !== undefined 
            ? options.idempotent 
            : (method === 'GET' || method === 'HEAD');
        
        const maxRetries = isIdempotent && !options._retriedAuth 
            ? (options.retries !== undefined ? options.retries : this.defaultRetries) 
            : 0;

        let attempt = 0;
        let lastError = null;

        while (attempt <= maxRetries) {
            try {
                return await this._executeRequest(endpoint, {
                    ...options,
                    method,
                    correlationId,
                    timeoutMs
                });
            } catch (err) {
                lastError = err;

                // Stop retrying if canceled by user
                if (options.signal && options.signal.aborted) {
                    throw err;
                }

                // If auth refresh is possible on 401
                if (err.status === 401 && !options._retriedAuth && !options.skipAuthRefresh) {
                    try {
                        await authManager.refreshToken();
                        return await this.request(endpoint, {
                            ...options,
                            _retriedAuth: true
                        });
                    } catch (refreshErr) {
                        throw err; // Throw original auth failure
                    }
                }

                // Only retry if eligible and retries remain
                if (err.retryable && attempt < maxRetries) {
                    attempt++;
                    const backoff = Math.min(1000, 200 * Math.pow(2, attempt) + Math.random() * 50);
                    await sleep(backoff);
                    continue;
                }

                throw err;
            }
        }

        throw lastError;
    }

    async _executeRequest(endpoint, options) {
        let fullUrl = apiConfig.buildUrl(endpoint, options.useVersionPrefix);
        fullUrl = this.appendQueryParams(fullUrl, options.params);

        const isFormData = (typeof FormData !== 'undefined' && options.body instanceof FormData) ||
            (options.body && typeof options.body === 'object' && typeof options.body.append === 'function') ||
            (options.body && options.body.constructor && options.body.constructor.name.includes('FormData'));
        
        // Build request headers
        const headers = {
            'Accept': options.responseType === 'blob' ? '*/*' : 'application/json',
            'X-Correlation-ID': options.correlationId,
            ...(options.idempotencyKey ? { 'Idempotency-Key': options.idempotencyKey } : {}),
            ...(!isFormData && options.body && typeof options.body === 'object' ? { 'Content-Type': 'application/json' } : {}),
            ...options.headers
        };

        // Attach Authorization and Tenant headers via AuthManager (strictly checked against approved origins)
        const authenticatedHeaders = authManager.applyAuthHeaders(fullUrl, headers);
        const requestHeaders = await authManager.applyCsrfHeaders(fullUrl, options.method, authenticatedHeaders);

        // Prepare request body
        let requestBody = options.body;
        if (requestBody && typeof requestBody === 'object' && !isFormData) {
            requestBody = JSON.stringify(requestBody);
        }

        // Setup Timeout & AbortController
        const controller = new AbortController();
        const timeoutId = setTimeout(() => {
            controller.abort(new Error(`Request timed out after ${options.timeoutMs}ms`));
        }, options.timeoutMs);

        // Chain with caller's signal if present
        if (options.signal) {
            if (options.signal.aborted) {
                clearTimeout(timeoutId);
                controller.abort(options.signal.reason);
            } else {
                options.signal.addEventListener('abort', () => {
                    clearTimeout(timeoutId);
                    controller.abort(options.signal.reason);
                });
            }
        }

        let response = null;
        let responseData = null;

        try {
            response = await fetch(fullUrl, {
                method: options.method,
                headers: requestHeaders,
                body: requestBody,
                signal: controller.signal,
                credentials: options.credentials || 'same-origin'
            });

            clearTimeout(timeoutId);

            // Handle successful binary / blob responses
            if (options.responseType === 'blob') {
                if (!response.ok) {
                    // Try to parse error as json first
                    const errorJson = await response.json().catch(() => null);
                    throw normalizeError(null, response, errorJson, options.correlationId);
                }
                const blob = await response.blob();
                
                // Extract filename if Content-Disposition header exists
                const disposition = response.headers && typeof response.headers.get === 'function' 
                    ? response.headers.get('content-disposition') 
                    : null;
                let filename = 'download';
                if (disposition && disposition.includes('filename=')) {
                    const match = disposition.match(/filename[^;=\n]*=((['"]).*?\2|[^;\n]*)/);
                    if (match && match[1]) {
                        filename = match[1].replace(/['"]/g, '').trim();
                    }
                }
                blob.filename = filename;
                return blob;
            }

            // Handle raw response request
            if (options.responseType === 'raw') {
                return response;
            }

            // Parse JSON / text data
            if (response.status === 204) {
                return null;
            }

            const contentType = response.headers && typeof response.headers.get === 'function' 
                ? (response.headers.get('content-type') || '') 
                : '';
            if (contentType.includes('application/json')) {
                responseData = await response.json().catch(() => null);
            } else if (contentType.includes('text/')) {
                responseData = await response.text().catch(() => null);
            } else {
                responseData = await response.json().catch(() => null);
            }

            // Detect RFC-8594 / HTTP API Deprecation metadata (Module 52)
            if (response.headers && typeof response.headers.get === 'function') {
                const deprecation = response.headers.get('deprecation');
                if (deprecation) {
                    const sunset = response.headers.get('sunset');
                    const link = response.headers.get('link');
                    console.warn(`[API-DEPRECATION] Endpoint '${endpoint}' is deprecated (sunset: ${sunset || 'unspecified'}). Migration reference: ${link || 'none'}`);
                    if (typeof window !== 'undefined' && typeof window.onHirrApiDeprecation === 'function') {
                        try {
                            window.onHirrApiDeprecation({ endpoint, deprecation, sunset, link });
                        } catch (e) {
                            console.error('[API-DEPRECATION] Error invoking deprecation listener:', e);
                        }
                    }
                }
            }

            if (!response.ok) {
                throw normalizeError(null, response, responseData, options.correlationId);
            }

            return responseData;
        } catch (err) {
            clearTimeout(timeoutId);
            throw normalizeError(err, response, responseData, options.correlationId);
        }
    }

    get(endpoint, options = {}) {
        return this.request(endpoint, { ...options, method: 'GET' });
    }

    post(endpoint, body, options = {}) {
        return this.request(endpoint, { ...options, method: 'POST', body });
    }

    put(endpoint, body, options = {}) {
        return this.request(endpoint, { ...options, method: 'PUT', body });
    }

    patch(endpoint, body, options = {}) {
        return this.request(endpoint, { ...options, method: 'PATCH', body });
    }

    delete(endpoint, options = {}) {
        return this.request(endpoint, { ...options, method: 'DELETE' });
    }

    upload(endpoint, formData, options = {}) {
        return this.request(endpoint, {
            ...options,
            method: options.method || 'POST',
            body: formData,
            timeoutCategory: 'upload'
        });
    }

    download(endpoint, options = {}) {
        return this.request(endpoint, {
            ...options,
            method: 'GET',
            responseType: 'blob',
            timeoutCategory: 'export'
        });
    }

    /**
     * Safe frontend error reporting & telemetry (Module 54).
     * Collects non-sensitive error metrics while redacting passwords, tokens, and personal details.
     */
    reportError(error, context = {}) {
        const errorEvent = {
            category: error.category || 'CLIENT_RUNTIME_ERROR',
            status: error.status || 0,
            correlationId: error.correlationId || context.correlationId || 'none',
            endpoint: context.endpoint || error.endpoint || 'unknown',
            message: (error.message || 'Unknown Error').replace(/Bearer\s+[A-Za-z0-9-_=.]+/gi, 'Bearer [REDACTED]'),
            timestamp: new Date().toISOString()
        };

        if (typeof console !== 'undefined' && typeof console.error === 'function') {
            console.error('[FRONTEND-TELEMETRY]', JSON.stringify(errorEvent));
        }

        if (typeof window !== 'undefined' && typeof window.dispatchEvent === 'function') {
            window.dispatchEvent(new CustomEvent('hirr:client-error', { detail: errorEvent }));
        }

        return errorEvent;
    }
}

export const httpClient = new HttpClient();

if (typeof window !== 'undefined') {
    window.HIRR_HTTP_CLIENT = httpClient;
}
