package com.hyrrapp.common.communication;

import lombok.Getter;
import org.springframework.http.HttpStatusCode;

/**
 * Structured runtime exception thrown when internal service-to-service communication fails.
 */
@Getter
public class InternalServiceException extends RuntimeException {

    private final String targetService;
    private final HttpStatusCode httpStatus;
    private final String errorCode;
    private final String correlationId;

    public InternalServiceException(String targetService, HttpStatusCode httpStatus, String errorCode, String correlationId, String message) {
        super(String.format("[%s] Internal call failed with status %s (%s) [trace: %s]: %s",
                targetService, httpStatus, errorCode, correlationId, message));
        this.targetService = targetService;
        this.httpStatus = httpStatus;
        this.errorCode = errorCode;
        this.correlationId = correlationId;
    }

    public InternalServiceException(String targetService, String correlationId, String message, Throwable cause) {
        super(String.format("[%s] Internal network communication failure [trace: %s]: %s",
                targetService, correlationId, message), cause);
        this.targetService = targetService;
        this.httpStatus = null;
        this.errorCode = "COMMUNICATION_FAILURE";
        this.correlationId = correlationId;
    }

    public HttpStatusCode getStatusCode() {
        return httpStatus;
    }
}
