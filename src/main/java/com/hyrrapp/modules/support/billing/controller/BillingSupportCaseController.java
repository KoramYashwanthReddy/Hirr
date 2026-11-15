package com.hyrrapp.modules.support.billing.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.*;
import com.hyrrapp.modules.support.billing.service.BillingSupportCaseService;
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
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/billing/cases")
@RequiredArgsConstructor
public class BillingSupportCaseController {

    private final BillingSupportCaseService caseService;

    @PostMapping
    @PreAuthorize("@supportSecurity.canManageBillingCases()")
    public ResponseEntity<BillingCaseResponse> createCase(
            @Valid @RequestBody CreateBillingCaseRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        BillingCaseResponse response = caseService.createCase(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    @PreAuthorize("@supportSecurity.canViewBillingCases()")
    public ResponseEntity<Page<BillingCaseResponse>> searchCases(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String specialistId,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {

        Sort sort = direction.equalsIgnoreCase("asc") ? Sort.by(sortBy).ascending() : Sort.by(sortBy).descending();
        Pageable pageable = PageRequest.of(page, size, sort);
        Page<BillingCaseResponse> result = caseService.searchCases(query, category, status, priority, specialistId, companyId, userId, pageable);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/stats")
    @PreAuthorize("@supportSecurity.canViewBillingCases()")
    public ResponseEntity<BillingCaseStatsDto> getCaseStats() {
        return ResponseEntity.ok(caseService.getCaseStats());
    }

    @GetMapping("/{id}")
    @PreAuthorize("@supportSecurity.canViewBillingCases()")
    public ResponseEntity<BillingCaseResponse> getCaseById(@PathVariable Long id) {
        return ResponseEntity.ok(caseService.getCaseById(id));
    }

    @PostMapping("/{id}/assign")
    @PreAuthorize("@supportSecurity.canManageBillingCases()")
    public ResponseEntity<BillingCaseResponse> assignCase(
            @PathVariable Long id,
            @Valid @RequestBody AssignBillingCaseRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(caseService.assignCase(id, request, principal));
    }

    @PostMapping("/{id}/transition")
    @PreAuthorize("@supportSecurity.canManageBillingCases()")
    public ResponseEntity<BillingCaseResponse> transitionStatus(
            @PathVariable Long id,
            @Valid @RequestBody TransitionBillingCaseRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(caseService.transitionStatus(id, request, principal));
    }

    @PostMapping("/{id}/resolve")
    @PreAuthorize("@supportSecurity.canResolveBillingCase()")
    public ResponseEntity<BillingCaseResponse> resolveCase(
            @PathVariable Long id,
            @Valid @RequestBody ResolveBillingCaseRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(caseService.resolveCase(id, request, principal));
    }

    @PostMapping("/{id}/reopen")
    @PreAuthorize("@supportSecurity.canManageBillingCases()")
    public ResponseEntity<BillingCaseResponse> reopenCase(
            @PathVariable Long id,
            @Valid @RequestBody ReopenBillingCaseRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(caseService.reopenCase(id, request, principal));
    }

    @GetMapping("/{id}/events")
    @PreAuthorize("@supportSecurity.canViewBillingCases()")
    public ResponseEntity<List<BillingCaseEventResponse>> getCaseEvents(@PathVariable Long id) {
        return ResponseEntity.ok(caseService.getCaseEvents(id));
    }
}
