package com.hyrrapp.modules.support.technical.verification.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.verification.dto.*;
import com.hyrrapp.modules.support.technical.verification.service.ResolutionApprovalService;
import com.hyrrapp.modules.support.technical.verification.service.TechnicalResolutionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/technical/resolutions")
@RequiredArgsConstructor
public class TechnicalResolutionController {

    private final TechnicalResolutionService resolutionService;
    private final ResolutionApprovalService approvalService;

    @PostMapping
    @PreAuthorize("@supportSecurity.canManageResolutions()")
    public ResponseEntity<TechnicalResolutionResponse> createResolution(
            @Valid @RequestBody CreateTechnicalResolutionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        TechnicalResolutionResponse response = resolutionService.createResolution(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    @PreAuthorize("@supportSecurity.canViewResolutions()")
    public ResponseEntity<List<TechnicalResolutionResponse>> listResolutions(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String component,
            @RequestParam(required = false) String search,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(resolutionService.listResolutions(status, component, search, principal));
    }

    @GetMapping("/stats")
    @PreAuthorize("@supportSecurity.canViewResolutions()")
    public ResponseEntity<ResolutionStatsResponse> getStats(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(resolutionService.getStats(principal));
    }

    @GetMapping("/case/{caseId}")
    @PreAuthorize("@supportSecurity.canViewResolutions()")
    public ResponseEntity<List<TechnicalResolutionResponse>> getResolutionsForCase(
            @PathVariable String caseId) {
        return ResponseEntity.ok(resolutionService.getResolutionsForCase(caseId));
    }

    @GetMapping("/problem/{problemId}")
    @PreAuthorize("@supportSecurity.canViewResolutions()")
    public ResponseEntity<List<TechnicalResolutionResponse>> getResolutionsForProblem(
            @PathVariable Long problemId) {
        return ResponseEntity.ok(resolutionService.getResolutionsForProblem(problemId));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@supportSecurity.canViewResolutions()")
    public ResponseEntity<TechnicalResolutionResponse> getResolutionById(
            @PathVariable Long id) {
        return ResponseEntity.ok(resolutionService.getResolutionById(id));
    }

    @GetMapping("/ref/{reference}")
    @PreAuthorize("@supportSecurity.canViewResolutions()")
    public ResponseEntity<TechnicalResolutionResponse> getResolutionByReference(
            @PathVariable String reference) {
        return ResponseEntity.ok(resolutionService.getResolutionByReference(reference));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@supportSecurity.canManageResolutions()")
    public ResponseEntity<TechnicalResolutionResponse> updateResolution(
            @PathVariable Long id,
            @Valid @RequestBody UpdateTechnicalResolutionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(resolutionService.updateResolution(id, request, principal));
    }

    @PostMapping("/{id}/transition")
    @PreAuthorize("@supportSecurity.canManageResolutions()")
    public ResponseEntity<TechnicalResolutionResponse> transitionStatus(
            @PathVariable Long id,
            @Valid @RequestBody TransitionResolutionStatusRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(resolutionService.transitionStatus(id, request, principal));
    }

    @GetMapping("/{id}/events")
    @PreAuthorize("@supportSecurity.canViewResolutions()")
    public ResponseEntity<List<ResolutionEventResponse>> getEvents(
            @PathVariable Long id) {
        return ResponseEntity.ok(resolutionService.getEvents(id));
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("@supportSecurity.canApproveResolution()")
    public ResponseEntity<TechnicalResolutionResponse> approveResolution(
            @PathVariable Long id,
            @Valid @RequestBody ApproveResolutionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(approvalService.approveResolution(id, request, principal));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("@supportSecurity.canApproveResolution()")
    public ResponseEntity<TechnicalResolutionResponse> rejectResolution(
            @PathVariable Long id,
            @Valid @RequestBody RejectResolutionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(approvalService.rejectResolution(id, request, principal));
    }

    @PostMapping("/{id}/reopen")
    @PreAuthorize("@supportSecurity.canReopenResolution()")
    public ResponseEntity<TechnicalResolutionResponse> reopenResolution(
            @PathVariable Long id,
            @Valid @RequestBody ReopenResolutionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(approvalService.reopenResolution(id, request, principal));
    }

    @GetMapping("/{id}/reviews")
    @PreAuthorize("@supportSecurity.canViewResolutions()")
    public ResponseEntity<List<ResolutionReviewResponse>> getReviews(
            @PathVariable Long id) {
        return ResponseEntity.ok(approvalService.getReviews(id));
    }

    @GetMapping("/{id}/reopens")
    @PreAuthorize("@supportSecurity.canViewResolutions()")
    public ResponseEntity<List<ResolutionReopenResponse>> getReopens(
            @PathVariable Long id) {
        return ResponseEntity.ok(approvalService.getReopens(id));
    }
}

