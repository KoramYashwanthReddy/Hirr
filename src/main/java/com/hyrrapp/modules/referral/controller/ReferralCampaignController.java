package com.hyrrapp.modules.referral.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.service.ReferralCampaignLifecycleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

/**
 * REST API Controller for Module 10: Enterprise Referral Campaign Lifecycle Management.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/referrals/campaigns")
@RequiredArgsConstructor
public class ReferralCampaignController {

    private final ReferralCampaignLifecycleService campaignLifecycleService;

    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralCampaignDto>> createCampaign(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody ReferralCampaignCreateRequest request) {

        log.info("Received request to create referral campaign name='{}', companyId={}", request.getName(), companyId);
        ReferralCampaignDto created = campaignLifecycleService.createCampaign(authentication, companyId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(created));
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Page<ReferralCampaignDto>>> listCampaigns(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) ReferralCampaignStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long jobId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") Sort.Direction direction) {

        int clampedSize = Math.max(1, Math.min(size, 100));
        Pageable pageable = PageRequest.of(page, clampedSize, Sort.by(direction, sortBy));

        Page<ReferralCampaignDto> campaigns = (jobId == null)
                ? campaignLifecycleService.listCampaigns(authentication, companyId, status, search, pageable)
                : campaignLifecycleService.listCampaigns(authentication, companyId, status, search, jobId, pageable);

        return ResponseEntity.ok(ApiResponse.success(campaigns));
    }

    @GetMapping("/workspace-summary")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RecruiterReferralWorkspaceSummaryDto>> getWorkspaceSummary(
            Authentication authentication,
            @RequestParam(required = false) Long companyId) {

        RecruiterReferralWorkspaceSummaryDto summary = campaignLifecycleService.getWorkspaceSummary(authentication, companyId);
        return ResponseEntity.ok(ApiResponse.success(summary));
    }

    @GetMapping("/{id}/participation")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralCampaignParticipationSummaryDto>> getCampaignParticipationSummary(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @PathVariable Long id) {

        ReferralCampaignParticipationSummaryDto summary = campaignLifecycleService.getCampaignParticipationSummary(
                authentication, companyId, id);
        return ResponseEntity.ok(ApiResponse.success(summary));
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralCampaignDto>> getCampaignById(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @PathVariable Long id) {

        ReferralCampaignDto dto = campaignLifecycleService.getCampaignById(authentication, companyId, id);
        return ResponseEntity.ok(ApiResponse.success(dto));
    }

    @PutMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralCampaignDto>> updateCampaign(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @PathVariable Long id,
            @Valid @RequestBody ReferralCampaignUpdateRequest request) {

        log.info("Received request to update campaign id={}, companyId={}", id, companyId);
        ReferralCampaignDto updated = campaignLifecycleService.updateCampaign(authentication, companyId, id, request);
        return ResponseEntity.ok(ApiResponse.success(updated));
    }

    @GetMapping("/{id}/activation-readiness")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralCampaignActivationReadinessDto>> evaluateActivationReadiness(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @PathVariable Long id) {

        ReferralCampaignActivationReadinessDto readiness = campaignLifecycleService.evaluateActivationReadiness(
                authentication, companyId, id);
        return ResponseEntity.ok(ApiResponse.success(readiness));
    }

    @PostMapping("/{id}/transition")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralCampaignDto>> transitionCampaignState(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @PathVariable Long id,
            @Valid @RequestBody ReferralCampaignTransitionRequest request) {

        log.info("Received request to transition campaign id={} to {}", id, request.getToStatus());
        ReferralCampaignDto transitioned = campaignLifecycleService.transitionCampaignState(
                authentication, companyId, id, request);
        return ResponseEntity.ok(ApiResponse.success(transitioned));
    }

    @PostMapping("/{id}/schedule")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralCampaignDto>> scheduleCampaign(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @PathVariable Long id,
            @RequestParam LocalDateTime scheduledStartDate,
            @RequestParam(required = false) LocalDateTime scheduledEndDate) {

        log.info("Scheduling campaign id={} for start={}", id, scheduledStartDate);
        ReferralCampaignDto scheduled = campaignLifecycleService.scheduleCampaign(
                authentication, companyId, id, scheduledStartDate, scheduledEndDate);
        return ResponseEntity.ok(ApiResponse.success(scheduled));
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralCampaignDto>> activateCampaign(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @PathVariable Long id) {

        log.info("Activating campaign id={}, companyId={}", id, companyId);
        ReferralCampaignDto activated = campaignLifecycleService.activateCampaign(authentication, companyId, id);
        return ResponseEntity.ok(ApiResponse.success(activated));
    }

    @PostMapping("/{id}/pause")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralCampaignDto>> pauseCampaign(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @PathVariable Long id,
            @RequestParam(required = false) String reason) {

        log.info("Pausing campaign id={}, companyId={}", id, companyId);
        ReferralCampaignDto paused = campaignLifecycleService.pauseCampaign(authentication, companyId, id, reason);
        return ResponseEntity.ok(ApiResponse.success(paused));
    }

    @PostMapping("/{id}/resume")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralCampaignDto>> resumeCampaign(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @PathVariable Long id) {

        log.info("Resuming campaign id={}, companyId={}", id, companyId);
        ReferralCampaignDto resumed = campaignLifecycleService.resumeCampaign(authentication, companyId, id);
        return ResponseEntity.ok(ApiResponse.success(resumed));
    }

    @PostMapping("/{id}/close")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralCampaignDto>> closeCampaign(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @PathVariable Long id,
            @RequestParam(required = false) String reason) {

        log.info("Closing campaign id={}, companyId={}", id, companyId);
        ReferralCampaignDto closed = campaignLifecycleService.closeCampaign(authentication, companyId, id, reason);
        return ResponseEntity.ok(ApiResponse.success(closed));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralCampaignDto>> cancelCampaign(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @PathVariable Long id,
            @RequestParam String reason) {

        log.info("Cancelling campaign id={}, companyId={}", id, companyId);
        ReferralCampaignDto cancelled = campaignLifecycleService.cancelCampaign(authentication, companyId, id, reason);
        return ResponseEntity.ok(ApiResponse.success(cancelled));
    }

    @PostMapping("/{id}/archive")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralCampaignDto>> archiveCampaign(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @PathVariable Long id) {

        log.info("Archiving campaign id={}, companyId={}", id, companyId);
        ReferralCampaignDto archived = campaignLifecycleService.archiveCampaign(authentication, companyId, id);
        return ResponseEntity.ok(ApiResponse.success(archived));
    }

    @GetMapping("/{id}/history")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Page<ReferralCampaignLifecycleHistoryDto>>> getCampaignLifecycleHistory(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        int clampedSize = Math.max(1, Math.min(size, 100));
        Pageable pageable = PageRequest.of(page, clampedSize, Sort.by(Sort.Direction.DESC, "transitionTimestamp"));

        Page<ReferralCampaignLifecycleHistoryDto> history = campaignLifecycleService.getCampaignLifecycleHistory(
                authentication, companyId, id, pageable);

        return ResponseEntity.ok(ApiResponse.success(history));
    }

    @PostMapping("/scheduler/sweep")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralCampaignSchedulerSweepResultDto>> triggerSchedulerSweep(
            Authentication authentication,
            @RequestParam(required = false) Long companyId) {

        log.info("Executing on-demand campaign lifecycle scheduler sweep");
        ReferralCampaignSchedulerSweepResultDto result = campaignLifecycleService.runScheduledLifecycleSweep(
                authentication, companyId);
        return ResponseEntity.ok(ApiResponse.success(result));
    }
}

