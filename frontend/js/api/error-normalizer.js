/**
 * HirrApp Standardized Error Normalizer
 * Module 34 — Frontend API Migration and Compatibility Layer
 *
 * Transforms raw HTTP and fetch errors into safe, structured, user-facing error models.
 * Strips technical stack traces and internal database diagnostics from production view.
 */

export class ApiError extends Error {
    constructor({
        status = 0,
        code = 'UNKNOWN_ERROR',
        message = 'An unexpected error occurred. Please try again.',
        technicalMessage = null,
        fieldErrors = {},
        correlationId = null,
        retryAfter = null,
        isNetworkError = false,
        isTimeout = false,
        isAuthError = false,
        isForbidden = false,
        retryable = false,
        data = null
    } = {}) {
        super(message);
        this.name = 'ApiError';
        this.status = status;
        this.code = code;
        this.technicalMessage = technicalMessage;
        this.fieldErrors = fieldErrors || {};
        this.correlationId = correlationId;
        this.retryAfter = retryAfter;
        this.isNetworkError = isNetworkError;
        this.isTimeout = isTimeout;
        this.isAuthError = isAuthError;
        this.isForbidden = isForbidden;
        this.retryable = retryable;
        this.data = data;
    }
}

/**
 * Sanitizes messages so raw Java/Spring exception traces or SQL errors
 * do not leak to ordinary user interfaces.
 */
function sanitizeMessage(rawMessage, status) {
    if (!rawMessage || typeof rawMessage !== 'string') {
        if (status === 400) return 'Invalid request. Please verify your input.';
        if (status === 401) return 'Session expired or invalid credentials. Please log in again.';
        if (status === 403) return 'You do not have permission to perform this action.';
        if (status === 404) return 'The requested resource was not found.';
        if (status === 409) return 'A conflict occurred with existing data.';
        if (status === 422) return 'Validation failed for one or more fields.';
        if (status === 429) return 'Too many requests. Please wait a moment and try again.';
        if (status >= 500) return 'Server error. Our engineering team has been notified.';
        return 'An error occurred while processing your request.';
    }

    const lower = rawMessage.toLowerCase();
    if (
        lower.includes('exception:') ||
        lower.includes('stacktrace') ||
        lower.includes('org.hibernate') ||
        lower.includes('java.lang') ||
        lower.includes('sql') ||
        lower.includes('nullpointer') ||
        lower.includes('jdbc') ||
        lower.includes('syntax error at or near')
    ) {
        return 'A server processing error occurred. Please contact support if the issue persists.';
    }

    return rawMessage;
}

/**
 * Extracts structured field errors from Spring Boot validation responses.
 */
function extractFieldErrors(data) {
    const fieldErrors = {};
    if (!data || typeof data !== 'object') return fieldErrors;

    // Pattern 1: { errors: [ { field: 'email', message: '...' } ] }
    if (Array.isArray(data.errors)) {
        data.errors.forEach(err => {
            if (err && err.field && err.message) {
                fieldErrors[err.field] = err.message;
            } else if (typeof err === 'string') {
                fieldErrors.general = err;
            }
        });
    }

    // Pattern 2: { data: { errors: [ ... ] } }
    if (data.data && Array.isArray(data.data.errors)) {
        data.data.errors.forEach(err => {
            if (err && err.field && err.message) {
                fieldErrors[err.field] = err.message;
            }
        });
    }

    // Pattern 3: { fieldErrors: { email: '...' } }
    if (data.fieldErrors && typeof data.fieldErrors === 'object') {
        Object.assign(fieldErrors, data.fieldErrors);
    }

    // Pattern 4: Spring Default error attributes: { errors: [ { defaultMessage: '...' } ] }
    if (Array.isArray(data.errors)) {
        data.errors.forEach(err => {
            if (err && err.field && err.defaultMessage) {
                fieldErrors[err.field] = err.defaultMessage;
            }
        });
    }

    return fieldErrors;
}

/**
 * Normalizes any error, response, or network failure into an authoritative ApiError.
 */
export function normalizeError(err, response = null, parsedData = null, correlationId = null) {
    if (err instanceof ApiError) {
        return err;
    }

    const resolvedCorrelationId = correlationId || 
        (response && response.headers && typeof response.headers.get === 'function' && (response.headers.get('x-correlation-id') || response.headers.get('x-request-id'))) ||
        null;

    let retryAfter = null;
    if (response && response.headers && typeof response.headers.get === 'function') {
        const headerVal = response.headers.get('retry-after');
        if (headerVal) {
            const parsed = parseInt(headerVal, 10);
            retryAfter = !isNaN(parsed) && parsed > 0 ? parsed : 60;
        }
    }

    // 1. Timeout / Abort errors
    if (err && (err.name === 'AbortError' || err.name === 'TimeoutError' || (err.message && err.message.includes('timeout')))) {
        return new ApiError({
            status: 0,
            code: 'TIMEOUT',
            message: 'The request timed out. Please check your connection and try again.',
            technicalMessage: err.message,
            correlationId: resolvedCorrelationId,
            isNetworkError: true,
            isTimeout: true,
            retryable: true
        });
    }

    // 2. Fetch network failure (DNS, offline, connection refused)
    if (!response && err && (err.name === 'TypeError' || err.message === 'Failed to fetch' || err.status === 0)) {
        return new ApiError({
            status: 0,
            code: 'NETWORK_ERROR',
            message: 'Unable to connect to server. Please ensure you are online and backend is reachable.',
            technicalMessage: err.message,
            correlationId: resolvedCorrelationId,
            isNetworkError: true,
            retryable: true
        });
    }

    // 3. HTTP status-based response error
    const status = (response && response.status) || (err && err.status) || 500;
    const data = parsedData || (err && err.data) || null;
    const rawMessage = (data && (data.message || data.error)) || (err && err.message) || null;
    const safeMessage = sanitizeMessage(rawMessage, status);
    const fieldErrors = extractFieldErrors(data);

    let code = 'SERVER_ERROR';
    let retryable = false;

    switch (status) {
        case 400:
            code = 'BAD_REQUEST';
            break;
        case 401:
            code = 'UNAUTHORIZED';
            break;
        case 403:
            code = 'FORBIDDEN';
            break;
        case 404:
            code = 'NOT_FOUND';
            break;
        case 409:
            code = 'CONFLICT';
            break;
        case 422:
            code = 'VALIDATION_FAILED';
            break;
        case 429:
            code = 'RATE_LIMITED';
            // Do not immediately retry in rapid tight loops on 429; expose retryAfter for safe scheduling
            retryable = false;
            break;
        case 502:
        case 503:
        case 504:
            code = 'SERVICE_UNAVAILABLE';
            retryable = true;
            break;
        default:
            code = status >= 500 ? 'SERVER_ERROR' : 'HTTP_ERROR';
            break;
    }

    return new ApiError({
        status,
        code,
        message: safeMessage,
        technicalMessage: rawMessage,
        fieldErrors,
        correlationId: resolvedCorrelationId,
        retryAfter,
        isAuthError: status === 401,
        isForbidden: status === 403,
        retryable,
        data
    });
}

