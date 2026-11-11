package com.hyrrapp.modules.referral.event.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.event.dto.*;
import com.hyrrapp.modules.referral.event.service.RecruitmentEventProcessingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/admin/recruitment-events")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class RecruitmentEventAdminController {

    private final RecruitmentEventProcessingService eventProcessingService;

    @GetMapping("/metrics")
    public ResponseEntity<ApiResponse<RecruitmentEventMetricsDto>> getMetrics(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        log.info("Admin {} requesting recruitment event metrics", principal != null ? principal.getId() : "system");
        RecruitmentEventMetricsDto metrics = eventProcessingService.getMetrics(principal);
        return ResponseEntity.ok(ApiResponse.success(metrics));
    }

    @GetMapping("/failures")
    public ResponseEntity<ApiResponse<Page<RecruitmentEventFailureDto>>> getFailures(
            @RequestParam(required = false) Boolean resolved,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        log.info("Admin {} requesting recruitment event failures: resolved={}, page={}, size={}",
                principal != null ? principal.getId() : "system", resolved, page, size);
        Page<RecruitmentEventFailureDto> failures = eventProcessingService.getFailures(
                resolved,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")),
                principal
        );
        return ResponseEntity.ok(ApiResponse.success(failures));
    }

    @GetMapping("/failures/{id}")
    public ResponseEntity<ApiResponse<RecruitmentEventFailureDto>> getFailureById(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        log.info("Admin {} inspecting recruitment event failure details: id={}",
                principal != null ? principal.getId() : "system", id);
        RecruitmentEventFailureDto failure = eventProcessingService.getFailureById(id, principal);
        return ResponseEntity.ok(ApiResponse.success(failure));
    }

    @PostMapping("/failures/{id}/retry")
    public ResponseEntity<ApiResponse<RetryEventResponseDto>> retryFailure(
            @PathVariable Long id,
            @Valid @RequestBody(required = false) RetryEventRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        log.info("Admin {} triggering retry for recruitment event failure: id={}",
                principal != null ? principal.getId() : "system", id);
        RetryEventResponseDto result = eventProcessingService.retryFailure(id, request, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PostMapping("/dispatch-pending")
    public ResponseEntity<ApiResponse<ManualDispatchResponseDto>> dispatchPending(
            @RequestParam(defaultValue = "50") int batchSize,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        log.info("Admin {} triggering on-demand dispatch of pending recruitment events: batchSize={}",
                principal != null ? principal.getId() : "system", batchSize);
        ManualDispatchResponseDto result = eventProcessingService.dispatchPendingEvents(batchSize, principal);
        return ResponseEntity.ok(ApiResponse.success(result));
    }
}

