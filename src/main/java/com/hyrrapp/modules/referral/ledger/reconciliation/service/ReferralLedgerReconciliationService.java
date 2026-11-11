package com.hyrrapp.modules.referral.ledger.reconciliation.service;

import com.hyrrapp.modules.referral.ledger.reconciliation.dto.*;
import com.hyrrapp.modules.referral.ledger.reconciliation.enums.LedgerDiscrepancyCategory;
import com.hyrrapp.modules.referral.ledger.reconciliation.enums.LedgerDiscrepancySeverity;
import com.hyrrapp.modules.referral.ledger.reconciliation.enums.LedgerDiscrepancyStatus;
import com.hyrrapp.modules.referral.ledger.reconciliation.enums.LedgerReconciliationRunStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

public interface ReferralLedgerReconciliationService {

    LedgerReconciliationRunDto initiateReconciliation(InitiateLedgerReconciliationRequest request, Authentication authentication);

    LedgerReconciliationRunDto getRunByReference(String runReference, Authentication authentication);

    Page<LedgerReconciliationRunDto> searchRuns(Long companyId, LedgerReconciliationRunStatus status, Pageable pageable, Authentication authentication);

    LedgerDiscrepancyDto getDiscrepancyByReference(String discrepancyReference, Authentication authentication);

    Page<LedgerDiscrepancyDto> searchDiscrepancies(
            Long companyId,
            LedgerDiscrepancyCategory category,
            LedgerDiscrepancyStatus status,
            LedgerDiscrepancySeverity severity,
            Pageable pageable,
            Authentication authentication
    );

    LedgerDiscrepancyDto investigateDiscrepancy(String discrepancyReference, InvestigateDiscrepancyRequest request, Authentication authentication);

    LedgerDiscrepancyDto verifyAndResolveDiscrepancy(String discrepancyReference, VerifyResolutionRequest request, Authentication authentication);

    TrialBalanceReportDto generateTrialBalance(Long companyId, String currency, Authentication authentication);
}

