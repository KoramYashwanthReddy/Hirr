package com.hyrrapp.modules.integration.adapter.core;

import org.springframework.http.HttpStatus;

/**
 * Normalized error codes for external provider adapter failures.
 * Distinguishes retryable vs non-retryable failures and maps to appropriate HTTP status.
 */
public enum AdapterErrorCode {

    INVALID_CONFIGURATION(false, HttpStatus.BAD_REQUEST, "Provider configuration parameters are invalid or incomplete"),
    MISSING_CREDENTIALS(false, HttpStatus.UNAUTHORIZED, "Required credentials or authorization tokens are missing"),
    AUTHENTICATION_REQUIRED(false, HttpStatus.UNAUTHORIZED, "Interactive authorization or re-authentication required"),
    AUTHORIZATION_EXPIRED(false, HttpStatus.UNAUTHORIZED, "External authorization token has expired and must be refreshed"),
    AUTHORIZATION_REVOKED(false, HttpStatus.UNAUTHORIZED, "External authorization has been revoked by the provider or user"),
    INSUFFICIENT_EXTERNAL_PERMISSIONS(false, HttpStatus.FORBIDDEN, "External account lacks required scopes or permissions"),
    PROVIDER_NOT_SUPPORTED(false, HttpStatus.NOT_FOUND, "No executable adapter is registered for this provider"),
    CAPABILITY_NOT_SUPPORTED(false, HttpStatus.BAD_REQUEST, "Requested capability or operation is not supported by this provider"),
    RATE_LIMITED(true, HttpStatus.TOO_MANY_REQUESTS, "Provider rate limit exceeded; retry after delay"),
    CONNECTION_TIMEOUT(true, HttpStatus.GATEWAY_TIMEOUT, "Connection or response timeout while communicating with provider"),
    PROVIDER_UNAVAILABLE(true, HttpStatus.SERVICE_UNAVAILABLE, "External provider service is temporarily unreachable or unavailable"),
    INVALID_PROVIDER_RESPONSE(false, HttpStatus.BAD_GATEWAY, "Malformed or unexpected response structure received from provider"),
    OPERATION_NOT_ALLOWED(false, HttpStatus.CONFLICT, "Operation not permitted in current integration lifecycle state"),
    SSRF_BLOCKED(false, HttpStatus.BAD_REQUEST, "Destination host was rejected by SSRF security policy"),
    INTERNAL_INTEGRATION_ERROR(false, HttpStatus.INTERNAL_SERVER_ERROR, "An internal integration platform error occurred");

    private final boolean retryable;
    private final HttpStatus httpStatus;
    private final String description;

    AdapterErrorCode(boolean retryable, HttpStatus httpStatus, String description) {
        this.retryable = retryable;
        this.httpStatus = httpStatus;
        this.description = description;
    }

    public boolean isRetryable() {
        return retryable;
    }

    public HttpStatus getHttpStatus() {
        return httpStatus;
    }

    public String getDescription() {
        return description;
    }
}
