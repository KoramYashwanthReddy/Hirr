package com.hyrrapp.modules.billing.exception.controller;

import com.hyrrapp.modules.billing.exception.domain.SubscriptionExceptionCategory;
import com.hyrrapp.modules.billing.exception.domain.SubscriptionExceptionStatus;
import com.hyrrapp.modules.billing.exception.dto.*;
import com.hyrrapp.modules.billing.exception.service.SubscriptionExceptionLifecycleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/subscription-exceptions")
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
public class SuperAdminSubscriptionExceptionController {

    private final SubscriptionExceptionLifecycleService lifecycleService;

    @GetMapping("/summary")
    public ResponseEntity<SubscriptionExceptionDashboardSummaryDto> getSummary(Authentication auth) {
        SubscriptionExceptionDashboardSummaryDto summary = lifecycleService.getDashboardSummary(auth);
        return ResponseEntity.ok(summary);
    }

    @GetMapping
    public ResponseEntity<Page<SubscriptionExceptionDto>> listExceptions(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) SubscriptionExceptionStatus status,
            @RequestParam(required = false) SubscriptionExceptionCategory category,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Authentication auth) {
        Pageable pageable = PageRequest.of(page, size);
        Page<SubscriptionExceptionDto> result = lifecycleService.listExceptions(companyId, status, category, search, pageable, auth);
        return ResponseEntity.ok(result);
    }

    @PostMapping
    public ResponseEntity<SubscriptionExceptionDto> createException(
            @Valid @RequestBody CreateSubscriptionExceptionRequest request,
            Authentication auth) {
        SubscriptionExceptionDto created = lifecycleService.createExceptionDraft(request, auth);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/{exceptionId}")
    public ResponseEntity<SubscriptionExceptionDto> getException(
            @PathVariable Long exceptionId,
            Authentication auth) {
        SubscriptionExceptionDto dto = lifecycleService.getExceptionById(exceptionId, auth);
        return ResponseEntity.ok(dto);
    }

    @PutMapping("/{exceptionId}")
    public ResponseEntity<SubscriptionExceptionDto> updateDraft(
            @PathVariable Long exceptionId,
            @Valid @RequestBody UpdateSubscriptionExceptionRequest request,
            Authentication auth) {
        SubscriptionExceptionDto updated = lifecycleService.updateExceptionDraft(exceptionId, request, auth);
        return ResponseEntity.ok(updated);
    }

    @PostMapping("/{exceptionId}/submit")
    public ResponseEntity<SubscriptionExceptionDto> submitException(
            @PathVariable Long exceptionId,
            @RequestBody(required = false) SubmitSubscriptionExceptionRequest request,
            Authentication auth) {
        SubscriptionExceptionDto submitted = lifecycleService.submitForApproval(exceptionId, request, auth);
        return ResponseEntity.ok(submitted);
    }

    @PostMapping("/{exceptionId}/review")
    public ResponseEntity<SubscriptionExceptionDto> reviewException(
            @PathVariable Long exceptionId,
            @Valid @RequestBody ReviewSubscriptionExceptionRequest request,
            Authentication auth) {
        SubscriptionExceptionDto reviewed = lifecycleService.reviewException(exceptionId, request, auth);
        return ResponseEntity.ok(reviewed);
    }

    @PostMapping("/{exceptionId}/approve")
    public ResponseEntity<SubscriptionExceptionDto> approveException(
            @PathVariable Long exceptionId,
            @RequestBody(required = false) ApproveSubscriptionExceptionRequest request,
            Authentication auth) {
        SubscriptionExceptionDto approved = lifecycleService.approveException(exceptionId, request, auth);
        return ResponseEntity.ok(approved);
    }

    @PostMapping("/{exceptionId}/reject")
    public ResponseEntity<SubscriptionExceptionDto> rejectException(
            @PathVariable Long exceptionId,
            @Valid @RequestBody RejectSubscriptionExceptionRequest request,
            Authentication auth) {
        SubscriptionExceptionDto rejected = lifecycleService.rejectException(exceptionId, request, auth);
        return ResponseEntity.ok(rejected);
    }

    @PostMapping("/{exceptionId}/revoke")
    public ResponseEntity<SubscriptionExceptionDto> revokeException(
            @PathVariable Long exceptionId,
            @Valid @RequestBody RevokeSubscriptionExceptionRequest request,
            Authentication auth) {
        SubscriptionExceptionDto revoked = lifecycleService.revokeException(exceptionId, request, auth);
        return ResponseEntity.ok(revoked);
    }

    @PostMapping("/{exceptionId}/retry-application")
    public ResponseEntity<SubscriptionExceptionDto> retryApplication(
            @PathVariable Long exceptionId,
            Authentication auth) {
        SubscriptionExceptionDto retried = lifecycleService.retryApplication(exceptionId, auth);
        return ResponseEntity.ok(retried);
    }

    @GetMapping("/{exceptionId}/approvals")
    public ResponseEntity<List<SubscriptionExceptionApprovalDto>> getApprovals(
            @PathVariable Long exceptionId,
            Authentication auth) {
        List<SubscriptionExceptionApprovalDto> list = lifecycleService.getExceptionApprovals(exceptionId, auth);
        return ResponseEntity.ok(list);
    }

    @GetMapping("/{exceptionId}/history")
    public ResponseEntity<List<SubscriptionExceptionHistoryDto>> getHistory(
            @PathVariable Long exceptionId,
            Authentication auth) {
        List<SubscriptionExceptionHistoryDto> list = lifecycleService.getExceptionHistory(exceptionId, auth);
        return ResponseEntity.ok(list);
    }

    @PostMapping("/preview")
    public ResponseEntity<SubscriptionExceptionPreviewResponse> previewException(
            @Valid @RequestBody SubscriptionExceptionPreviewRequest request,
            Authentication auth) {
        SubscriptionExceptionPreviewResponse preview = lifecycleService.previewException(request, auth);
        return ResponseEntity.ok(preview);
    }
}
