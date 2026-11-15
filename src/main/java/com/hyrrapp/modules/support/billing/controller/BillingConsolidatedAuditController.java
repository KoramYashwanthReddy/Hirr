package com.hyrrapp.modules.support.billing.controller;

import com.hyrrapp.modules.support.billing.dto.BillingConsolidatedAuditDto;
import com.hyrrapp.modules.support.billing.service.BillingConsolidatedAuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/v1/support/billing/audits")
@RequiredArgsConstructor
public class BillingConsolidatedAuditController {

    private final BillingConsolidatedAuditService auditService;

    @GetMapping
    @PreAuthorize("@supportSecurityEvaluator.canViewBillingAudit()")
    public ResponseEntity<Page<BillingConsolidatedAuditDto>> searchAuditEvents(
            @RequestParam(required = false) Long billingCaseId,
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false) String actorId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return ResponseEntity.ok(auditService.searchAuditEvents(
                billingCaseId, eventType, actorId, startDate, endDate, query, pageable));
    }

    @GetMapping("/cases/{caseId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewBillingAudit()")
    public ResponseEntity<List<BillingConsolidatedAuditDto>> getAuditsByCaseId(
            @PathVariable Long caseId) {
        return ResponseEntity.ok(auditService.getAuditsByCaseId(caseId));
    }

    @GetMapping("/verifications/{verificationId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewBillingAudit()")
    public ResponseEntity<List<BillingConsolidatedAuditDto>> getAuditsByVerificationId(
            @PathVariable Long verificationId) {
        return ResponseEntity.ok(auditService.getAuditsByVerificationId(verificationId));
    }
}
