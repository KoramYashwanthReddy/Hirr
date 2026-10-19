package com.hyrrapp.modules.billing.organization;

import com.hyrrapp.modules.billing.entity.InvoiceEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.organization.dto.*;
import com.hyrrapp.modules.billing.quota.dto.AccountQuotaSummaryDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/billing/organization/{companyId}")
@RequiredArgsConstructor
@Slf4j
public class OrganizationBillingCustomerController {

    private final OrganizationBillingService organizationBillingService;

    @GetMapping("/overview")
    public ResponseEntity<OrganizationBillingOverviewDto> getOverview(
            @PathVariable Long companyId,
            Authentication auth
    ) {
        return ResponseEntity.ok(organizationBillingService.getOrganizationBillingOverview(companyId, auth));
    }

    @GetMapping("/profile")
    public ResponseEntity<OrganizationBillingProfileDto> getProfile(
            @PathVariable Long companyId,
            Authentication auth
    ) {
        return ResponseEntity.ok(organizationBillingService.getOrganizationBillingProfile(companyId, auth));
    }

    @PutMapping("/profile")
    public ResponseEntity<OrganizationBillingProfileDto> updateProfile(
            @PathVariable Long companyId,
            @Valid @RequestBody OrganizationBillingProfileRequest request,
            Authentication auth
    ) {
        return ResponseEntity.ok(organizationBillingService.updateOrganizationBillingProfile(companyId, request, auth));
    }

    @PostMapping("/ownership-transfer")
    public ResponseEntity<OwnershipTransferResponseDto> initiateTransfer(
            @PathVariable Long companyId,
            @Valid @RequestBody OwnershipTransferRequest request,
            Authentication auth
    ) {
        return ResponseEntity.ok(organizationBillingService.initiateOwnershipTransfer(companyId, request, auth));
    }

    @PostMapping("/ownership-transfer/{transferToken}/accept")
    public ResponseEntity<OwnershipTransferResponseDto> acceptTransfer(
            @PathVariable Long companyId,
            @PathVariable String transferToken,
            Authentication auth
    ) {
        return ResponseEntity.ok(organizationBillingService.acceptOwnershipTransfer(transferToken, auth));
    }

    @PostMapping("/ownership-transfer/{transferId}/cancel")
    public ResponseEntity<OwnershipTransferResponseDto> cancelTransfer(
            @PathVariable Long companyId,
            @PathVariable Long transferId,
            Authentication auth
    ) {
        return ResponseEntity.ok(organizationBillingService.cancelOwnershipTransfer(companyId, transferId, auth));
    }

    @GetMapping("/ownership-transfers")
    public ResponseEntity<List<OwnershipTransferResponseDto>> getTransfers(
            @PathVariable Long companyId,
            Authentication auth
    ) {
        return ResponseEntity.ok(organizationBillingService.getOwnershipTransfers(companyId, auth));
    }

    @GetMapping("/subscriptions")
    public ResponseEntity<List<SubscriptionEntity>> getSubscriptions(
            @PathVariable Long companyId,
            Authentication auth
    ) {
        return ResponseEntity.ok(organizationBillingService.getOrganizationSubscriptions(companyId, auth));
    }

    @GetMapping("/invoices")
    public ResponseEntity<List<InvoiceEntity>> getInvoices(
            @PathVariable Long companyId,
            Authentication auth
    ) {
        return ResponseEntity.ok(organizationBillingService.getOrganizationInvoices(companyId, auth));
    }

    @GetMapping("/usage")
    public ResponseEntity<AccountQuotaSummaryDto> getUsage(
            @PathVariable Long companyId,
            Authentication auth
    ) {
        return ResponseEntity.ok(organizationBillingService.getOrganizationUsage(companyId, auth));
    }
}
