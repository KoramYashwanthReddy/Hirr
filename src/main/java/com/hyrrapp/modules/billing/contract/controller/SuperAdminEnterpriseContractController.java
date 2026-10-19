package com.hyrrapp.modules.billing.contract.controller;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.contract.domain.ContractStatus;
import com.hyrrapp.modules.billing.contract.dto.*;
import com.hyrrapp.modules.billing.contract.service.EnterpriseContractLifecycleService;
import com.hyrrapp.modules.billing.contract.service.EnterpriseContractPricingService;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/enterprise-contracts")
@RequiredArgsConstructor
@Slf4j
public class SuperAdminEnterpriseContractController {

    private final EnterpriseContractLifecycleService lifecycleService;
    private final EnterpriseContractPricingService pricingService;
    private final BillingOwnershipGuard billingOwnershipGuard;

    /**
     * Operational summary metrics for enterprise contracts dashboard.
     */
    @GetMapping("/summary")
    public ResponseEntity<ContractDashboardSummaryDto> getSummary(Authentication auth) {
        billingOwnershipGuard.assertPlatformAdmin(auth);
        return ResponseEntity.ok(lifecycleService.getDashboardSummary());
    }

    /**
     * Search and list enterprise contracts across all tenants.
     */
    @GetMapping
    public ResponseEntity<Page<EnterpriseContractDto>> listContracts(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) ContractStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication auth) {

        billingOwnershipGuard.assertPlatformAdmin(auth);
        Pageable pageable = PageRequest.of(page, size);
        return ResponseEntity.ok(lifecycleService.searchContracts(companyId, status, search, pageable, true));
    }

    /**
     * Queue of contracts pending review or formal approval.
     */
    @GetMapping("/pending-approval")
    public ResponseEntity<Page<EnterpriseContractDto>> getPendingApprovals(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication auth) {

        billingOwnershipGuard.assertPlatformAdmin(auth);
        return ResponseEntity.ok(lifecycleService.getPendingApprovals(PageRequest.of(page, size)));
    }

    /**
     * Contracts expiring within N days.
     */
    @GetMapping("/expiring")
    public ResponseEntity<List<EnterpriseContractDto>> getExpiringContracts(
            @RequestParam(defaultValue = "30") int daysAhead,
            Authentication auth) {

        billingOwnershipGuard.assertPlatformAdmin(auth);
        return ResponseEntity.ok(lifecycleService.getExpiringContracts(daysAhead));
    }

    /**
     * Get single contract with full internal details and notes.
     */
    @GetMapping("/{contractId}")
    public ResponseEntity<EnterpriseContractDto> getContract(
            @PathVariable Long contractId,
            Authentication auth) {

        billingOwnershipGuard.assertPlatformAdmin(auth);
        return ResponseEntity.ok(lifecycleService.getContractById(contractId, true));
    }

    /**
     * Create a new draft enterprise contract.
     */
    @PostMapping
    public ResponseEntity<EnterpriseContractDto> createContract(
            @Valid @RequestBody CreateContractRequest request,
            Authentication auth) {

        billingOwnershipGuard.assertPlatformAdmin(auth);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        EnterpriseContractDto created = lifecycleService.createDraft(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * Update an existing draft enterprise contract.
     */
    @PutMapping("/{contractId}")
    public ResponseEntity<EnterpriseContractDto> updateContract(
            @PathVariable Long contractId,
            @Valid @RequestBody UpdateContractRequest request,
            Authentication auth) {

        billingOwnershipGuard.assertPlatformAdmin(auth);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        return ResponseEntity.ok(lifecycleService.updateDraft(contractId, request, actor));
    }

    /**
     * Submit draft contract for formal approval.
     */
    @PostMapping("/{contractId}/submit")
    public ResponseEntity<EnterpriseContractDto> submitForApproval(
            @PathVariable Long contractId,
            @RequestBody(required = false) SubmitContractRequest request,
            Authentication auth) {

        billingOwnershipGuard.assertPlatformAdmin(auth);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        return ResponseEntity.ok(lifecycleService.submitForApproval(contractId, request, actor));
    }

    /**
     * Review contract with feedback / change request.
     */
    @PostMapping("/{contractId}/review")
    public ResponseEntity<EnterpriseContractDto> reviewContract(
            @PathVariable Long contractId,
            @Valid @RequestBody ReviewContractRequest request,
            Authentication auth) {

        billingOwnershipGuard.assertPlatformAdmin(auth);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        return ResponseEntity.ok(lifecycleService.reviewContract(contractId, request, actor));
    }

    /**
     * Approve contract (enforces separation of duties: creator cannot self-approve).
     */
    @PostMapping("/{contractId}/approve")
    public ResponseEntity<EnterpriseContractDto> approveContract(
            @PathVariable Long contractId,
            @RequestBody(required = false) ApproveContractRequest request,
            Authentication auth) {

        billingOwnershipGuard.assertPlatformAdmin(auth);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        return ResponseEntity.ok(lifecycleService.approveContract(contractId, request, actor));
    }

    /**
     * Reject contract with documented reason.
     */
    @PostMapping("/{contractId}/reject")
    public ResponseEntity<EnterpriseContractDto> rejectContract(
            @PathVariable Long contractId,
            @Valid @RequestBody RejectContractRequest request,
            Authentication auth) {

        billingOwnershipGuard.assertPlatformAdmin(auth);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        return ResponseEntity.ok(lifecycleService.rejectContract(contractId, request, actor));
    }

    /**
     * Publish approved version as authoritative commercial terms.
     */
    @PostMapping("/{contractId}/publish")
    public ResponseEntity<EnterpriseContractDto> publishVersion(
            @PathVariable Long contractId,
            @RequestParam Long versionId,
            Authentication auth) {

        billingOwnershipGuard.assertPlatformAdmin(auth);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        return ResponseEntity.ok(lifecycleService.publishVersion(contractId, versionId, actor));
    }

    /**
     * Suspend an active contract.
     */
    @PostMapping("/{contractId}/suspend")
    public ResponseEntity<EnterpriseContractDto> suspendContract(
            @PathVariable Long contractId,
            @Valid @RequestBody SuspendContractRequest request,
            Authentication auth) {

        billingOwnershipGuard.assertPlatformAdmin(auth);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        return ResponseEntity.ok(lifecycleService.suspendContract(contractId, request, actor));
    }

    /**
     * Resume a suspended contract.
     */
    @PostMapping("/{contractId}/resume")
    public ResponseEntity<EnterpriseContractDto> resumeContract(
            @PathVariable Long contractId,
            Authentication auth) {

        billingOwnershipGuard.assertPlatformAdmin(auth);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        return ResponseEntity.ok(lifecycleService.resumeContract(contractId, actor));
    }

    /**
     * Terminate contract.
     */
    @PostMapping("/{contractId}/terminate")
    public ResponseEntity<EnterpriseContractDto> terminateContract(
            @PathVariable Long contractId,
            @Valid @RequestBody TerminateContractRequest request,
            Authentication auth) {

        billingOwnershipGuard.assertPlatformAdmin(auth);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        return ResponseEntity.ok(lifecycleService.terminateContract(contractId, request, actor));
    }

    /**
     * Cancel draft or pending contract.
     */
    @PostMapping("/{contractId}/cancel")
    public ResponseEntity<EnterpriseContractDto> cancelContract(
            @PathVariable Long contractId,
            @RequestParam(required = false, defaultValue = "Cancelled by administrator") String reason,
            Authentication auth) {

        billingOwnershipGuard.assertPlatformAdmin(auth);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        return ResponseEntity.ok(lifecycleService.cancelContract(contractId, reason, actor));
    }

    /**
     * List all version records for a contract.
     */
    @GetMapping("/{contractId}/versions")
    public ResponseEntity<List<ContractVersionDto>> getVersions(
            @PathVariable Long contractId,
            Authentication auth) {

        billingOwnershipGuard.assertPlatformAdmin(auth);
        return ResponseEntity.ok(lifecycleService.getVersions(contractId));
    }

    /**
     * Get specific version terms.
     */
    @GetMapping("/{contractId}/versions/{versionId}")
    public ResponseEntity<ContractVersionDto> getVersion(
            @PathVariable Long contractId,
            @PathVariable Long versionId,
            Authentication auth) {

        billingOwnershipGuard.assertPlatformAdmin(auth);
        return ResponseEntity.ok(lifecycleService.getVersion(contractId, versionId));
    }

    /**
     * Create an amendment version for an existing contract.
     */
    @PostMapping("/{contractId}/versions")
    public ResponseEntity<ContractVersionDto> createAmendment(
            @PathVariable Long contractId,
            @Valid @RequestBody CreateContractVersionRequest request,
            Authentication auth) {

        billingOwnershipGuard.assertPlatformAdmin(auth);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        ContractVersionDto created = lifecycleService.createAmendmentVersion(contractId, request, actor);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * Audit history for contract.
     */
    @GetMapping("/{contractId}/history")
    public ResponseEntity<List<ContractHistoryDto>> getHistory(
            @PathVariable Long contractId,
            Authentication auth) {

        billingOwnershipGuard.assertPlatformAdmin(auth);
        return ResponseEntity.ok(lifecycleService.getHistory(contractId));
    }

    /**
     * Documents associated with contract.
     */
    @GetMapping("/{contractId}/documents")
    public ResponseEntity<List<ContractDocumentDto>> getDocuments(
            @PathVariable Long contractId,
            Authentication auth) {

        billingOwnershipGuard.assertPlatformAdmin(auth);
        return ResponseEntity.ok(lifecycleService.getDocuments(contractId));
    }

    /**
     * Upload / associate document with contract.
     */
    @PostMapping("/{contractId}/documents")
    public ResponseEntity<ContractDocumentDto> uploadDocument(
            @PathVariable Long contractId,
            @RequestParam String documentName,
            @RequestParam(required = false, defaultValue = "AGREEMENT") String documentType,
            @RequestParam String fileUrl,
            @RequestParam(required = false) Long fileSizeBytes,
            Authentication auth) {

        billingOwnershipGuard.assertPlatformAdmin(auth);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);
        ContractDocumentDto doc = lifecycleService.uploadDocument(contractId, documentName, documentType, fileUrl, fileSizeBytes, actor);
        return ResponseEntity.status(HttpStatus.CREATED).body(doc);
    }

    /**
     * Renewal terms preview for contract.
     */
    @GetMapping("/{contractId}/renewal-preview")
    public ResponseEntity<ContractRenewalPreviewDto> previewRenewal(
            @PathVariable Long contractId,
            Authentication auth) {

        billingOwnershipGuard.assertPlatformAdmin(auth);
        return ResponseEntity.ok(pricingService.previewRenewal(contractId));
    }

    /**
     * Pricing preview calculation.
     */
    @PostMapping("/{contractId}/pricing-preview")
    public ResponseEntity<ContractPricingBreakdownDto> previewPricing(
            @PathVariable Long contractId,
            @RequestBody(required = false) ContractPricingPreviewRequest request,
            Authentication auth) {

        billingOwnershipGuard.assertPlatformAdmin(auth);
        Integer seats = (request != null) ? request.getSeatCount() : null;
        LocalDateTime evalTime = (request != null && request.getEvaluationTime() != null)
                ? request.getEvaluationTime() : LocalDateTime.now();

        return ResponseEntity.ok(pricingService.calculatePricingForContract(contractId, seats, evalTime));
    }
}
