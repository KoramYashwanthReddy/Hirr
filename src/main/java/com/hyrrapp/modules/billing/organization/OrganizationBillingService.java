package com.hyrrapp.modules.billing.organization;

import com.hyrrapp.modules.billing.entity.InvoiceEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.organization.dto.*;
import com.hyrrapp.modules.billing.quota.dto.AccountQuotaSummaryDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.util.List;

public interface OrganizationBillingService {

    OrganizationBillingOverviewDto getOrganizationBillingOverview(Long companyId, Authentication auth);

    OrganizationBillingProfileDto getOrganizationBillingProfile(Long companyId, Authentication auth);

    OrganizationBillingProfileDto updateOrganizationBillingProfile(Long companyId, OrganizationBillingProfileRequest request, Authentication auth);

    OwnershipTransferResponseDto initiateOwnershipTransfer(Long companyId, OwnershipTransferRequest request, Authentication auth);

    OwnershipTransferResponseDto acceptOwnershipTransfer(String transferToken, Authentication auth);

    OwnershipTransferResponseDto cancelOwnershipTransfer(Long companyId, Long transferId, Authentication auth);

    List<OwnershipTransferResponseDto> getOwnershipTransfers(Long companyId, Authentication auth);

    List<SubscriptionEntity> getOrganizationSubscriptions(Long companyId, Authentication auth);

    List<InvoiceEntity> getOrganizationInvoices(Long companyId, Authentication auth);

    AccountQuotaSummaryDto getOrganizationUsage(Long companyId, Authentication auth);

    Page<SuperAdminOrganizationDirectoryItemDto> getSuperAdminOrganizationDirectory(String search, String status, Pageable pageable);

    OrganizationBillingOverviewDto getSuperAdminOrganizationDetails(Long companyId);

    TenantDiagnosticsResultDto runOwnershipDiagnostics(Authentication auth);

    TenantDiagnosticsLogEntity resolveDiagnosticIssue(Long issueId, ResolveDiagnosticIssueRequest request, Authentication auth);
}
