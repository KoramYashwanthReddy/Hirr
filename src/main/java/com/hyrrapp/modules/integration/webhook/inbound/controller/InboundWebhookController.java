package com.hyrrapp.modules.integration.webhook.inbound.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.webhook.inbound.dto.InboundWebhookEventDto;
import com.hyrrapp.modules.integration.webhook.inbound.dto.InboundWebhookIngestResult;
import com.hyrrapp.modules.integration.webhook.inbound.dto.InboundWebhookStatsDto;
import com.hyrrapp.modules.integration.webhook.inbound.service.InboundWebhookService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/integrations/webhooks/inbound")
@RequiredArgsConstructor
public class InboundWebhookController {

    private final InboundWebhookService webhookService;

    // ==========================================
    // 1. PUBLIC INBOUND RECEIVER ENDPOINTS
    // ==========================================

    @PostMapping("/{provider}")
    public ResponseEntity<?> receiveProviderWebhook(
            @PathVariable String provider,
            @RequestBody(required = false) String rawBody,
            @RequestHeader Map<String, String> headers,
            HttpServletRequest request) {

        String clientIp = resolveClientIp(request);
        log.info("Received inbound webhook for provider='{}' from ip='{}'", provider, clientIp);

        InboundWebhookIngestResult result = webhookService.ingestWebhook(provider, null, rawBody, headers, clientIp);

        // Slack url_verification challenge handshake
        if (result.getChallenge() != null) {
            return ResponseEntity.ok(Map.of("challenge", result.getChallenge()));
        }

        if (!result.isAccepted()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(result.getMessage()));
        }

        return ResponseEntity.ok(ApiResponse.success(result.getMessage(), result));
    }

    @PostMapping("/instances/{instanceId}")
    public ResponseEntity<?> receiveInstanceWebhook(
            @PathVariable Long instanceId,
            @RequestParam(required = false, defaultValue = "GENERIC") String provider,
            @RequestBody(required = false) String rawBody,
            @RequestHeader Map<String, String> headers,
            HttpServletRequest request) {

        String clientIp = resolveClientIp(request);
        log.info("Received inbound webhook for instanceId={} (provider='{}') from ip='{}'", instanceId, provider, clientIp);

        InboundWebhookIngestResult result = webhookService.ingestWebhook(provider, instanceId, rawBody, headers, clientIp);

        if (result.getChallenge() != null) {
            return ResponseEntity.ok(Map.of("challenge", result.getChallenge()));
        }

        if (!result.isAccepted()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.error(result.getMessage()));
        }

        return ResponseEntity.ok(ApiResponse.success(result.getMessage(), result));
    }

    // ==========================================
    // 2. MANAGEMENT & OPERATIONAL VISIBILITY
    // ==========================================

    @GetMapping("/events")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN', 'SECURITY_ADMIN', 'AUDIT_ADMIN', 'COMPLIANCE_ADMIN', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<Page<InboundWebhookEventDto>>> listEvents(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) String provider,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        Page<InboundWebhookEventDto> events = webhookService.listEvents(principal, provider, status, page, size);
        return ResponseEntity.ok(ApiResponse.success("Inbound webhook events retrieved successfully", events));
    }

    @GetMapping("/events/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN', 'SECURITY_ADMIN', 'AUDIT_ADMIN', 'COMPLIANCE_ADMIN', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<InboundWebhookEventDto>> getEvent(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id) {

        InboundWebhookEventDto event = webhookService.getEvent(principal, id);
        return ResponseEntity.ok(ApiResponse.success("Inbound webhook event retrieved successfully", event));
    }

    @PostMapping("/events/{id}/replay")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN', 'SECURITY_ADMIN', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<InboundWebhookIngestResult>> replayEvent(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id) {

        InboundWebhookIngestResult result = webhookService.replayEvent(principal, id);
        return ResponseEntity.ok(ApiResponse.success("Inbound webhook event replayed successfully", result));
    }

    @GetMapping("/stats")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN', 'SECURITY_ADMIN', 'AUDIT_ADMIN', 'COMPLIANCE_ADMIN', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<InboundWebhookStatsDto>> getStats(
            @AuthenticationPrincipal UserPrincipal principal) {

        InboundWebhookStatsDto stats = webhookService.getStats(principal);
        return ResponseEntity.ok(ApiResponse.success("Inbound webhook statistics retrieved successfully", stats));
    }

    private String resolveClientIp(HttpServletRequest request) {
        if (request == null) return "unknown";
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isBlank()) {
            return xForwardedFor.split(",")[0].trim();
        }
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "unknown";
    }
}
