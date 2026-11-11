package com.hyrrapp.modules.referral.superadmin.financial.service;

import com.hyrrapp.modules.referral.credits.enums.CreditReconciliationCategory;
import com.hyrrapp.modules.referral.credits.enums.CreditReconciliationFindingStatus;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditTransactionType;
import com.hyrrapp.modules.referral.superadmin.financial.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;

public interface SuperAdminReferralFinancialService {

    PlatformFinancialOverviewDto getPlatformOverview(String preset, LocalDateTime startDate, LocalDateTime endDate);

    CreditExposureBreakdownDto getCreditExposureBreakdown();

    Page<TenantCreditSummaryDto> getTenantSummaries(String search, Pageable pageable, LocalDateTime startDate, LocalDateTime endDate);

    TenantCreditSummaryDto getTenantDetail(Long companyId, LocalDateTime startDate, LocalDateTime endDate);

    Page<CampaignAllocationSummaryDto> getCampaignAllocations(Long companyId, Pageable pageable);

    FinancialReconciliationSummaryDto getLatestReconciliationSummary();

    Page<FinancialReconciliationRunDto> getReconciliationRuns(Pageable pageable);

    Page<FinancialReconciliationFindingDto> getReconciliationFindings(
            CreditReconciliationCategory category,
            CreditReconciliationFindingStatus status,
            Long companyId,
            Pageable pageable
    );

    FinancialReconciliationRunDto executeReadOnlyReconciliation(ExecuteFinancialReconciliationRequest request, Long initiatedByUserId);

    Page<FinancialDrilldownTransactionDto> getTransactionDrilldown(
            Long companyId,
            Long accountPositionId,
            HirrCreditTransactionType transactionType,
            Pageable pageable
    );
}

