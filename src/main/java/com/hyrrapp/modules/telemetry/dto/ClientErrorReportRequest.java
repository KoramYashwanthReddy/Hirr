package com.hyrrapp.modules.telemetry.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Payload sent by the frontend ErrorBoundary and other client-side error reporters.
 * This endpoint is intentionally unauthenticated — it fires before auth is established
 * (e.g., React crash on initial render, sendBeacon on page unload).
 */
public record ClientErrorReportRequest(

        @NotBlank(message = "message must not be blank")
        @Size(max = 5000, message = "message must not exceed 5000 characters")
        String message,

        @NotBlank(message = "pathname must not be blank")
        @Size(max = 1000, message = "pathname must not exceed 1000 characters")
        String pathname,

        Integer statusCode,

        @Size(max = 10000, message = "correlationId must not exceed 10000 characters")
        String correlationId,

        @Size(max = 10000, message = "componentStack must not exceed 10000 characters")
        String componentStack,

        @Size(max = 100, message = "timestamp must not exceed 100 characters")
        String timestamp,

        @Size(max = 1000, message = "userAgent must not exceed 1000 characters")
        String userAgent
) {}
