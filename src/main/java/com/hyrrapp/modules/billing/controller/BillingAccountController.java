package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.billing.domain.exception.TenantAccessViolationException;
import com.hyrrapp.modules.billing.dto.BillingAccountDto;
import com.hyrrapp.modules.billing.dto.BillingMemberDto;
import com.hyrrapp.modules.billing.dto.UpdateBillingContactRequest;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entity.InvoiceEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.service.BillingAccountService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Objects;

/**
 * Customer and Tenant Billing Account Controller.
 * Provides self-service billing management for Individual users and Company organizations
 * with strict server-side authorization and IDOR defense.
 */
@RestController
@RequestMapping({"/api/v1/billing/account", "/api/v1/billing/accounts"})
@PreAuthorize("isAuthenticated()")
@RequiredArgsConstructor
@Slf4j
public class BillingAccountController {

    private final BillingAccountService billingAccountService;
    private final BillingOwnershipGuard ownershipGuard;
    private final com.hyrrapp.modules.billing.audit.BillingAuditTrailService auditTrailService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.company.repository.CompanyMemberRepository companyMemberRepository;

    public void setCompanyMemberRepository(com.hyrrapp.modules.company.repository.CompanyMemberRepository companyMemberRepository) {
        this.companyMemberRepository = companyMemberRepository;
    }

    @GetMapping("/options")
    public ResponseEntity<ApiResponse<List<com.hyrrapp.modules.billing.dto.BillingAccountOptionDto>>> getBillingAccountOptions(Authentication auth) {
        User user = ownershipGuard.resolvePrincipal(auth);
        List<com.hyrrapp.modules.billing.dto.BillingAccountOptionDto> options = new java.util.ArrayList<>();

        // 1. Personal / Individual Account
        BillingAccountDto personal = billingAccountService.getOrCreateIndividualAccount(user.getId(), user.getEmail());
        options.add(com.hyrrapp.modules.billing.dto.BillingAccountOptionDto.builder()
                .billingAccountId(personal.getId())
                .accountNumber(personal.getAccountNumber())
                .accountName(personal.getBillingName() != null ? personal.getBillingName() : "Personal Account (" + user.getEmail() + ")")
                .accountType(com.hyrrapp.modules.billing.entity.BillingAccountType.INDIVIDUAL)
                .canManageBilling(true)
                .isDefault(true)
                .build());

        // 2. Company Accounts where user has Owner or Admin role
        if (companyMemberRepository != null) {
            try {
                List<com.hyrrapp.modules.company.entity.CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId());
                for (com.hyrrapp.modules.company.entity.CompanyMember cm : memberships) {
                    if (cm.getCompany() != null && cm.getStatus() == com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE) {
                        boolean canManage = cm.getRole() == com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER
                                || cm.getRole() == com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_ADMIN;
                        if (canManage) {
                            BillingAccountDto compAcct = billingAccountService.getOrCreateCompanyAccount(cm.getCompany().getId(), user.getEmail());
                            options.add(com.hyrrapp.modules.billing.dto.BillingAccountOptionDto.builder()
                                    .billingAccountId(compAcct.getId())
                                    .accountNumber(compAcct.getAccountNumber())
                                    .accountName(cm.getCompany().getName() + " (Company Account)")
                                    .accountType(com.hyrrapp.modules.billing.entity.BillingAccountType.COMPANY)
                                    .companyId(cm.getCompany().getId())
                                    .companyName(cm.getCompany().getName())
                                    .role(cm.getRole().name())
                                    .canManageBilling(true)
                                    .isDefault(false)
                                    .build());
                        }
                    }
                }
            } catch (Exception ex) {
                log.warn("Could not query company memberships for billing options: {}", ex.getMessage());
            }
        }

        return ResponseEntity.ok(ApiResponse.success("Available billing accounts retrieved", options));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<BillingAccountDto>> getMyIndividualBillingAccount(Authentication auth) {
        User user = ownershipGuard.resolvePrincipal(auth);
        BillingAccountDto account = billingAccountService.getOrCreateIndividualAccount(user.getId(), user.getEmail());
        return ResponseEntity.ok(ApiResponse.success("Individual billing account retrieved", account));
    }

