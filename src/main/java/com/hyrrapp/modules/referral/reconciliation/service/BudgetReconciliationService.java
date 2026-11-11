package com.hyrrapp.modules.referral.reconciliation.service;

import com.hyrrapp.modules.referral.reconciliation.dto.*;
import com.hyrrapp.modules.referral.reconciliation.enums.DiscrepancyInvestigationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.util.List;

public interface BudgetReconciliationService {

    ReconciliationRunDto initiateReconciliation(Long companyId, InitiateReconciliationRequest request, Authentication authentication);

    ReconciliationRunDto getReconciliationRun(Long companyId, Long runId, Authentication authentication);

    Page<ReconciliationRunDto> getReconciliationRuns(Long companyId, Pageable pageable, Authentication authentication);

    Page<ReferralBudgetDiscrepancyDto> getDiscrepancies(Long companyId, Long runId, DiscrepancyInvestigationStatus status, Pageable pageable, Authentication authentication);

    ReferralBudgetDiscrepancyDto getDiscrepancy(Long companyId, Long discrepancyId, Authentication authentication);

    ReferralBudgetDiscrepancyDto updateDiscrepancyStatus(Long companyId, Long discrepancyId, DiscrepancyInvestigationRequest request, Authentication authentication);

    ReconciliationSummaryDto getReconciliationSummary(Long companyId, Authentication authentication);

    List<DiscrepancyAuditLogDto> getDiscrepancyAuditLogs(Long companyId, Long discrepancyId, Authentication authentication);
}

