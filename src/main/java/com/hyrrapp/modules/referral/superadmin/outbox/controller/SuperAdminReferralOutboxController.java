package com.hyrrapp.modules.referral.superadmin.outbox.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.automation.enums.OutboxStatus;
import com.hyrrapp.modules.referral.outbox.dto.ReferralOutboxEventItemDto;
import com.hyrrapp.modules.referral.outbox.dto.ReferralOutboxMetricsDto;
import com.hyrrapp.modules.referral.outbox.dto.ReplayOutboxEventRequest;
import com.hyrrapp.modules.referral.outbox.dto.ReplayOutboxEventResponse;
import com.hyrrapp.modules.referral.outbox.service.ReferralOutboxRecoveryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/**
 * Super Admin REST Controller for Referral Transactional Outbox,
 * Failure Diagnostics, and Controlled Event Replay (Module 92).
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/superadmin/referrals/outbox", "/api/superadmin/referrals/outbox"})
@RequiredArgsConstructor
@PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('SYSTEM_ADMIN') or hasRole('ADMIN') or hasAuthority('REFERRAL_SYSTEM_MANAGE')")
public class SuperAdminReferralOutboxController {

    private final ReferralOutboxRecoveryService outboxRecoveryService;

    @GetMapping("/metrics")
    public ResponseEntity<ApiResponse<ReferralOutboxMetricsDto>> getOutboxMetrics() {
        ReferralOutboxMetricsDto metrics = outboxRecoveryService.getMetrics();
        return ResponseEntity.ok(ApiResponse.success("Referral outbox telemetry retrieved successfully", metrics));
    }

    @GetMapping("/events")
    public ResponseEntity<ApiResponse<Page<ReferralOutboxEventItemDto>>> getOutboxEvents(
            @RequestParam(required = false) OutboxStatus status,
            @RequestParam(required = false) String eventType,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        Page<ReferralOutboxEventItemDto> events = outboxRecoveryService.getOutboxEvents(status, eventType, pageable);
        return ResponseEntity.ok(ApiResponse.success("Outbox events retrieved successfully", events));
    }

    @PostMapping("/events/{eventId}/replay")
    public ResponseEntity<ApiResponse<ReplayOutboxEventResponse>> replayEvent(
            @PathVariable String eventId,
            @Valid @RequestBody(required = false) ReplayOutboxEventRequest request,
            Authentication authentication
    ) {
        String reason = request != null ? request.getReason() : "Operator manual replay";
        log.info("REST: Replaying poisoned outbox eventId=[{}] reason=[{}]", eventId, reason);
        ReplayOutboxEventResponse response = outboxRecoveryService.replayEvent(eventId, reason, authentication);
        return ResponseEntity.ok(ApiResponse.success("Outbox event queued for replay successfully", response));
    }
}