    @GetMapping("/company/{companyId}")
    public ResponseEntity<ApiResponse<BillingAccountDto>> getCompanyBillingAccount(
            @PathVariable Long companyId,
            Authentication auth) {
        ownershipGuard.assertCanAccessCompanyBilling(auth, companyId);
        User user = ownershipGuard.resolvePrincipal(auth);
        BillingAccountDto account = billingAccountService.getOrCreateCompanyAccount(companyId, user.getEmail());
        return ResponseEntity.ok(ApiResponse.success("Company billing account retrieved", account));
    }

    @GetMapping("/{accountId}")
    public ResponseEntity<ApiResponse<BillingAccountDto>> getBillingAccount(
            @PathVariable Long accountId,
            Authentication auth) {
        ownershipGuard.assertCanAccessBillingAccount(auth, accountId);
        return ResponseEntity.ok(ApiResponse.success("Billing account retrieved",
                billingAccountService.getBillingAccountById(accountId)));
    }

    @GetMapping("/{accountId}/audit-trail")
    public ResponseEntity<ApiResponse<org.springframework.data.domain.Page<com.hyrrapp.modules.billing.audit.dto.BillingAuditLogDto>>> getAccountAuditTrail(
            @PathVariable Long accountId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication auth) {
        ownershipGuard.assertCanAccessBillingAccount(auth, accountId);
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(page, size, org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "createdAt"));
        return ResponseEntity.ok(ApiResponse.success("Account audit trail retrieved",
                auditTrailService.getEventsByBillingAccount(accountId, pageable)));
    }

    @PutMapping("/{accountId}")
    public ResponseEntity<ApiResponse<BillingAccountDto>> updateBillingContact(
            @PathVariable Long accountId,
            @RequestBody UpdateBillingContactRequest request,
            Authentication auth) {
        ownershipGuard.assertCanManageBillingAccount(auth, accountId);
        User user = ownershipGuard.resolvePrincipal(auth);
        return ResponseEntity.ok(ApiResponse.success("Billing contact details updated successfully",
                billingAccountService.updateBillingContact(accountId, request, user.getEmail())));
    }

    @GetMapping("/{accountId}/subscriptions")
    public ResponseEntity<ApiResponse<List<SubscriptionEntity>>> getSubscriptions(
            @PathVariable Long accountId,
            Authentication auth) {
        ownershipGuard.assertCanAccessBillingAccount(auth, accountId);
        return ResponseEntity.ok(ApiResponse.success("Subscriptions retrieved",
                billingAccountService.getSubscriptionsForAccount(accountId)));
    }

    @GetMapping("/{accountId}/invoices")
    public ResponseEntity<ApiResponse<List<InvoiceEntity>>> getInvoices(
            @PathVariable Long accountId,
            Authentication auth) {
        ownershipGuard.assertCanAccessBillingAccount(auth, accountId);
        return ResponseEntity.ok(ApiResponse.success("Invoices retrieved",
                billingAccountService.getInvoicesForAccount(accountId)));
    }

    @GetMapping("/{accountId}/invoices/{invoiceId}")
    public ResponseEntity<ApiResponse<InvoiceEntity>> getSingleInvoice(
            @PathVariable Long accountId,
            @PathVariable Long invoiceId,
            Authentication auth) {
        BillingAccountEntity account = ownershipGuard.assertCanAccessBillingAccount(auth, accountId);
        InvoiceEntity invoice = ownershipGuard.assertCanAccessInvoice(auth, invoiceId);

        // Strict cross-check: invoice must belong to this specific billing account or tenant
        boolean matches = (invoice.getBillingAccountId() != null && Objects.equals(invoice.getBillingAccountId(), account.getId()))
                || (account.getCompanyId() != null && Objects.equals(invoice.getCompanyId(), account.getCompanyId()))
                || (account.getUserId() != null && Objects.equals(invoice.getUserId(), account.getUserId()));

        if (!matches) {
            log.warn("IDOR BLOCKED: Invoice {} does not belong to billing account {}", invoiceId, accountId);
            throw new TenantAccessViolationException("Access denied: Invoice does not belong to this billing account");
        }

        return ResponseEntity.ok(ApiResponse.success("Invoice retrieved", invoice));
    }

    @GetMapping("/{accountId}/members")
    public ResponseEntity<ApiResponse<List<BillingMemberDto>>> getBillingMembers(
            @PathVariable Long accountId,
            Authentication auth) {
        ownershipGuard.assertCanAccessBillingAccount(auth, accountId);
        return ResponseEntity.ok(ApiResponse.success("Billing members retrieved",
                billingAccountService.getBillingMembers(accountId)));
    }
}
