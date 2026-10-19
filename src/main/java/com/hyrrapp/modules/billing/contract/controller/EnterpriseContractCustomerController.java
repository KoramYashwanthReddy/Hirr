package com.hyrrapp.modules.billing.contract.controller;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.contract.dto.*;
import com.hyrrapp.modules.billing.contract.service.EnterpriseContractLifecycleService;
import com.hyrrapp.modules.billing.contract.service.EnterpriseContractPricingService;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.permission.BillingPermission;
import com.hyrrapp.modules.billing.permission.BillingPermissionService;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequiredArgsConstructor
@Slf4j
public class EnterpriseContractCustomerController {

    private final EnterpriseContractLifecycleService lifecycleService;
    private final EnterpriseContractPricingService pricingService;
    private final BillingOwnershipGuard billingOwnershipGuard;
    private final BillingPermissionService permissionService;

    /**
     * Resolves subscription pricing for an organization, incorporating contract terms if active.
     */
    @GetMapping("/api/v1/organizations/{organizationId}/subscription-pricing")
    public ResponseEntity<ContractPricingBreakdownDto> getOrganizationSubscriptionPricing(
            @PathVariable Long organizationId,
            @RequestParam(required = false) Long planId,
            @RequestParam(required = false) Integer seatCount,
            @RequestParam(required = false) String currency,
            @RequestParam(required = false) BillingInterval billingInterval,
            Authentication auth) {

        billingOwnershipGuard.assertCompanyAccess(auth, organizationId);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);

        if (!billingOwnershipGuard.isPlatformAdmin(actor)) {
            permissionService.assertPermission(organizationId, actor.getId(), BillingPermission.BILLING_SUBSCRIPTION_VIEW);
        }

        ContractPricingBreakdownDto pricing = pricingService.resolveContractPricing(
                organizationId, planId, seatCount, currency, billingInterval, LocalDateTime.now());

        return ResponseEntity.ok(pricing);
    }

    /**
     * Retrieves the primary enterprise contract for an organization.
     */
    @GetMapping("/api/v1/organizations/{organizationId}/enterprise-contract")
    public ResponseEntity<EnterpriseContractDto> getOrganizationContract(
            @PathVariable Long organizationId,
            Authentication auth) {

        billingOwnershipGuard.assertCompanyAccess(auth, organizationId);
        User actor = billingOwnershipGuard.resolvePrincipal(auth);

        if (!billingOwnershipGuard.isPlatformAdmin(actor)) {
            permissionService.assertPermission(organizationId, actor.getId(), BillingPermission.CONTRACT_VIEW);
        }

        List<EnterpriseContractDto> contracts = lifecycleService.getContractsByCompany(organizationId, false);
        if (contracts.isEmpty()) {
            return ResponseEntity.noContent().build();
        }

        return ResponseEntity.ok(contracts.get(0));
    }

    /**
     * Retrieves specific contract details with tenant isolation (confidential notes masked).
     */
    @GetMapping("/api/v1/enterprise-contracts/{contractId}")
    public ResponseEntity<EnterpriseContractDto> getContract(
            @PathVariable Long contractId,
            Authentication auth) {

        EnterpriseContractDto contract = lifecycleService.getContractById(contractId, false);
        billingOwnershipGuard.assertCompanyAccess(auth, contract.getCompanyId());
        User actor = billingOwnershipGuard.resolvePrincipal(auth);

        if (!billingOwnershipGuard.isPlatformAdmin(actor)) {
            permissionService.assertPermission(contract.getCompanyId(), actor.getId(), BillingPermission.CONTRACT_VIEW);
        }

        return ResponseEntity.ok(contract);
    }

    /**
     * Retrieves approved and past versions of a company contract.
     */
    @GetMapping("/api/v1/enterprise-contracts/{contractId}/versions")
    public ResponseEntity<List<ContractVersionDto>> getContractVersions(
            @PathVariable Long contractId,
            Authentication auth) {

        EnterpriseContractDto contract = lifecycleService.getContractById(contractId, false);
        billingOwnershipGuard.assertCompanyAccess(auth, contract.getCompanyId());
        User actor = billingOwnershipGuard.resolvePrincipal(auth);

        if (!billingOwnershipGuard.isPlatformAdmin(actor)) {
            permissionService.assertPermission(contract.getCompanyId(), actor.getId(), BillingPermission.CONTRACT_VIEW);
        }

        return ResponseEntity.ok(lifecycleService.getVersions(contractId));
    }

    /**
     * Retrieves current pricing terms for a company contract.
     */
    @GetMapping("/api/v1/enterprise-contracts/{contractId}/pricing-terms")
    public ResponseEntity<ContractPricingBreakdownDto> getContractPricingTerms(
            @PathVariable Long contractId,
            @RequestParam(required = false) Integer seatCount,
            Authentication auth) {

        EnterpriseContractDto contract = lifecycleService.getContractById(contractId, false);
        billingOwnershipGuard.assertCompanyAccess(auth, contract.getCompanyId());
        User actor = billingOwnershipGuard.resolvePrincipal(auth);

        if (!billingOwnershipGuard.isPlatformAdmin(actor)) {
            permissionService.assertPermission(contract.getCompanyId(), actor.getId(), BillingPermission.CONTRACT_VIEW);
        }

        ContractPricingBreakdownDto breakdown = pricingService.calculatePricingForContract(
                contractId, seatCount, LocalDateTime.now());

        return ResponseEntity.ok(breakdown);
    }

    /**
     * Interactive pricing simulation/preview for contract customers.
     */
    @PostMapping("/api/v1/enterprise-contracts/{contractId}/pricing-preview")
    public ResponseEntity<ContractPricingBreakdownDto> previewContractPricing(
            @PathVariable Long contractId,
            @RequestBody(required = false) ContractPricingPreviewRequest request,
            Authentication auth) {

        EnterpriseContractDto contract = lifecycleService.getContractById(contractId, false);
        billingOwnershipGuard.assertCompanyAccess(auth, contract.getCompanyId());
        User actor = billingOwnershipGuard.resolvePrincipal(auth);

        if (!billingOwnershipGuard.isPlatformAdmin(actor)) {
            permissionService.assertPermission(contract.getCompanyId(), actor.getId(), BillingPermission.CONTRACT_VIEW);
        }

        Integer seats = (request != null && request.getSeatCount() != null) ? request.getSeatCount() : contract.getCommittedSeats();
        LocalDateTime evalTime = (request != null && request.getEvaluationTime() != null) ? request.getEvaluationTime() : LocalDateTime.now();

        ContractPricingBreakdownDto breakdown = pricingService.calculatePricingForContract(contractId, seats, evalTime);
        return ResponseEntity.ok(breakdown);
    }

    /**
     * Retrieves company contract documents.
     */
    @GetMapping("/api/v1/enterprise-contracts/{contractId}/documents")
    public ResponseEntity<List<ContractDocumentDto>> getContractDocuments(
            @PathVariable Long contractId,
            Authentication auth) {

        EnterpriseContractDto contract = lifecycleService.getContractById(contractId, false);
        billingOwnershipGuard.assertCompanyAccess(auth, contract.getCompanyId());
        User actor = billingOwnershipGuard.resolvePrincipal(auth);

        if (!billingOwnershipGuard.isPlatformAdmin(actor)) {
            permissionService.assertPermission(contract.getCompanyId(), actor.getId(), BillingPermission.CONTRACT_VIEW);
        }

        return ResponseEntity.ok(lifecycleService.getDocuments(contractId));
    }
}
