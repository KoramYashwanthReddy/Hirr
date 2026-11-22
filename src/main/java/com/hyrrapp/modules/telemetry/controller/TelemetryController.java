package com.hyrrapp.modules.telemetry.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.telemetry.dto.ClientErrorReportRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Receives client-side telemetry from the frontend.
 *
 * <p>The {@code /api/v1/telemetry/**} endpoints are explicitly {@code permitAll()} in
 * {@link com.hyrrapp.config.SecurityConfig} because error reports are emitted by the
 * React {@code ErrorBoundary} before authentication is established, and via
 * {@code navigator.sendBeacon} which cannot attach an {@code Authorization} header.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/telemetry")
public class TelemetryController {

    /**
     * Accepts a client-side error report from the browser.
     *
     * <p>No authentication is required. The payload is validated and logged at WARN level
     * so that client-side failures appear in application logs alongside server logs,
     * correlated by correlationId or componentStack when provided.
     */
    @PostMapping("/errors")
    public ResponseEntity<ApiResponse<Void>> reportClientError(
            @Valid @RequestBody ClientErrorReportRequest report,
            HttpServletRequest httpRequest
    ) {
        String clientIp = resolveClientIp(httpRequest);
        log.warn(
                "[CLIENT-ERROR] message=\"{}\" pathname=\"{}\" statusCode={} correlationId=\"{}\" componentStack=\"{}\" timestamp={} ip={}",
                truncate(report.message(), 500),
                truncate(report.pathname(), 200),
                report.statusCode(),
                truncate(report.correlationId(), 500),
                truncate(report.componentStack(), 1000),
                truncate(report.timestamp(), 50),
                clientIp
        );

        return ResponseEntity.ok(ApiResponse.success("Error report received", null));
    }

    // -------------------------------------------------------------------------
    // Helper Methods
    // -------------------------------------------------------------------------

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max) + "...";
    }

    private static String resolveClientIp(HttpServletRequest request) {
        if (request == null) {
            return "127.0.0.1";
        }
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            String candidate = xff.split(",")[0].trim();
            if (!candidate.contains(" ") && !candidate.contains("\r") && !candidate.contains("\n")) {
                return candidate;
            }
        }
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "127.0.0.1";
    }
}
